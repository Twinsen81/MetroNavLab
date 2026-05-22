#!/bin/bash
# AVD lifecycle management for E2E testing.
#
# Usage:
#   avd_setup.sh setup [--type phone|tablet] [--api-level N]     # Download system images + create AVDs
#   avd_setup.sh start [--type phone|tablet] [--api-level N] [--count N] [--show-ui]  # Boot N instances
#   avd_setup.sh stop                            # Shut down managed emulators
#   avd_setup.sh teardown                        # Delete managed AVDs
#   avd_setup.sh status                          # Show managed AVDs and their status

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "$0")" && pwd)"
UITESTS_DIR="$(cd "$SCRIPT_DIR/.." && pwd)"
REPO_ROOT="$(cd "$UITESTS_DIR/.." && pwd)"
DEVICES_JSON="${DEVICES_JSON:-$UITESTS_DIR/devices.json}"
EMULATOR_CONFIG="${EMULATOR_CONFIG:-$UITESTS_DIR/emulator_config.ini}"

# Resolve ANDROID_HOME: env var (if valid) → local.properties → $HOME fallback
if [[ -z "${ANDROID_HOME:-}" ]] || [[ ! -d "${ANDROID_HOME:-}" ]]; then
  if [[ -f "$REPO_ROOT/local.properties" ]]; then
    ANDROID_HOME=$(grep '^sdk\.dir=' "$REPO_ROOT/local.properties" | cut -d= -f2-)
  fi
  ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
fi
export ANDROID_HOME
SDKMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager"
AVDMANAGER="$ANDROID_HOME/cmdline-tools/latest/bin/avdmanager"
EMULATOR_BIN="$ANDROID_HOME/emulator/emulator"

BOOT_TIMEOUT=180

# --- Validate API level against app's minSdk ---
validate_api_level() {
  local api_level="$1"
  [[ -z "$api_level" ]] && return 0
  local versions_toml="$REPO_ROOT/gradle/libs.versions.toml"
  local min_sdk=""
  if [[ -f "$versions_toml" ]]; then
    min_sdk=$(grep '^minSdk' "$versions_toml" | sed 's/.*= *"*\([0-9]*\)"*/\1/' || true)
  fi
  if [[ -n "$min_sdk" && "$api_level" -lt "$min_sdk" ]]; then
    echo "ERROR: API level $api_level is below the app's minSdk ($min_sdk)"
    exit 1
  fi
}

# --- Architecture detection ---
detect_image_key() {
  local arch
  arch=$(uname -m)
  if [[ "$arch" == "arm64" || "$arch" == "aarch64" ]]; then
    echo "system_image_arm64"
  else
    echo "system_image_x86"
  fi
}

IMAGE_KEY=$(detect_image_key)

# --- Prerequisites ---
check_prerequisites() {
  local missing=()
  [[ -d "$ANDROID_HOME" ]] || missing+=("ANDROID_HOME ($ANDROID_HOME) not found")
  [[ -x "$SDKMANAGER" ]]   || missing+=("sdkmanager not found at $SDKMANAGER")
  [[ -x "$AVDMANAGER" ]]   || missing+=("avdmanager not found at $AVDMANAGER")
  [[ -x "$EMULATOR_BIN" ]] || missing+=("emulator not found at $EMULATOR_BIN")
  command -v adb >/dev/null || missing+=("adb not found in PATH")
  command -v jq >/dev/null  || missing+=("jq not found (brew install jq)")

  if [[ ${#missing[@]} -gt 0 ]]; then
    echo "ERROR: Missing prerequisites:"
    for m in "${missing[@]}"; do echo "  - $m"; done
    exit 1
  fi
}

# --- Find an existing AVD (e.g., created via Android Studio) matching type and API ---
# Scans $HOME/.android/avd/ config files. Skips e2e_* AVDs (managed by this script).
# Returns a single JSON config line on stdout, or returns 1 if none found.
find_existing_avd() {
  local type="$1"
  local api_level="$2"
  local avd_dir="$HOME/.android/avd"

  for avd_path in "$avd_dir"/*.avd; do
    [[ -d "$avd_path" ]] || continue
    local name config
    name=$(basename "$avd_path" .avd)
    config="$avd_path/config.ini"
    [[ -f "$config" ]] || continue

    # Skip e2e_ AVDs — already handled by devices.json lookup
    [[ "$name" == e2e_* ]] && continue

    # Check API level from system image path
    local sysdir avd_api
    sysdir=$(grep '^image.sysdir.1' "$config" | cut -d= -f2- | xargs 2>/dev/null || true)
    avd_api=$(echo "$sysdir" | grep -o 'android-[0-9]*' | grep -o '[0-9]*' || true)
    [[ "$avd_api" == "$api_level" ]] || continue

    # Check type via hw.device.name and AVD name
    local hw_device name_lower hw_lower
    hw_device=$(grep '^hw.device.name' "$config" | cut -d= -f2- | xargs 2>/dev/null || true)
    name_lower=$(echo "$name" | tr '[:upper:]' '[:lower:]')
    hw_lower=$(echo "$hw_device" | tr '[:upper:]' '[:lower:]')
    local is_tablet=false
    [[ "$hw_lower" == *"tablet"* || "$hw_lower" == *"pixel_c"* || "$name_lower" == *"tablet"* ]] && is_tablet=true

    case "$type" in
      tablet) $is_tablet || continue ;;
      phone)  $is_tablet && continue ;;
    esac

    # Construct system image string from sysdir path
    local sys_image
    sys_image=$(echo "$sysdir" | sed 's|/$||; s|/|;|g')

    jq -n -c \
      --arg name "$name" \
      --arg type "$type" \
      --arg profile "$hw_device" \
      --argjson api "$api_level" \
      --arg imgkey "$IMAGE_KEY" \
      --arg sysimg "$sys_image" \
      '{name: $name, type: $type, device_profile: $profile, api_level: $api, ($imgkey): $sysimg}'
    return 0
  done
  return 1
}

# --- Read device definitions, optionally filtered by type and/or api level ---
# When --api-level is given, tries to find a matching entry in devices.json first.
# If none exists, checks for an existing AVD, then synthesizes a config as last resort.
read_devices() {
  local type_filter="${1:-}"
  local api_level="${2:-}"

  if [[ ! -f "$DEVICES_JSON" ]]; then
    echo "ERROR: $DEVICES_JSON not found"
    exit 1
  fi

  if [[ -n "$api_level" ]]; then
    # Try exact match in devices.json (type + api_level)
    local filter=".[] | select(.api_level == $api_level)"
    [[ -n "$type_filter" ]] && filter="$filter | select(.type == \"$type_filter\")"
    local matched
    matched=$(jq -c "$filter" "$DEVICES_JSON")
    if [[ -n "$matched" ]]; then
      echo "$matched"
    else
      # Check for an existing AVD (e.g., Android Studio) before synthesizing
      local existing
      existing=$(find_existing_avd "${type_filter:-phone}" "$api_level" 2>/dev/null || true)
      if [[ -n "$existing" ]]; then
        echo "$existing"
      else
        # Synthesize a device config for the requested api level
        local synth_type="${type_filter:-phone}"
        local profile="pixel_7"
        [[ "$synth_type" == "tablet" ]] && profile="pixel_c"
        local arch_suffix="arm64-v8a"
        [[ "$IMAGE_KEY" == "system_image_x86" ]] && arch_suffix="x86_64"
        jq -n -c \
          --arg name "e2e_${synth_type}_api${api_level}" \
          --arg type "$synth_type" \
          --arg profile "$profile" \
          --argjson api "$api_level" \
          --arg imgkey "$IMAGE_KEY" \
          --arg sysimg "system-images;android-${api_level};google_apis;${arch_suffix}" \
          '{name: $name, type: $type, device_profile: $profile, api_level: $api, ($imgkey): $sysimg}'
      fi
    fi
  elif [[ -n "$type_filter" ]]; then
    jq -c ".[] | select(.type == \"$type_filter\")" "$DEVICES_JSON"
  else
    jq -c '.[]' "$DEVICES_JSON"
  fi
}

# --- Apply emulator_config.ini overrides to an AVD ---
apply_config_overrides() {
  local avd_name="$1"
  local avd_config="$HOME/.android/avd/${avd_name}.avd/config.ini"
  if [[ -f "$EMULATOR_CONFIG" && -f "$avd_config" ]]; then
    echo "==> [$avd_name] Applying hardware overrides"
    while IFS= read -r line; do
      [[ "$line" =~ ^#.*$ || -z "$line" ]] && continue
      local key="${line%%=*}"
      key=$(echo "$key" | xargs)
      grep -v "^${key} *=" "$avd_config" > "${avd_config}.tmp" || true
      mv "${avd_config}.tmp" "$avd_config"
      echo "$line" >> "$avd_config"
    done < "$EMULATOR_CONFIG"
  fi
}

# --- Create a single AVD ---
create_avd() {
  local avd_name="$1" system_image="$2" device_profile="$3"
  echo "no" | "$AVDMANAGER" create avd \
    --name "$avd_name" \
    --package "$system_image" \
    --device "$device_profile" \
    --force \
    2>/dev/null
  apply_config_overrides "$avd_name"
}

# --- SETUP: Download system images and create AVDs ---
cmd_setup() {
  local type_filter="${1:-}"
  local api_level="${2:-}"
  check_prerequisites
  validate_api_level "$api_level"

  local label="all devices"
  [[ -n "$type_filter" ]] && label="$type_filter devices"
  [[ -n "$api_level" ]] && label="$label (API $api_level)"
  echo "==> Setting up AVDs ($label) from $DEVICES_JSON"

  local existing_avds
  existing_avds=$("$AVDMANAGER" list avd 2>/dev/null | grep "Name:" | awk '{print $2}' || true)

  local count=0
  while IFS= read -r device; do
    local name system_image device_profile
    name=$(echo "$device" | jq -r '.name')
    system_image=$(echo "$device" | jq -r ".$IMAGE_KEY")
    device_profile=$(echo "$device" | jq -r '.device_profile')

    if [[ "$system_image" == "null" || -z "$system_image" ]]; then
      echo "ERROR: No $IMAGE_KEY defined for device '$name'"
      exit 1
    fi

    if echo "$existing_avds" | grep -qx "$name"; then
      echo "==> [$name] AVD already exists, skipping creation"
    else
      echo "==> [$name] Downloading system image: $system_image"
      yes | "$SDKMANAGER" --install "$system_image" 2>/dev/null || true

      echo "==> [$name] Creating AVD with profile '$device_profile'"
      create_avd "$name" "$system_image" "$device_profile"
      echo "==> [$name] AVD created"
    fi
    count=$((count + 1))
  done < <(read_devices "$type_filter" "$api_level")

  if [[ $count -eq 0 ]]; then
    echo "ERROR: No devices found${type_filter:+ for type '$type_filter'}"
    exit 1
  fi
  echo "==> Setup complete ($count AVD(s))"
}

# --- Check if a managed AVD is already running and booted ---
# Outputs serial on stdout. Returns 0 if healthy, 1 otherwise.
# Kills unhealthy instances (offline/stuck) as a side effect.
check_running_avd() {
  local target_avd="$1"
  while IFS= read -r serial; do
    [[ "$serial" == emulator-* ]] || continue
    local avd_name
    avd_name=$(adb -s "$serial" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
    if [[ "$avd_name" == "$target_avd" ]]; then
      local boot_complete
      boot_complete=$(adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
      if [[ "$boot_complete" == "1" ]]; then
        echo "$serial"
        return 0
      else
        echo "    [$target_avd] Found on $serial but not healthy, stopping" >&2
        adb -s "$serial" emu kill 2>/dev/null || true
        sleep 2
        return 1
      fi
    fi
  done < <(adb devices 2>/dev/null | awk '{print $1}')
  return 1
}

# --- START: Boot emulators and wait for them to be ready ---
cmd_start() {
  local type_filter="${1:-}"
  local count="${2:-1}"
  local show_ui="${3:-false}"
  local api_level="${4:-}"
  check_prerequisites
  validate_api_level "$api_level"

  local label="all"
  [[ -n "$type_filter" ]] && label="$type_filter"
  [[ -n "$api_level" ]] && label="$label API $api_level"
  echo "==> Starting $count $label emulator instance(s) per device"

  local total_expected=0
  local launched=0
  local reused=0

  while IFS= read -r device; do
    local name system_image device_profile
    name=$(echo "$device" | jq -r '.name')
    system_image=$(echo "$device" | jq -r ".$IMAGE_KEY")
    device_profile=$(echo "$device" | jq -r '.device_profile')

    # Download system image once per device (not per clone)
    local image_downloaded=false

    local i=0
    while [[ $i -lt $count ]]; do
      local avd_name="$name"
      [[ $count -gt 1 ]] && avd_name="${name}_${i}"

      # Ensure the AVD exists (handles synthesized configs and parallel clones)
      if ! "$AVDMANAGER" list avd 2>/dev/null | grep -q "Name: $avd_name"; then
        if ! $image_downloaded; then
          echo "==> Downloading system image: $system_image"
          yes | "$SDKMANAGER" --install "$system_image" 2>/dev/null || true
          image_downloaded=true
        fi
        echo "==> Creating AVD: $avd_name"
        create_avd "$avd_name" "$system_image" "$device_profile"
      fi

      total_expected=$((total_expected + 1))

      # Reuse healthy running emulators; kill-and-relaunch unhealthy ones
      if check_running_avd "$avd_name" > /dev/null; then
        echo "==> [$avd_name] Already running and healthy, reusing"
        reused=$((reused + 1))
      else
        echo "==> Launching emulator: $avd_name"
        local window_flag="-no-window"
        [[ "$show_ui" == "true" ]] && window_flag=""
        "$EMULATOR_BIN" -avd "$avd_name" \
          $window_flag -no-audio -no-snapshot -wipe-data -no-boot-anim \
          -gpu auto \
          </dev/null &>/dev/null &
        launched=$((launched + 1))
      fi

      i=$((i + 1))
    done
  done < <(read_devices "$type_filter" "$api_level")

  if [[ $total_expected -eq 0 ]]; then
    echo "ERROR: No devices to start${type_filter:+ for type '$type_filter'}"
    exit 1
  fi

  if [[ $launched -eq 0 ]]; then
    echo "==> All $total_expected emulator(s) already running, no launch needed"
  else
    if [[ $reused -gt 0 ]]; then
      echo "==> Launched $launched new + reused $reused existing emulator(s)"
    fi
    # Wait for all emulators to boot
    echo "==> Waiting for $total_expected emulator(s) to be ready (timeout: ${BOOT_TIMEOUT}s)..."
    sleep 10

    local elapsed=10
    while [[ $elapsed -lt $BOOT_TIMEOUT ]]; do
      local booted=0
      while IFS= read -r serial; do
        local boot_complete
        boot_complete=$(adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
        if [[ "$boot_complete" == "1" ]]; then
          booted=$((booted + 1))
        fi
      done < <(adb devices 2>/dev/null | grep "emulator-" | awk '{print $1}')

      if [[ $booted -ge $total_expected ]]; then
        echo "==> All $total_expected emulator(s) booted"
        break
      fi

      echo "    $booted/$total_expected booted... (${elapsed}s)"
      sleep 5
      elapsed=$((elapsed + 5))
    done

    if [[ $elapsed -ge $BOOT_TIMEOUT ]]; then
      echo "ERROR: Timeout waiting for emulators to boot"
      adb devices -l 2>/dev/null
      exit 1
    fi
  fi

  # Configure each booted emulator (also wakes up idle/paused emulators)
  local started_serials=()
  while IFS= read -r serial; do
    local boot_complete
    boot_complete=$(adb -s "$serial" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r' || true)
    if [[ "$boot_complete" == "1" ]]; then
      echo "==> Configuring $serial"
      # Disable animations
      adb -s "$serial" shell settings put global window_animation_scale 0
      adb -s "$serial" shell settings put global transition_animation_scale 0
      adb -s "$serial" shell settings put global animator_duration_scale 0
      # Keep screen on while plugged in (emulators are always "plugged in")
      adb -s "$serial" shell settings put global stay_on_while_plugged_in 3
      # Long screen timeout as fallback
      adb -s "$serial" shell settings put system screen_off_timeout 1800000
      # Disable lock screen
      adb -s "$serial" shell locksettings set-disabled true 2>/dev/null || true
      # Dismiss any current lock screen / keyguard
      adb -s "$serial" shell wm dismiss-keyguard 2>/dev/null || \
        adb -s "$serial" shell input keyevent 82
      # Switch to gesture navigation to hide the persistent taskbar on tablets.
      # Kaspresso's system dialog safety falsely detects the Nexus Launcher taskbar
      # as a system dialog and sends KEYCODE_BACK to suppress it, which navigates
      # the app backwards and eventually kills it.
      adb -s "$serial" shell cmd overlay enable com.android.internal.systemui.navbar.gestural 2>/dev/null || true
      started_serials+=("$serial")
    fi
  done < <(adb devices 2>/dev/null | grep "emulator-" | awk '{print $1}')

  echo "==> Ready emulators: ${started_serials[*]}"
}

# --- STOP: Shut down managed e2e_* emulators only ---
cmd_stop() {
  echo "==> Stopping managed emulators (e2e_* AVDs only)"
  local stopped=0
  while IFS= read -r serial; do
    local avd_name
    avd_name=$(adb -s "$serial" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
    if [[ "$avd_name" == e2e_* ]]; then
      echo "    Stopping $serial ($avd_name)"
      adb -s "$serial" emu kill 2>/dev/null || true
      stopped=$((stopped + 1))
    else
      echo "    Skipping $serial ($avd_name) — not a managed AVD"
    fi
  done < <(adb devices 2>/dev/null | grep "emulator-" | awk '{print $1}')
  if [[ $stopped -gt 0 ]]; then
    sleep 3
  fi
  echo "==> Stopped $stopped managed emulator(s)"
}

# --- TEARDOWN: Delete managed AVDs ---
cmd_teardown() {
  echo "==> Tearing down AVDs"
  while IFS= read -r avd_name; do
    if [[ "$avd_name" == e2e_* ]]; then
      echo "    Deleting AVD: $avd_name"
      "$AVDMANAGER" delete avd --name "$avd_name" 2>/dev/null || true
    fi
  done < <("$AVDMANAGER" list avd 2>/dev/null | grep "Name:" | awk '{print $2}')
  echo "==> Teardown complete"
}

# --- STATUS: Show managed AVDs ---
cmd_status() {
  echo "==> Managed AVDs (e2e_*):"
  "$AVDMANAGER" list avd 2>/dev/null | grep -A2 "Name: e2e_" || echo "    (none)"
  echo ""
  echo "==> Connected emulators:"
  adb devices -l 2>/dev/null | grep "emulator-" || echo "    (none)"
}

# --- Main ---
CMD="${1:-}"
shift || true

case "$CMD" in
  setup)
    type_filter=""
    api_level=""
    while [[ $# -gt 0 ]]; do
      case "$1" in
        --type)      type_filter="$2"; shift 2 ;;
        --api-level) api_level="$2"; shift 2 ;;
        *) echo "Unknown arg: $1"; exit 1 ;;
      esac
    done
    cmd_setup "$type_filter" "$api_level"
    ;;
  start)
    type_filter=""
    count=1
    show_ui=false
    api_level=""
    while [[ $# -gt 0 ]]; do
      case "$1" in
        --type)      type_filter="$2"; shift 2 ;;
        --count)     count="$2"; shift 2 ;;
        --show-ui)   show_ui=true; shift ;;
        --api-level) api_level="$2"; shift 2 ;;
        *) echo "Unknown arg: $1"; exit 1 ;;
      esac
    done
    cmd_start "$type_filter" "$count" "$show_ui" "$api_level"
    ;;
  stop)     cmd_stop ;;
  teardown) cmd_teardown ;;
  status)   cmd_status ;;
  *)
    echo "Usage: avd_setup.sh {setup|start|stop|teardown|status}"
    echo ""
    echo "Commands:"
    echo "  setup [--type phone|tablet] [--api-level N]              Download system images and create AVDs"
    echo "  start [--type phone|tablet] [--api-level N] [--count N] [--show-ui]  Boot N emulator instances"
    echo "  stop                                     Shut down all managed emulators"
    echo "  teardown                                 Delete all managed AVDs"
    echo "  status                                   Show AVDs and running emulators"
    exit 1
    ;;
esac
