#!/bin/bash
# Resolve a single ADB device serial, with optional fuzzy matching and type filtering.
#
# Usage: resolve_device.sh [--device <serial>] [--filter <str>] [--type phone]
#
# Stdout: DEVICE=<serial>
# Exit codes:  0 = resolved  |  1 = no match or ambiguous
#
# Device memory: persists last-used serial in /tmp/.metronavlab-device-<repo-id>

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="${REPO_ROOT:-$(git rev-parse --show-toplevel 2>/dev/null)}"

DEVICE="${DEVICE:-}"
FILTER=""
TYPE_FILTER=""

while [[ $# -gt 0 ]]; do
  case "$1" in
    --device) [[ $# -lt 2 ]] && { echo "ERROR: --device requires a value" >&2; exit 1; }
              DEVICE="$2"; shift 2 ;;
    --filter) [[ $# -lt 2 ]] && { echo "ERROR: --filter requires a value" >&2; exit 1; }
              FILTER="$2"; shift 2 ;;
    --type)   [[ $# -lt 2 ]] && { echo "ERROR: --type requires a value" >&2; exit 1; }
              TYPE_FILTER="$2"; shift 2 ;;
    *)        echo "Usage: $0 [--device <serial>] [--filter <str>] [--type phone]" >&2; exit 1 ;;
  esac
done

REPO_ID=$(echo -n "$REPO_ROOT" | md5 -q)
SENTINEL="/tmp/.metronavlab-device-${REPO_ID}"

# If device was explicitly provided, use it directly
if [[ -n "$DEVICE" ]]; then
  echo "$DEVICE" > "$SENTINEL"
  echo "DEVICE=$DEVICE"
  return 0 2>/dev/null || exit 0
fi

# Get device list (optionally filtered by type)
LIST_ARGS=()
[[ -n "$TYPE_FILTER" ]] && LIST_ARGS+=(--type "$TYPE_FILTER")

DEVICES=$("$SCRIPT_DIR/list_devices.sh" "${LIST_ARGS[@]+"${LIST_ARGS[@]}"}") || exit 1

# Apply fuzzy filter if provided (case-insensitive match against model/product/serial)
if [[ -n "$FILTER" ]]; then
  FILTER_LOWER=$(echo "$FILTER" | tr '[:upper:]' '[:lower:]')
  MATCHED=""
  while IFS= read -r line; do
    serial=$(echo "$line" | grep -oE 'SERIAL=[^ ]+' | cut -d= -f2 || true)
    model=$(echo "$line" | grep -oE 'MODEL=[^ ]+' | cut -d= -f2 || true)
    product=$(echo "$line" | grep -oE 'PRODUCT=[^ ]+' | cut -d= -f2 || true)
    searchable=$(printf '%s %s %s' "$serial" "$model" "$product" | tr '[:upper:]' '[:lower:]')
    if [[ "$searchable" == *"$FILTER_LOWER"* ]]; then
      MATCHED+="$line"$'\n'
    fi
  done <<< "$DEVICES"
  MATCHED="${MATCHED%$'\n'}"

  if [[ -z "$MATCHED" ]]; then
    echo "ERROR: No device matching '$FILTER'. Connected:" >&2
    echo "$DEVICES" | while IFS= read -r l; do
      serial=$(echo "$l" | grep -oE 'SERIAL=[^ ]+' | cut -d= -f2)
      model=$(echo "$l" | grep -oE 'MODEL=[^ ]+' | cut -d= -f2)
      echo "  $serial ($model)" >&2
    done
    exit 1
  fi
  DEVICES="$MATCHED"
fi

# Count results
COUNT=$(echo "$DEVICES" | wc -l | tr -d ' ')
FIRST_SERIAL=$(echo "$DEVICES" | head -1 | grep -oE 'SERIAL=[^ ]+' | cut -d= -f2)

if [[ "$COUNT" -eq 1 ]]; then
  DEVICE="$FIRST_SERIAL"
  echo "==> Using device: $DEVICE" >&2
else
  # Multiple matches — check sentinel
  SAVED=""
  if [[ -f "$SENTINEL" ]]; then
    SAVED=$(cat "$SENTINEL")
  fi

  if [[ -n "$SAVED" ]]; then
    while IFS= read -r line; do
      serial=$(echo "$line" | grep -oE 'SERIAL=[^ ]+' | cut -d= -f2)
      if [[ "$serial" == "$SAVED" ]]; then
        DEVICE="$SAVED"
        echo "==> Using remembered device: $DEVICE" >&2
        break
      fi
    done <<< "$DEVICES"
  fi

  if [[ -z "$DEVICE" ]]; then
    echo "ERROR: Multiple devices connected. Specify one with --device <serial> or --filter <str>:" >&2
    while IFS= read -r line; do
      serial=$(echo "$line" | grep -oE 'SERIAL=[^ ]+' | cut -d= -f2)
      model=$(echo "$line" | grep -oE 'MODEL=[^ ]+' | cut -d= -f2)
      echo "  $serial ($model)" >&2
    done <<< "$DEVICES"
    exit 1
  fi
fi

echo "$DEVICE" > "$SENTINEL"
echo "DEVICE=$DEVICE"
