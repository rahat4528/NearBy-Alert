#!/usr/bin/env bash
set -euo pipefail

SECONDS_LIMIT="${1:-90}"
OUT_MP4="${2:-raw-capture.mp4}"
DEVICE_TMP="/sdcard/nearby_capture.mp4"

if [ "$SECONDS_LIMIT" -gt 180 ]; then
  echo "ERROR: adb screenrecord enforces a maximum of 180 seconds (3 minutes)." >&2
  exit 1
fi

echo "========================================================================"
echo "Recording up to ${SECONDS_LIMIT}s via adb shell screenrecord -> ${OUT_MP4}"
echo "IMPORTANT:"
echo "  1. adb shell screenrecord has a strict 3-minute (180s) max limit."
echo "  2. adb shell screenrecord captures VIDEO ONLY (NO alarm sound)."
echo "     To include real alarm sound + Bangla voice, use your phone's built-in"
echo "     screen recorder (Media sounds + Mic) or film with a second phone."
echo "Press Ctrl+C to stop early if needed."
echo "========================================================================"

trap 'echo ""; echo "Stopping screenrecord cleanly..."' INT
adb shell screenrecord --bit-rate 8000000 --time-limit "$SECONDS_LIMIT" "$DEVICE_TMP" || true
sleep 2
adb pull "$DEVICE_TMP" "$OUT_MP4"
adb shell rm -f "$DEVICE_TMP"
echo "Saved raw video (video-only): $OUT_MP4"
