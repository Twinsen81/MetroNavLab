#!/bin/bash
# Resolves various API level formats to a plain integer.
#
# Accepted inputs (case-insensitive):
#   "28"          → 28
#   "api28"       → 28
#   "android9"    → 28
#   "android 9"   → 28  (multiple args joined)
#
# Usage: resolve_api_level.sh <input>
# Stdout: plain integer (e.g., "28") or nothing on failure
# Exit:   0 = resolved, 1 = unrecognized input

set -euo pipefail

# Android version → API level mapping
# https://developer.android.com/tools/releases/platforms
android_to_api() {
  case "$1" in
    16)   echo 36 ;;
    15)   echo 35 ;;
    14)   echo 34 ;;
    13.1) echo 33 ;;
    13)   echo 33 ;;
    12.1) echo 32 ;;
    12)   echo 31 ;;
    11)   echo 30 ;;
    10)   echo 29 ;;
    9)    echo 28 ;;
    8.1)  echo 27 ;;
    8)    echo 26 ;;
    7.1)  echo 25 ;;
    7)    echo 24 ;;
    6)    echo 23 ;;
    5.1)  echo 22 ;;
    5)    echo 21 ;;
    *)    return 1 ;;
  esac
}

input="$*"
# Normalize: lowercase, trim whitespace
input=$(echo "$input" | tr '[:upper:]' '[:lower:]' | sed 's/^[[:space:]]*//;s/[[:space:]]*$//')

# Remove "android" prefix (with or without space)
if [[ "$input" =~ ^android[[:space:]]*(.+)$ ]]; then
  version="${BASH_REMATCH[1]}"
  if api=$(android_to_api "$version"); then
    echo "$api"
    exit 0
  fi
  echo "Unknown Android version: $version" >&2
  exit 1
fi

# Remove "api" prefix
if [[ "$input" =~ ^api([0-9]+)$ ]]; then
  echo "${BASH_REMATCH[1]}"
  exit 0
fi

# Plain number
if [[ "$input" =~ ^[0-9]+$ ]]; then
  echo "$input"
  exit 0
fi

echo "Unrecognized API level format: $input" >&2
echo "Examples: 28, api28, android9" >&2
exit 1
