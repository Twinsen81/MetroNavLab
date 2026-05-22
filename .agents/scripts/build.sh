#!/bin/bash
# Builds a debug or release APK with smart caching via apk_changed.sh.
#
# Usage:
#   build.sh [--variant debug|release] [--with-test] [--device <serial>] [--force]
#
# Stdout (structured KEY=VALUE lines, parseable via grep):
#   BUILD_STATUS=built|skipped|install_only
#   APP_APK=/absolute/path/to/apk
#   TEST_APK=/absolute/path/to/test-apk   # only if --with-test
#
# Exit codes:  0 = success  |  1 = build failure

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="${REPO_ROOT:-$(git rev-parse --show-toplevel 2>/dev/null)}"

VARIANT="debug"
WITH_TEST=false
DEVICE=""
FORCE=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --variant)   [[ $# -lt 2 ]] && { echo "ERROR: --variant requires a value"; exit 1; }
                 VARIANT="$2"; shift 2 ;;
    --with-test) WITH_TEST=true; shift ;;
    --device)    [[ $# -lt 2 ]] && { echo "ERROR: --device requires a value"; exit 1; }
                 DEVICE="$2"; shift 2 ;;
    --force)     FORCE=true; shift ;;
    *) echo "Usage: $0 [--variant debug|release] [--with-test] [--device <serial>] [--force]"; exit 1 ;;
  esac
done

# --- Resolve paths per variant ---
VARIANT_CAP="$(tr '[:lower:]' '[:upper:]' <<< "${VARIANT:0:1}")${VARIANT:1}"

APP_APK="$REPO_ROOT/app/build/outputs/apk/$VARIANT/app-$VARIANT.apk"
PACKAGE="com.evartem.metronavlab"
GRADLE_TASK=":app:assemble$VARIANT_CAP"
[[ "$VARIANT" == "debug" ]] && PACKAGE="com.evartem.metronavlab.debug"

TEST_APK="$REPO_ROOT/app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"

DEVICE_ARGS=()
[[ -n "$DEVICE" ]] && DEVICE_ARGS=(--device "$DEVICE")

APK_CHANGED_ARGS=(--apk "$APP_APK" --package "$PACKAGE" ${DEVICE_ARGS[@]+"${DEVICE_ARGS[@]}"})

emit() {
  echo "APP_APK=$APP_APK"
  if $WITH_TEST; then echo "TEST_APK=$TEST_APK"; fi
}

do_build() {
  local tasks="$GRADLE_TASK"
  $WITH_TEST && tasks="$tasks :app:assembleDebugAndroidTest"
  echo "==> Building: $tasks" >&2
  (cd "$REPO_ROOT" && ./gradlew $tasks) >&2
  "$SCRIPT_DIR/apk_changed.sh" "${APK_CHANGED_ARGS[@]}" --mark >&2
}

if $FORCE; then
  do_build
  echo "BUILD_STATUS=built"
  emit
  exit 0
fi

set +e
"$SCRIPT_DIR/apk_changed.sh" "${APK_CHANGED_ARGS[@]}"
APK_STATUS=$?
set -e

case $APK_STATUS in
  0)
    do_build
    echo "BUILD_STATUS=built"
    ;;
  1)
    if $WITH_TEST; then
      # App APK is current, but androidTest sources may have changed — always rebuild test APK.
      echo "==> App APK up-to-date, rebuilding test APK..." >&2
      (cd "$REPO_ROOT" && ./gradlew :app:assembleDebugAndroidTest) >&2
      echo "BUILD_STATUS=test_only"
    else
      echo "==> APK unchanged on same device — skipping build" >&2
      echo "BUILD_STATUS=skipped"
    fi
    ;;
  2)
    echo "==> APK unchanged, skipping build" >&2
    "$SCRIPT_DIR/apk_changed.sh" "${APK_CHANGED_ARGS[@]}" --mark >&2
    echo "BUILD_STATUS=install_only"
    ;;
esac

emit
