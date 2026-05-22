#!/bin/bash
# Checks if an APK needs to be built and/or installed.
# Compares local APK hash + device state against a sentinel file.
#
# Exit codes:
#   0 = APK missing or changed — needs full build + install
#   1 = unchanged + installed on same device — skip everything
#   2 = APK exists and unchanged, but not on device — install only (skip build)
#
# Usage:
#   apk_changed.sh --apk <path> --package <pkg> [--device <serial>]
#   apk_changed.sh --apk <path> --package <pkg> --mark
#   apk_changed.sh --apk <path> --package <pkg> --clear

set -euo pipefail

REPO_ROOT="${REPO_ROOT:-$(git rev-parse --show-toplevel 2>/dev/null)}"
REPO_ID=$(echo -n "$REPO_ROOT" | md5 -q)

# --- Parse args ---
APK=""
PACKAGE=""
DEVICE=""
ACTION="check"
while [[ $# -gt 0 ]]; do
  case "$1" in
    --apk)     [[ $# -lt 2 ]] && { echo "ERROR: --apk requires a value"; exit 1; }
               APK="$2"; shift 2 ;;
    --package) [[ $# -lt 2 ]] && { echo "ERROR: --package requires a value"; exit 1; }
               PACKAGE="$2"; shift 2 ;;
    --device)  [[ $# -lt 2 ]] && { echo "ERROR: --device requires a value"; exit 1; }
               DEVICE="$2"; shift 2 ;;
    --mark)    ACTION="mark"; shift ;;
    --clear)   ACTION="clear"; shift ;;
    *) echo "Usage: $0 --apk <path> --package <pkg> [--device <serial>] [--mark|--clear]"; exit 1 ;;
  esac
done

if [[ -z "$APK" || -z "$PACKAGE" ]]; then
  echo "ERROR: --apk and --package are required"
  exit 1
fi

# Sentinel keyed by repo + APK path (no collisions between debug/release builds)
APK_PATH_HASH=$(echo -n "$APK" | md5 -q)
HASH_FILE="/tmp/.metronavlab-apk-hash-${REPO_ID}-${APK_PATH_HASH}"

ADB_CMD=(adb)
[[ -n "$DEVICE" ]] && ADB_CMD=(adb -s "$DEVICE")

case "$ACTION" in
  mark)
    if [[ ! -f "$APK" ]]; then
      echo "ERROR: APK not found: $APK"
      exit 1
    fi
    HASH=$(md5 -q "$APK")
    echo "${HASH}" > "$HASH_FILE"
    echo "Marked $HASH as installed"
    exit 0
    ;;
  clear)
    rm -f "$HASH_FILE"
    echo "Sentinel cleared"
    exit 0
    ;;
esac

# --- Check mode ---

# 1. APK must exist in build dir
if [[ ! -f "$APK" ]]; then
  echo "APK not found in build dir — needs build"
  exit 0
fi

CURRENT_HASH=$(md5 -q "$APK")

# 2a. Check if HEAD commit is newer than APK.
APK_MTIME=$(stat -f "%m" "$APK")
LATEST_COMMIT_TIME=$(git -C "$REPO_ROOT" log -1 --format=%ct HEAD 2>/dev/null || echo "0")
if [[ "$LATEST_COMMIT_TIME" -gt "$APK_MTIME" ]]; then
  echo "Source is newer than APK (commit $(date -r "$LATEST_COMMIT_TIME" '+%b %d %H:%M') > APK $(date -r "$APK_MTIME" '+%b %d %H:%M')) — needs build"
  exit 0
fi

# 2b. Check if any source file is newer than APK (catches uncommitted edits).
if [[ -n "$(find "$REPO_ROOT" -newer "$APK" \( -name '*.kt' -o -name '*.java' -o -name '*.gradle' -o -name '*.kts' -o -name '*.xml' -o -name '*.js' -o -name '*.css' -o -name '*.html' \) -not -path '*/build/*' -not -path '*/.gradle/*' -print -quit 2>/dev/null)" ]]; then
  echo "Source files newer than APK — needs build"
  exit 0
fi

# 3. Check if APK hash changed (compare against sentinel)
if [[ -f "$HASH_FILE" ]]; then
  SAVED_HASH=$(cat "$HASH_FILE")
  if [[ "$SAVED_HASH" != "$CURRENT_HASH" ]]; then
    echo "APK changed ($SAVED_HASH → $CURRENT_HASH) but sources are current — needs install only (exit 2)"
    exit 2
  fi
fi

# 4. App must be installed on device
DEVICE_APK_PATH=$("${ADB_CMD[@]}" shell pm path "$PACKAGE" 2>/dev/null | tr -d '\r' | grep 'base.apk' | sed 's/package://' || true)
if [[ -z "$DEVICE_APK_PATH" ]]; then
  echo "App not installed on device — needs install only (exit 2)"
  exit 2
fi

# 5. Compare device APK hash against local APK.
DEVICE_HASH=$("${ADB_CMD[@]}" shell "md5sum '$DEVICE_APK_PATH'" 2>/dev/null | awk '{print $1}' | tr -d '\r' || true)
if [[ -z "$DEVICE_HASH" ]]; then
  echo "Could not hash device APK — needs install only (exit 2)"
  exit 2
fi
if [[ "$DEVICE_HASH" != "$CURRENT_HASH" ]]; then
  echo "Device APK differs from local ($DEVICE_HASH vs $CURRENT_HASH) — needs install only (exit 2)"
  exit 2
fi

echo "APK unchanged ($CURRENT_HASH) on device — skip"
exit 1
