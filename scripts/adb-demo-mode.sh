#!/usr/bin/env bash
set -euo pipefail

usage() {
  echo "Usage: $0 [on|off]" >&2
  exit 1
}

if [ "$#" -ne 1 ]; then
  usage
fi

MODE="$1"
case "$MODE" in
  on)
    echo "Enabling Android SystemUI Demo Mode (fixed clock 09:00, full battery, clean status bar)..."
    adb shell settings put global sysui_demo_allowed 1
    adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
    adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0900 >/dev/null
    adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 100 -e plugged false >/dev/null
    adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
    adb shell am broadcast -a com.android.systemui.demo -e command network -e mobile show -e datatype lte -e level 4 -e nosim false >/dev/null
    adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null
    echo "Demo Mode enabled. Note: Some MIUI/HyperOS/ColorOS builds ignore broadcasts unless enabled in Developer Options -> System UI demo mode."
    ;;
  off)
    echo "Disabling Android SystemUI Demo Mode..."
    adb shell am broadcast -a com.android.systemui.demo -e command exit >/dev/null || true
    adb shell settings put global sysui_demo_allowed 0
    echo "Normal status bar restored."
    ;;
  *)
    usage
    ;;
esac
