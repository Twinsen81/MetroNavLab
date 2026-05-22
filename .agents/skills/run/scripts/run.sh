#!/bin/bash
# Build, install, and launch the app on a connected device or emulator.
#
# Usage: run.sh [--device <serial>] [--filter <str>] [--emulator phone|tablet]
#               [--api-level <int>] [--release]
#               [--force] [--skip-launch] [--clear]
#
# Stdout: DEVICE=<serial>, EMULATOR_USED, APP_APK, LAUNCHED, CRASH_*
# Exit codes:  0 = success  |  1 = build/install/recovery failure  |  2 = crash needs user decision

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
SHARED="$(cd "$SCRIPT_DIR/../../.." && pwd)/scripts"
REPO_ROOT="${REPO_ROOT:-$(git rev-parse --show-toplevel 2>/dev/null)}"
export REPO_ROOT

ACTIVITY="com.evartem.metronavlab.MainActivity"

DEVICE=""
FILTER=""
EMULATOR=""
API_LEVEL=""
VARIANT="debug"
EMULATOR_USED=false
EMULATOR_REUSED=false
STARTED_BY_SCRIPT=false
MANAGED_EMULATOR=false
AVD_NAME=""
FORCE=false
SKIP_LAUNCH=false
CLEAR=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --device)      [[ $# -lt 2 ]] && { echo "ERROR: --device requires a value"; exit 1; }
                   DEVICE="$2"; shift 2 ;;
    --filter)      [[ $# -lt 2 ]] && { echo "ERROR: --filter requires a value"; exit 1; }
                   FILTER="$2"; shift 2 ;;
    --emulator)    [[ $# -lt 2 ]] && { echo "ERROR: --emulator requires a value"; exit 1; }
                   EMULATOR="$2"; shift 2 ;;
    --api-level)   [[ $# -lt 2 ]] && { echo "ERROR: --api-level requires a value"; exit 1; }
                   API_LEVEL="$2"; shift 2 ;;
    --release)     VARIANT="release"; shift ;;
    --force)       FORCE=true; shift ;;
    --skip-launch) SKIP_LAUNCH=true; shift ;;
    --clear)       CLEAR=true; shift ;;
    *) echo "Usage: $0 [--device <serial>] [--filter <str>] [--emulator phone|tablet] [--api-level <int>] [--release] [--force] [--skip-launch] [--clear]"; exit 1 ;;
  esac
done

_get_package() {
  local variant="$1"
  if [[ "$variant" == "release" ]]; then
    echo "com.evartem.metronavlab"
  else
    echo "com.evartem.metronavlab.debug"
  fi
}

PACKAGE=$(_get_package "$VARIANT")

# =============================================================================

# --- Resolve device (emulator or physical) ---
if [[ -n "$EMULATOR" ]]; then
  EMU_ARGS=(--type "$EMULATOR" --show-ui)
  [[ -n "$API_LEVEL" ]] && EMU_ARGS+=(--api-level "$API_LEVEL")
  EMU_OUT=$("$SHARED/ensure_emulator.sh" "${EMU_ARGS[@]}")
  DEVICE=$(echo "$EMU_OUT" | grep "^DEVICE=" | cut -d= -f2)
  EMULATOR_USED=$(echo "$EMU_OUT" | grep "^EMULATOR_USED=" | cut -d= -f2)
  AVD_NAME=$(echo "$EMU_OUT" | grep "^AVD_NAME=" | cut -d= -f2-)
  EMULATOR_REUSED=$(echo "$EMU_OUT" | grep "^EMULATOR_REUSED=" | cut -d= -f2)
  STARTED_BY_SCRIPT=$(echo "$EMU_OUT" | grep "^STARTED_BY_SCRIPT=" | cut -d= -f2)
  MANAGED_EMULATOR=$(echo "$EMU_OUT" | grep "^MANAGED_EMULATOR=" | cut -d= -f2)
  if [[ "$STARTED_BY_SCRIPT" == "true" ]]; then
    echo "==> Started emulator ${AVD_NAME:-unknown} ($DEVICE) and left it running." >&2
    echo "==> Stop it later with .agents/scripts/stop_managed_emulator.sh" >&2
  elif [[ "$EMULATOR_REUSED" == "true" ]]; then
    echo "==> Reusing emulator ${AVD_NAME:-unknown} ($DEVICE). It will remain running." >&2
  fi
elif [[ -z "$DEVICE" ]]; then
  RESOLVE_ARGS=()
  [[ -n "$FILTER" ]] && RESOLVE_ARGS+=(--filter "$FILTER")
  # Default to phone type only when no explicit device/filter
  if [[ -z "$FILTER" ]]; then
    RESOLVE_ARGS+=(--type phone)
  fi
  DEVICE=$("$SHARED/resolve_device.sh" "${RESOLVE_ARGS[@]+"${RESOLVE_ARGS[@]}"}" | grep "^DEVICE=" | cut -d= -f2)
fi

# --- Build ---
BUILD_ARGS=(--variant "$VARIANT" --device "$DEVICE")
$FORCE && BUILD_ARGS+=(--force)

BUILD_OUT=$("$SHARED/build.sh" "${BUILD_ARGS[@]}")
BUILD_STATUS=$(echo "$BUILD_OUT" | grep "^BUILD_STATUS=" | cut -d= -f2)
APP_APK=$(echo "$BUILD_OUT" | grep "^APP_APK=" | cut -d= -f2)

# --- Install ---
if [[ "$BUILD_STATUS" != "skipped" ]]; then
  "$SHARED/install.sh" --device "$DEVICE" --package "$PACKAGE" "$APP_APK"
fi

# --- Clear app data ---
if $CLEAR; then
  echo "==> Clearing app data..."
  adb -s "$DEVICE" shell pm clear "$PACKAGE" 2>&1 | grep -q "Success" \
    && echo "    App data cleared" \
    || echo "    (app not installed, nothing to clear)"
fi

# --- Launch + crash detection ---
LAUNCHED=false
CRASH_DETECTED=false
RECOVERY=not_needed

if ! $SKIP_LAUNCH; then
  echo "==> Launching app..."
  LOG_SINCE=$(adb -s "$DEVICE" shell date '+%m-%d %H:%M:%S.000' 2>/dev/null | tr -d '\r' || true)
  adb -s "$DEVICE" shell am start -n "$PACKAGE/$ACTIVITY"
  LAUNCHED=true

  # Check for crash and attempt recovery
  set +e
  CRASH_ARGS=(--device "$DEVICE" --package "$PACKAGE" --activity "$ACTIVITY")
  [[ -n "$LOG_SINCE" ]] && CRASH_ARGS+=(--log-since "$LOG_SINCE")
  CRASH_OUT=$("$SHARED/check_crash.sh" "${CRASH_ARGS[@]}")
  CRASH_EXIT=$?
  set -e
  CRASH_DETECTED=$(echo "$CRASH_OUT" | grep "^CRASH_DETECTED=" | cut -d= -f2)
  CRASH_REASON=$(echo "$CRASH_OUT" | grep "^CRASH_REASON=" | cut -d= -f2)
  RECOVERY=$(echo "$CRASH_OUT" | grep "^RECOVERY=" | cut -d= -f2)
  # Extract multi-line CRASH_LOGS between explicit start/end tokens.
  CRASH_LOGS=$(echo "$CRASH_OUT" | sed -n '/^CRASH_LOGS<<__CRASH_LOGS_END__$/,/^__CRASH_LOGS_END__$/{ /^CRASH_LOGS<<__CRASH_LOGS_END__$/d; /^__CRASH_LOGS_END__$/d; p; }')
fi

# --- Structured output ---
echo "DEVICE=$DEVICE"
echo "EMULATOR_USED=$EMULATOR_USED"
echo "EMULATOR_REUSED=$EMULATOR_REUSED"
echo "STARTED_BY_SCRIPT=$STARTED_BY_SCRIPT"
echo "MANAGED_EMULATOR=$MANAGED_EMULATOR"
echo "AVD_NAME=$AVD_NAME"
echo "APP_APK=$APP_APK"
echo "LAUNCHED=$LAUNCHED"
echo "CRASH_DETECTED=${CRASH_DETECTED:-false}"
echo "CRASH_REASON=${CRASH_REASON:-none}"
echo "RECOVERY=${RECOVERY:-not_needed}"
if [[ -n "${CRASH_LOGS:-}" ]]; then
  echo "CRASH_LOGS<<__CRASH_LOGS_END__"
  echo "$CRASH_LOGS"
  echo "__CRASH_LOGS_END__"
fi

# Exit codes: 0=healthy, 1=recovery failed, 2=needs user decision
if [[ "${CRASH_EXIT:-0}" -ne 0 ]]; then
  exit "${CRASH_EXIT}"
fi
