#!/usr/bin/env bash
# Capture a screenshot via adb and downscale it to fit the 2000px multi-image
# API limit. Output PNG path is printed on stdout.
#
# Usage:
#   screenshot.sh <device_serial> <output_path>
#
# Why this exists: raw `adb screencap -p` returns PNGs at the device's native
# resolution (e.g. 1080x2424 on a Pixel 8). Anything >2000px on either
# dimension trips "image exceeds the dimension limit for many-image requests"
# and kills the session. Always go through this script for verify-on-device
# evidence.
#
# Failure mode: if no downscaler is available (sips / magick / convert), the
# script exits non-zero rather than printing a path to an oversized PNG — the
# whole point of this helper is to prevent oversized images from ever being
# read back.

set -euo pipefail

if [ $# -ne 2 ]; then
    echo "usage: $0 <device_serial> <output_path>" >&2
    exit 2
fi

device="$1"
out="$2"
max_dim=1600

mkdir -p "$(dirname "$out")"

# `/data/local/tmp/` is the standard ADB-writable scratch path; `/sdcard/` can
# be unavailable on some emulator/profile configurations. Suffix combines
# epoch seconds (BSD-portable, no %N), PID, and $RANDOM so concurrent or
# back-to-back invocations don't collide.
suffix="$(date +%s)_$$_${RANDOM}"
tmp_remote="/data/local/tmp/_verify_${suffix}.png"
tmp_local="${TMPDIR:-/tmp}/verify_screenshot_${suffix}.png"

cleanup() {
    adb -s "$device" shell rm -f "$tmp_remote" >/dev/null 2>&1 || true
    rm -f "$tmp_local"
}
trap cleanup EXIT

adb -s "$device" shell screencap -p "$tmp_remote"
adb -s "$device" pull "$tmp_remote" "$tmp_local" >/dev/null

# Resize on the local temp, then atomic mv into place. Avoids leaving an
# oversized raw at $out if the resize fails or is interrupted mid-flight.
if command -v sips >/dev/null 2>&1; then
    sips -Z "$max_dim" "$tmp_local" --out "$tmp_local" >/dev/null
elif command -v magick >/dev/null 2>&1; then
    magick "$tmp_local" -resize "${max_dim}x${max_dim}>" "$tmp_local"
elif command -v convert >/dev/null 2>&1; then
    convert "$tmp_local" -resize "${max_dim}x${max_dim}>" "$tmp_local"
else
    echo "error: no downscaler available (need sips, magick, or convert);" \
         "refusing to emit a raw screencap that would exceed the 2000px API limit" >&2
    exit 1
fi

mv "$tmp_local" "$out"
echo "$out"
