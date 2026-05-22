#!/bin/bash
# Stop the last managed emulator started by the MetroNavLab tooling for this repo.
#
# Stdout: DEVICE=<serial>, AVD_NAME=<name>, STOPPED=true|false, REASON=<reason>
# Exit codes:  0 = stopped or already not running  |  1 = no managed emulator recorded

set -euo pipefail

REPO_ROOT="${REPO_ROOT:-$(git rev-parse --show-toplevel 2>/dev/null)}"
REPO_ID=$(echo -n "$REPO_ROOT" | md5 -q)
STATE_FILE="/tmp/.metronavlab-managed-emulator-${REPO_ID}"

if [[ ! -f "$STATE_FILE" ]]; then
  echo "ERROR: No managed emulator recorded for this repo" >&2
  exit 1
fi

DEVICE=$(grep '^DEVICE=' "$STATE_FILE" | cut -d= -f2)
AVD_NAME=$(grep '^AVD_NAME=' "$STATE_FILE" | cut -d= -f2-)

if ! adb devices 2>/dev/null | awk '{print $1}' | grep -qx "$DEVICE"; then
  rm -f "$STATE_FILE"
  echo "==> Managed emulator record found, but $DEVICE is not running. Cleared the record." >&2
  echo "DEVICE=$DEVICE"
  echo "AVD_NAME=$AVD_NAME"
  echo "STOPPED=false"
  echo "REASON=not_running"
  exit 0
fi

CURRENT_AVD_NAME=$(adb -s "$DEVICE" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
if [[ -n "$AVD_NAME" && -n "$CURRENT_AVD_NAME" && "$CURRENT_AVD_NAME" != "$AVD_NAME" ]]; then
  rm -f "$STATE_FILE"
  echo "==> Refusing to stop $DEVICE: recorded AVD '$AVD_NAME' does not match current '$CURRENT_AVD_NAME'. Cleared the stale record." >&2
  echo "DEVICE=$DEVICE"
  echo "AVD_NAME=$AVD_NAME"
  echo "CURRENT_AVD_NAME=$CURRENT_AVD_NAME"
  echo "STOPPED=false"
  echo "REASON=avd_mismatch"
  exit 0
fi

echo "==> Stopping managed emulator: ${AVD_NAME:-unknown} ($DEVICE)" >&2
adb -s "$DEVICE" emu kill >/dev/null
rm -f "$STATE_FILE"

echo "DEVICE=$DEVICE"
echo "AVD_NAME=$AVD_NAME"
echo "STOPPED=true"
echo "REASON=stopped"
