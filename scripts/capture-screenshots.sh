#!/usr/bin/env bash
set -euo pipefail

OUT_DIR="${OUT_DIR:-docs/images}"
mkdir -p "$OUT_DIR"

SCREENS=(
  "01-home:Home Screen (Set Destination + Favorites + 3-Step Card)"
  "02-pick-destination:Destination Picker (Map + Search / Drop Pin)"
  "03-radius:Radius Picker Sheet (Distance Circle + Presets)"
  "04-tracking:Active Tracking Screen (Live Map + Distance + Status)"
  "05-lock-screen-alarm:Lock-Screen Wake-Up Alarm (AlarmActivity)"
  "06-ready-check:Phone Setup / Permissions / OEM Keep-It-Working Checklist"
  "07-settings-bangla:Settings Screen in Bangla + Voice Announcements"
  "08-dark-mode:Dark Mode View (Night Bus Readability)"
)

capture_one() {
  local name="$1"
  local out_file="${OUT_DIR}/${name}.png"
  adb exec-out screencap -p > "$out_file"
  if [ ! -s "$out_file" ]; then
    echo "ERROR: Empty screenshot written to $out_file" >&2
    exit 1
  fi
  echo "Saved: $out_file ($(wc -c < "$out_file") bytes)"
}

if [ "${1:-}" = "--single" ] && [ -n "${2:-}" ]; then
  capture_one "$2"
  exit 0
fi

echo "Interactive real-device screenshot capture -> $OUT_DIR/"
echo "Tip: Run './scripts/adb-demo-mode.sh on' first if you want a clean status bar."
echo ""

for item in "${SCREENS[@]}"; do
  slug="${item%%:*}"
  desc="${item#*:}"
  read -r -p "Navigate phone to [$desc], then press Enter to capture '${slug}.png' (or 's' to skip): " reply
  if [ "$reply" = "s" ] || [ "$reply" = "S" ]; then
    echo "Skipped $slug."
    continue
  fi
  capture_one "$slug"
done

echo ""
echo "Done. Remember to run './scripts/adb-demo-mode.sh off' when finished."
