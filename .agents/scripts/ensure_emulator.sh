#!/bin/bash
# Ensure a booted emulator of the given type exists, return its serial.
# Reuses an already-running emulator if one matches. Otherwise boots one.
#
# Usage: ensure_emulator.sh --type phone|tablet [--api-level N] [--show-ui]
#
# Stdout: DEVICE=<serial>
# Exit codes:  0 = emulator ready  |  1 = failed to boot

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
REPO_ROOT="${REPO_ROOT:-$(git rev-parse --show-toplevel 2>/dev/null)}"
AVD_SETUP="$REPO_ROOT/uitests/scripts/avd_setup.sh"
REPO_ID=$(echo -n "$REPO_ROOT" | md5 -q)
SENTINEL="/tmp/.metronavlab-device-${REPO_ID}"
MANAGED_EMULATOR_STATE="/tmp/.metronavlab-managed-emulator-${REPO_ID}"

EMU_TYPE="phone"
SHOW_UI=false
API_LEVEL=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --type)      [[ $# -lt 2 ]] && { echo "ERROR: --type requires a value" >&2; exit 1; }
                 EMU_TYPE="$2"; shift 2 ;;
    --api-level) [[ $# -lt 2 ]] && { echo "ERROR: --api-level requires a value" >&2; exit 1; }
                 API_LEVEL="$2"; shift 2 ;;
    --show-ui)   SHOW_UI=true; shift ;;
    *)           echo "Usage: $0 --type phone|tablet [--api-level N] [--show-ui]" >&2; exit 1 ;;
  esac
done

remember_device() {
  echo "$1" > "$SENTINEL"
}

record_managed_emulator() {
  local serial="$1"
  local avd_name="$2"
  cat > "$MANAGED_EMULATOR_STATE" <<EOF
DEVICE=$serial
AVD_NAME=$avd_name
EOF
}

emit_emulator_metadata() {
  local serial="$1"
  local avd_name="$2"
  local reused="$3"
  local started_by_script="$4"
  local managed="false"
  if [[ "$started_by_script" == "true" ]]; then
    managed="true"
  elif [[ -f "$MANAGED_EMULATOR_STATE" ]]; then
    local recorded_serial recorded_avd_name
    recorded_serial=$(grep '^DEVICE=' "$MANAGED_EMULATOR_STATE" | cut -d= -f2 || true)
    recorded_avd_name=$(grep '^AVD_NAME=' "$MANAGED_EMULATOR_STATE" | cut -d= -f2- || true)
    if [[ "$serial" == "$recorded_serial" && "$avd_name" == "$recorded_avd_name" ]]; then
      managed="true"
    fi
  fi

  echo "DEVICE=$serial"
  echo "EMULATOR_USED=true"
  echo "AVD_NAME=$avd_name"
  echo "EMULATOR_REUSED=$reused"
  echo "STARTED_BY_SCRIPT=$started_by_script"
  echo "MANAGED_EMULATOR=$managed"
}

# Find an existing (non-running) AVD matching type and optional API level.
# Scans AVD config.ini files for type/API match. Returns AVD name on stdout.
find_existing_avd() {
  local emu_type="$1"
  local required_api="${2:-}"
  local avd_dir="${ANDROID_AVD_HOME:-$HOME/.android/avd}"

  for avd_path in "$avd_dir"/*.avd; do
    [[ -d "$avd_path" ]] || continue
    local name config
    name=$(basename "$avd_path" .avd)
    config="$avd_path/config.ini"
    [[ -f "$config" ]] || continue

    if [[ -n "$required_api" ]]; then
      local sysdir avd_api
      sysdir=$(grep '^image.sysdir.1' "$config" | cut -d= -f2- | xargs 2>/dev/null || true)
      avd_api=$(echo "$sysdir" | grep -o 'android-[0-9]*' | grep -o '[0-9]*' || true)
      [[ "$avd_api" == "$required_api" ]] || continue
    fi

    local hw_device name_lower hw_lower
    hw_device=$(grep '^hw.device.name' "$config" | cut -d= -f2- | xargs 2>/dev/null || true)
    name_lower=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    hw_lower=$(echo "$hw_device" | tr '[:upper:]' '[:lower:]')
    local is_tablet=false
    [[ "$hw_lower" == *"tablet"* || "$hw_lower" == *"pixel_c"* || "$name_lower" == *"tablet"* ]] && is_tablet=true

    case "$emu_type" in
      tablet) $is_tablet || continue ;;
      phone)  $is_tablet && continue ;;
    esac

    echo "$name"
    return 0
  done
  return 1
}

# Find a booted emulator matching the requested type and optional API level.
# Uses ro.build.characteristics for type detection, falling back to the AVD name
# when characteristics reports "default" (common with google_apis system images).
# Matches any running emulator (not just managed e2e_ ones).
find_ready_emulator() {
  local emu_type="$1"
  local required_api="${2:-}"
  while IFS= read -r serial; do
    [[ "$serial" == emulator-* ]] || continue
    local boot
    boot=$(adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
    [[ "$boot" == "1" ]] || continue

    # Fetch AVD name once — used for type fallback and API matching
    local avd avd_lower
    avd=$(adb -s "$serial" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
    avd_lower=$(echo "$avd" | tr '[:upper:]' '[:lower:]')

    # Type matching: ro.build.characteristics with AVD name fallback.
    # Many google_apis images report "default" regardless of device profile,
    # so we fall back to the AVD name for tablet detection.
    local chars
    chars=$(adb -s "$serial" shell getprop ro.build.characteristics 2>/dev/null | tr -d '\r' || true)
    case "$emu_type" in
      phone)
        [[ "$chars" == *"watch"* || "$chars" == *"tablet"* ]] && continue
        [[ "$avd_lower" == *"tablet"* ]] && continue
        ;;
      tablet)
        if [[ "$chars" != *"tablet"* ]]; then
          [[ "$avd_lower" == *"tablet"* || "$avd_lower" == *"pixel_c"* ]] || continue
        fi
        ;;
    esac

    # API level matching (case-insensitive, handles both apiN and api_N)
    if [[ -n "$required_api" ]]; then
      [[ "$avd_lower" == *"api${required_api}"* || "$avd_lower" == *"api_${required_api}"* ]] || continue
    fi

    echo "$serial"
    return 0
  done < <(adb devices 2>/dev/null | grep "emulator-" | awk '{print $1}')
  return 1
}

# Check for a running emulator that matches the requested type (and API level if specified)
if RUNNING_SERIAL=$(find_ready_emulator "$EMU_TYPE" "$API_LEVEL"); then
  avd_name=$(adb -s "$RUNNING_SERIAL" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
  remember_device "$RUNNING_SERIAL"
  echo "==> Reusing running emulator: $RUNNING_SERIAL" >&2
  emit_emulator_metadata "$RUNNING_SERIAL" "$avd_name" "true" "false"
  exit 0
fi

# Validate API level against app's minSdk
if [[ -n "$API_LEVEL" ]]; then
  MIN_SDK=""
  VERSIONS_TOML="$REPO_ROOT/gradle/libs.versions.toml"
  if [[ -f "$VERSIONS_TOML" ]]; then
    MIN_SDK=$(grep '^minSdk' "$VERSIONS_TOML" | sed 's/.*= *"*\([0-9]*\)"*/\1/' || true)
  fi
  if [[ -n "$MIN_SDK" && "$API_LEVEL" -lt "$MIN_SDK" ]]; then
    echo "ERROR: API level $API_LEVEL is below the app's minSdk ($MIN_SDK)" >&2
    exit 1
  fi
fi

# Check for an existing (non-running) AVD before downloading/creating a new one
if EXISTING_AVD=$(find_existing_avd "$EMU_TYPE" "$API_LEVEL"); then
  echo "==> Found existing AVD '$EXISTING_AVD', booting..." >&2

  _android_home="${ANDROID_HOME:-}"
  if [[ -z "$_android_home" || ! -d "$_android_home" ]]; then
    if [[ -f "$REPO_ROOT/local.properties" ]]; then
      _android_home=$(grep '^sdk\.dir=' "$REPO_ROOT/local.properties" | cut -d= -f2-)
    fi
    _android_home="${_android_home:-$HOME/Library/Android/sdk}"
  fi

  EMU_BIN="$_android_home/emulator/emulator"
  if [[ -x "$EMU_BIN" ]]; then
    EMU_FLAGS=(-avd "$EXISTING_AVD" -no-audio -no-snapshot -no-boot-anim -gpu auto)
    $SHOW_UI || EMU_FLAGS+=(-no-window)

    "$EMU_BIN" "${EMU_FLAGS[@]}" </dev/null &>/dev/null &
    EMU_PID=$!

    for attempt in $(seq 1 30); do
      if NEW_SERIAL=$(find_ready_emulator "$EMU_TYPE" "$API_LEVEL"); then
        remember_device "$NEW_SERIAL"
        record_managed_emulator "$NEW_SERIAL" "$EXISTING_AVD"
        echo "==> Emulator ready: $NEW_SERIAL ($EXISTING_AVD)" >&2
        emit_emulator_metadata "$NEW_SERIAL" "$EXISTING_AVD" "false" "true"
        exit 0
      fi
      sleep 2
    done

    # Timed out — kill the emulator we launched before falling through
    kill "$EMU_PID" 2>/dev/null || true
    echo "WARN: Timed out booting '$EXISTING_AVD', falling through to setup..." >&2
  fi
fi

# No matching emulator running — set up and boot one
echo "==> Booting $EMU_TYPE emulator..." >&2

SETUP_ARGS=(--type "$EMU_TYPE")
[[ -n "$API_LEVEL" ]] && SETUP_ARGS+=(--api-level "$API_LEVEL")

"$AVD_SETUP" setup "${SETUP_ARGS[@]}" >&2

START_ARGS=(--type "$EMU_TYPE" --count 1)
[[ -n "$API_LEVEL" ]] && START_ARGS+=(--api-level "$API_LEVEL")
$SHOW_UI && START_ARGS+=(--show-ui)

"$AVD_SETUP" start "${START_ARGS[@]}" >&2

# Poll for the newly booted emulator (may take a few seconds to appear in adb)
MAX_ATTEMPTS=15
for attempt in $(seq 1 $MAX_ATTEMPTS); do
  if NEW_SERIAL=$(find_ready_emulator "$EMU_TYPE" "$API_LEVEL"); then
    avd_name=$(adb -s "$NEW_SERIAL" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
    remember_device "$NEW_SERIAL"
    record_managed_emulator "$NEW_SERIAL" "$avd_name"
    echo "==> Emulator ready: $NEW_SERIAL ($avd_name)" >&2
    emit_emulator_metadata "$NEW_SERIAL" "$avd_name" "false" "true"
    exit 0
  fi
  sleep 2
done

echo "ERROR: Failed to find booted emulator after ${MAX_ATTEMPTS} attempts" >&2
exit 1
