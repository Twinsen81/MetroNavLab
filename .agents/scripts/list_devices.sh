#!/bin/bash
# Enumerate connected ADB devices with metadata.
#
# Usage:
#   list_devices.sh [--type phone]         Machine-readable KEY=VALUE output
#   list_devices.sh --list                 Human-readable table of all devices + AVDs
#
# Stdout (default): one line per device → SERIAL=<s> MODEL=<m> PRODUCT=<p> TYPE=phone
# Stdout (--list):  formatted table with name, API, Android version, type, source
# Exit codes:  0 = at least one device/AVD  |  1 = none found

set -euo pipefail

TYPE_FILTER=""
LIST_MODE=false

while [[ $# -gt 0 ]]; do
  case "$1" in
    --type) [[ $# -lt 2 ]] && { echo "ERROR: --type requires a value" >&2; exit 1; }
            TYPE_FILTER="$2"; shift 2 ;;
    --list) LIST_MODE=true; shift ;;
    *)      echo "Usage: $0 [--type phone] [--list]" >&2; exit 1 ;;
  esac
done

# --- API level metadata ---
api_to_version() {
  case "$1" in
    36) echo "16" ;; 35) echo "15" ;; 34) echo "14" ;; 33) echo "13" ;;
    32) echo "12L" ;; 31) echo "12" ;; 30) echo "11" ;; 29) echo "10" ;;
    28) echo "9" ;; 27) echo "8.1" ;; 26) echo "8.0" ;; 25) echo "7.1" ;;
    24) echo "7.0" ;; 23) echo "6.0" ;; 22) echo "5.1" ;; 21) echo "5.0" ;;
    *) echo "?" ;;
  esac
}

api_to_codename() {
  case "$1" in
    36) echo "Baklava" ;; 35) echo "VanillaIceCream" ;; 34) echo "UpsideDownCake" ;;
    33) echo "Tiramisu" ;; 32) echo "Sv2" ;; 31) echo "S" ;;
    30) echo "R" ;; 29) echo "Q" ;; 28) echo "Pie" ;;
    27) echo "Oreo" ;; 26) echo "Oreo" ;; 25) echo "Nougat" ;;
    24) echo "Nougat" ;; 23) echo "Marshmallow" ;; 22) echo "Lollipop" ;;
    21) echo "Lollipop" ;; *) echo "" ;;
  esac
}

# Classify device type from characteristics string and AVD name
classify_type() {
  local chars="$1" avd_name="$2"
  local name_lower
  name_lower=$(echo "$avd_name" | tr '[:upper:]' '[:lower:]')
  if [[ "$chars" == *"tablet"* || "$name_lower" == *"tablet"* || "$name_lower" == *"pixel_c"* ]]; then
    echo "TABLET"
  else
    echo "PHONE"
  fi
}

# Pretty-print a model name: replace underscores with spaces
pretty_name() {
  echo "$1" | tr '_' ' '
}

# --- List mode: rich table ---
if $LIST_MODE; then
  # Collect rows as: sort_priority|api_level|name|api_display|android|type|source
  # sort_priority: 0=physical, 1=running emulator, 2=cold AVD
  ROWS=""
  RUNNING_AVDS=""

  # Connected devices
  while IFS= read -r line; do
    serial="${line%%[[:space:]]*}"
    [[ -z "$serial" ]] && continue

    model=$(echo "$line" | grep -oE 'model:[^ ]+' | cut -d: -f2 || true)
    api=$(adb -s "$serial" shell getprop ro.build.version.sdk </dev/null 2>/dev/null | tr -d '\r' || true)
    chars=$(adb -s "$serial" shell getprop ro.build.characteristics </dev/null 2>/dev/null | tr -d '\r' || true)

    local_name="${model:-unknown}"
    is_emulator=false
    avd_name=""
    source_label="PHYSICAL"
    sort_priority=0

    if [[ "$serial" == emulator-* ]]; then
      is_emulator=true
      avd_name=$(adb -s "$serial" emu avd name 2>/dev/null | head -1 | tr -d '\r' || true)
      local_name="${avd_name:-$model}"
      RUNNING_AVDS="$RUNNING_AVDS $avd_name"
      source_label="EMULATOR"
      sort_priority=1
    fi

    device_type=$(classify_type "$chars" "${avd_name:-$local_name}")
    version=$(api_to_version "$api")
    codename=$(api_to_codename "$api")
    api_display="API ${api}${codename:+ $codename}"
    android_display="Android $version"

    ROWS="${ROWS}${sort_priority}|${api}|$(pretty_name "$local_name")|${api_display}|${android_display}|${device_type}|${source_label}
"
  done < <(adb devices -l 2>/dev/null | tail -n +2 | grep -w "device")

  # Cold AVDs
  AVD_DIR="$HOME/.android/avd"
  if [[ -d "$AVD_DIR" ]]; then
    for avd_path in "$AVD_DIR"/*.avd; do
      [[ -d "$avd_path" ]] || continue
      avd_name=$(basename "$avd_path" .avd)
      config="$avd_path/config.ini"
      [[ -f "$config" ]] || continue

      # Skip if already running
      if [[ " $RUNNING_AVDS " == *" $avd_name "* ]]; then
        continue
      fi

      # Parse API level
      sysdir=$(grep '^image.sysdir.1' "$config" | cut -d= -f2- | xargs 2>/dev/null || true)
      api=$(echo "$sysdir" | grep -o 'android-[0-9]*' | grep -o '[0-9]*' || true)
      [[ -z "$api" ]] && continue

      # Parse device type
      hw_device=$(grep '^hw.device.name' "$config" | cut -d= -f2- | xargs 2>/dev/null || true)
      device_type=$(classify_type "" "${hw_device:-} ${avd_name}")

      version=$(api_to_version "$api")
      codename=$(api_to_codename "$api")
      api_display="API ${api}${codename:+ $codename}"
      android_display="Android $version"

      ROWS="${ROWS}2|${api}|$(pretty_name "$avd_name")|${api_display}|${android_display}|${device_type}|AVD (stopped)
"
    done
  fi

  if [[ -z "$ROWS" ]]; then
    echo "No devices or AVDs found." >&2
    exit 1
  fi

  # Sort: by priority asc, then API desc
  SORTED=$(echo -n "$ROWS" | sort -t'|' -k1,1n -k2,2rn)

  # Print table
  HEADER="NAME|API|ANDROID|TYPE|SOURCE"
  {
    echo "$HEADER"
    echo "$SORTED" | while IFS='|' read -r _prio _api name api_disp android dtype source; do
      echo "${name}|${api_disp}|${android}|${dtype}|${source}"
    done
  } | column -t -s '|'

  exit 0
fi

# --- Default mode: machine-readable output ---
FOUND=0

while IFS= read -r line; do
  serial="${line%%[[:space:]]*}"
  [[ -z "$serial" ]] && continue

  # Extract model and product from the `adb devices -l` line
  model=$(echo "$line" | grep -oE 'model:[^ ]+' | cut -d: -f2 || true)
  product=$(echo "$line" | grep -oE 'product:[^ ]+' | cut -d: -f2 || true)

  device_type="phone"

  # Apply type filter
  if [[ -n "$TYPE_FILTER" && "$device_type" != "$TYPE_FILTER" ]]; then
    continue
  fi

  echo "SERIAL=$serial MODEL=${model:-unknown} PRODUCT=${product:-unknown} TYPE=$device_type"
  FOUND=$((FOUND + 1))
done < <(adb devices -l 2>/dev/null | tail -n +2 | grep -w "device")

if [[ $FOUND -eq 0 ]]; then
  if [[ -n "$TYPE_FILTER" ]]; then
    echo "ERROR: No $TYPE_FILTER devices connected" >&2
  else
    echo "ERROR: No ADB devices connected" >&2
  fi
  exit 1
fi
