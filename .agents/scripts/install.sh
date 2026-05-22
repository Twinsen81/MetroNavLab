#!/bin/bash
# Installs APK(s) on a target device via adb.
#
# Usage:
#   install.sh --device <serial> [--package <pkg>] <apk_path> [<apk_path> ...]
#
# Exit codes:  0 = all installed  |  1 = failure

set -euo pipefail

DEVICE=""
PACKAGE=""
APKS=()

while [[ $# -gt 0 ]]; do
  case "$1" in
    --device)  [[ $# -lt 2 ]] && { echo "ERROR: --device requires a value"; exit 1; }
               DEVICE="$2"; shift 2 ;;
    --package) [[ $# -lt 2 ]] && { echo "ERROR: --package requires a value"; exit 1; }
               PACKAGE="$2"; shift 2 ;;
    *)         APKS+=("$1"); shift ;;
  esac
done

if [[ -z "$DEVICE" ]]; then
  echo "ERROR: --device is required"
  exit 1
fi

if [[ ${#APKS[@]} -eq 0 ]]; then
  echo "ERROR: At least one APK path is required"
  exit 1
fi

_install_apk() {
  local device="$1" apk="$2"
  local output
  echo "==> Installing $(basename "$apk") on $device..."
  set +e
  output=$(adb -s "$device" install -r "$apk" 2>&1)
  local rc=$?
  set -e

  if [[ $rc -eq 0 ]] && ! echo "$output" | grep -q "INSTALL_FAILED"; then
    echo "$output"
    return 0
  fi

  if echo "$output" | grep -q "INSTALL_FAILED_VERSION_DOWNGRADE"; then
    local pkg="${PACKAGE:-}"
    if [[ -z "$pkg" ]]; then
      pkg=$(aapt2 dump packagename "$apk" 2>/dev/null || aapt dump badging "$apk" 2>/dev/null | sed -n "s/package: name='\([^']*\)'.*/\1/p")
    fi
    if [[ -n "$pkg" ]]; then
      echo "    Version downgrade detected — uninstalling $pkg and retrying..."
      adb -s "$device" uninstall "$pkg" 2>/dev/null || true
      adb -s "$device" install -r "$apk"
      return $?
    else
      echo "ERROR: Version downgrade detected but could not resolve package name."
      echo "       Pass --package or ensure aapt2 is in PATH."
      return 1
    fi
  fi

  echo "$output"
  return 1
}

for apk in "${APKS[@]}"; do
  if [[ ! -f "$apk" ]]; then
    echo "ERROR: APK not found: $apk"
    exit 1
  fi
  _install_apk "$DEVICE" "$apk"
done
