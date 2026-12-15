#!/usr/bin/env bash
set -euo pipefail

# Debug/staging helper ONLY. Contains zero changes to app source or release builds.
# Always label demos captured using this script as "Simulated route".

MODE="${1:-emulator}"

case "$MODE" in
  emulator)
    echo "Feeding SIMULATED ROUTE via emulator console (adb emu geo fix): Farmgate -> Shahbagh, Dhaka..."
    echo "Set your destination to Shahbagh (23.7389, 90.3958) with 500 m radius inside the debug app first."
    read -r -p "Press Enter once the trip is armed and screen is locked/ready..."
    WAYPOINTS=(
      "90.3872 23.7561"
      "90.3886 23.7524"
      "90.3902 23.7481"
      "90.3910 23.7450"
      "90.3936 23.7418"
      "90.3955 23.7395"
      "90.3958 23.7390"
      "90.3958 23.7389"
    )
    for pt in "${WAYPOINTS[@]}"; do
      lng="${pt%% *}"
      lat="${pt##* }"
      echo "Simulated GPS -> lat=$lat lng=$lng"
      adb emu geo fix "$lng" "$lat"
      sleep 2
    done
    echo "Simulated route completed."
    ;;
  phone-lockito)
    echo "Physical phone staging via Lockito / Fake GPS Route (zero production code change):"
    echo "1. Grant mock-location app-op (or select Lockito in Developer Options -> Select mock location app)."
    echo "2. In Lockito, build a simulated route: Uttara -> Mohakhali -> Gulshan detour -> Farmgate."
    echo "3. When done capturing, run '$0 reset-mock' before real bus rides."
    adb shell appops set com.destinationalarm.app android:mock_location allow || true
    ;;
  reset-mock)
    adb shell appops set com.destinationalarm.app android:mock_location default
    echo "Reset android:mock_location back to default."
    ;;
  *)
    echo "Usage: $0 [emulator|phone-lockito|reset-mock]" >&2
    exit 1
    ;;
esac
