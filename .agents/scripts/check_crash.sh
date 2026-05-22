#!/bin/bash
# Check if an app crashed after launch and attempt recovery.
#
# Usage: check_crash.sh --device <serial> --package <pkg> --activity <act> [--log-since <timestamp>]
#
# Stdout (structured):
#   CRASH_DETECTED=true|false
#   CRASH_REASON=none|downgrade|unknown
#   CRASH_LOGS<<__CRASH_LOGS_END__ ... __CRASH_LOGS_END__
#   RECOVERY=success|failed|not_needed|awaiting_user
#
# Exit codes:
#   0 = app healthy or auto-recovered (downgrade)
#   2 = crash detected, needs user decision (non-downgrade)
#   1 = recovery failed

set -euo pipefail

DEVICE=""
PACKAGE=""
ACTIVITY=""
LOG_SINCE=""
CHECK_DELAY_SECONDS="${CRASH_CHECK_DELAY_SECONDS:-3}"
CRASH_LOGS_END_TOKEN="__CRASH_LOGS_END__"

while [[ $# -gt 0 ]]; do
  case "$1" in
    --device)   [[ $# -lt 2 ]] && { echo "ERROR: --device requires a value" >&2; exit 1; }
                DEVICE="$2"; shift 2 ;;
    --package)  [[ $# -lt 2 ]] && { echo "ERROR: --package requires a value" >&2; exit 1; }
                PACKAGE="$2"; shift 2 ;;
    --activity) [[ $# -lt 2 ]] && { echo "ERROR: --activity requires a value" >&2; exit 1; }
                ACTIVITY="$2"; shift 2 ;;
    --log-since) [[ $# -lt 2 ]] && { echo "ERROR: --log-since requires a value" >&2; exit 1; }
                LOG_SINCE="$2"; shift 2 ;;
    *)          echo "Usage: $0 --device <serial> --package <pkg> --activity <act> [--log-since <timestamp>]" >&2; exit 1 ;;
  esac
done

[[ -z "$DEVICE" || -z "$PACKAGE" || -z "$ACTIVITY" ]] && {
  echo "ERROR: --device, --package, and --activity are all required" >&2; exit 1
}

case "$CHECK_DELAY_SECONDS" in
  ''|*[!0-9]*) echo "ERROR: CRASH_CHECK_DELAY_SECONDS must be a non-negative integer" >&2; exit 1 ;;
esac

escape_regex() {
  printf '%s' "$1" | sed 's/[][(){}.^$*+?|\\/]/\\&/g'
}

PACKAGE_REGEX=$(escape_regex "$PACKAGE")

print_crash_logs() {
  local logs="$1"
  [[ -z "$logs" ]] && return 0
  echo "CRASH_LOGS<<$CRASH_LOGS_END_TOKEN"
  echo "$logs"
  echo "$CRASH_LOGS_END_TOKEN"
}

is_app_in_foreground() {
  local resumed
  resumed=$(adb -s "$DEVICE" shell dumpsys activity activities 2>/dev/null \
    | grep -E "mResumedActivity|topResumedActivity" \
    | head -1 || true)
  [[ "$resumed" == *"$PACKAGE"* ]]
}

collect_crash_logs() {
  local pid pid_logs full_logs
  local pid_logcat_cmd=(adb -s "$DEVICE" logcat -d)
  local full_logcat_cmd=(adb -s "$DEVICE" logcat -d)

  if [[ -n "$LOG_SINCE" ]]; then
    pid_logcat_cmd+=(-T "$LOG_SINCE")
    full_logcat_cmd+=(-T "$LOG_SINCE")
  fi

  pid=$(adb -s "$DEVICE" shell pidof "$PACKAGE" 2>/dev/null | tr -d '\r' | awk '{print $1}' || true)
  if [[ -n "$pid" ]]; then
    pid_logcat_cmd+=(--pid="$pid")
    pid_logs=$("${pid_logcat_cmd[@]}" 2>/dev/null \
      | grep -iE "FATAL EXCEPTION|AndroidRuntime|Process: |INSTALL_FAILED_VERSION_DOWNGRADE|onDowngrade" \
      | tail -20 || true)
    if [[ -n "$pid_logs" ]]; then
      printf '%s\n' "$pid_logs"
      return 0
    fi
  fi

  full_logs=$("${full_logcat_cmd[@]}" 2>/dev/null || true)
  printf '%s\n' "$full_logs" \
    | grep -iE "FATAL EXCEPTION|AndroidRuntime|Process: .*${PACKAGE_REGEX}|INSTALL_FAILED_VERSION_DOWNGRADE|onDowngrade|${PACKAGE_REGEX}.*(crash|exception|error)" \
    | tail -40 || true
}

# Wait for the app to settle after launch
sleep "$CHECK_DELAY_SECONDS"

if is_app_in_foreground; then
  echo "CRASH_DETECTED=false"
  echo "CRASH_REASON=none"
  echo "RECOVERY=not_needed"
  exit 0
fi

echo "==> App not in foreground — looking for crash evidence..." >&2

CRASH_LOGS=$(collect_crash_logs)
if [[ -z "$CRASH_LOGS" ]]; then
  echo "==> App left foreground, but no crash evidence was found" >&2
  echo "CRASH_DETECTED=false"
  echo "CRASH_REASON=none"
  echo "RECOVERY=not_needed"
  exit 0
fi

# Determine crash reason
CRASH_REASON="unknown"
if echo "$CRASH_LOGS" | grep -qiE "downgrade|INSTALL_FAILED_VERSION_DOWNGRADE|onDowngrade"; then
  CRASH_REASON="downgrade"
fi

echo "CRASH_DETECTED=true"
echo "CRASH_REASON=$CRASH_REASON"
print_crash_logs "$CRASH_LOGS"

if [[ "$CRASH_REASON" == "downgrade" ]]; then
  # Auto-recover: clear data and reinstall
  echo "==> Downgrade detected — clearing data and relaunching..." >&2
  adb -s "$DEVICE" shell pm clear "$PACKAGE" >/dev/null 2>&1 || true
  sleep 1
  adb -s "$DEVICE" shell am start -n "$PACKAGE/$ACTIVITY" >/dev/null 2>&1
  sleep "$CHECK_DELAY_SECONDS"

  if is_app_in_foreground; then
    echo "RECOVERY=success"
    echo "==> Recovery successful — app relaunched after clearing data (downgrade)" >&2
    exit 0
  fi

  echo "RECOVERY=failed"
  echo "==> Recovery failed — app still not in foreground after clear + relaunch" >&2
  exit 1
else
  # Non-downgrade crash: don't auto-clear, let the caller decide
  echo "RECOVERY=awaiting_user"
  echo "==> Non-downgrade crash detected — reporting to caller for decision" >&2
  exit 2
fi
