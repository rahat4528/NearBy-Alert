# Manual Testing Checklist (Dhaka Bus Conditions & OEM Reliability)

Verify every item below on physical Android devices before shipping to production.

---

## 1. Mock-Location Simulation (Automated `MockLocationTripTest` & Manual GPS Route)

### Automated End-to-End Test (`MockLocationTripTest`)
`MockLocationTripTest` drives the real `TrackingForegroundService` and `WatchdogRecoveryHelper` via Play Services `FusedLocationProviderClient` mock locations across two test cases (`mockLocationDrivesTrackingForegroundServiceToTriggerAlarmOnce` and `watchdogRestoresTrackingAfterMidTripStopAndCompletesAlarm`).

1. **On an Android Emulator (Google Play / Google APIs system image)**:
   ```powershell
   # Install debug + instrumentation APKs and run connectedDebugAndroidTest:
   .\gradlew.bat installDebug installDebugAndroidTest --no-daemon
   adb shell appops set com.destinationalarm.app android:mock_location allow
   .\gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.destinationalarm.app.MockLocationTripTest --no-daemon
   ```
   *(If FusedLocationProvider lacks an initial location on a cold emulator, open Google Maps once or push one fix from **Extended Controls -> Location** first.)*

2. **On a Physical Android Phone**:
   - Enable **Settings -> About phone -> Build number (7 taps) -> Developer options**.
   - Under **Select mock location app**, choose **NearBy Alert** (`com.destinationalarm.app`), **or** grant via ADB over USB/Wi-Fi:
     ```powershell
     adb shell appops set com.destinationalarm.app android:mock_location allow
     .\gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.destinationalarm.app.MockLocationTripTest --no-daemon
     ```
   - When finished, reset **Select mock location app** back to **Nothing** (or `adb shell appops set com.destinationalarm.app android:mock_location default`) before field rides.

### Manual Route Simulation
1. Enable **Developer Options** on test phone and install a mock GPS route app (e.g., *Lockito* or *Fake GPS Route*), then select it under **Select mock location app**.
2. **Route-Independence Test**:
   - Pin **Farmgate** (`23.7561, 90.3872`) with radius `300 m`.
   - Simulate a bus starting at **Uttara House Building** (`23.8759, 90.3996`) traveling south on Airport Rd, then detouring via **Mohakhali → Gulshan 1 → Hatirjheel → Karwan Bazar** instead of Farmgate flyover.
   - **Expected**: Remaining Haversine distance updates continuously; when entering the `300 m` straight-line circle, **Approaching** fires early (when `speed * 60s > 300m`) and the **Final Alarm** triggers after **2 consecutive in-radius fixes**.
3. **Poor Accuracy Rejection Test**:
   - Inject/simulate a jump fix with `accuracy > 100 m` inside the target radius followed by a valid fix outside.
   - **Expected**: No false alarm triggers.
4. **Single-Trigger Guarantee**:
   - Remain inside the `300 m` radius for 2 minutes after tapping **Stop Alarm** / verify during ringing.
   - **Expected**: Alarm fires strictly once per trip (unless user taps **Snooze 1 min**).

---

## 2. Locked-Screen, Silent/DND & Alarm Escalation Tests

1. Put the device on **Silent / Vibrate / Do Not Disturb (DND)** mode and lower Media volume to `0%`.
2. Tap **Test Alarm** in Settings (or trigger arrival via mock GPS) while the screen is **locked with PIN/Pattern**.
3. **Verify**:
   - Screen turns on automatically and `AlarmActivity` renders **over the lock screen**.
   - Audio plays loudly on `USAGE_ALARM` stream and pauses/ducks background music/YouTube.
   - Phone vibrates strongly according to the selected vibration pattern.
4. **Escalation Test (60 s)**:
   - Do not touch the screen for `60 seconds`.
   - **Expected**: At `60 s`, UI badge changes to `ESCALATED ALARM (60s)`, volume ramps to `100%`, and vibration switches to continuous high-intensity vibration.
5. **Snooze Test**:
   - Tap **Snooze 1 min**, immediately lock the screen.
   - **Expected**: Sound/vibration stop; after `~60 seconds`, `SnoozeReceiver` wakes `AlarmPlaybackService` and re-displays `AlarmActivity` over the lock screen.
6. **Stop Test**:
   - Tap **I'm Awake / Stop Alarm**.
   - **Expected**: Sound, vibration, tracking notification, and active trip all stop cleanly, and original system alarm stream volume is restored.

---

## 3. Doze Mode & App-Killed Recovery Tests

1. Start tracking to a stop 5 km away. Turn off screen and unplug USB (or simulate unplug via ADB).
2. Force Doze mode via ADB:
   ```bash
   adb shell dumpsys battery unplug
   adb shell dumpsys deviceidle force-idle
   ```
3. Check after 5–15 minutes:
   - Verify `TrackingForegroundService` notification still exists (`adb shell dumpsys activity services com.destinationalarm.app`).
   - Simulate approaching target with mock GPS or verify `GeofenceBroadcastReceiver` fires when entering geofence.
4. Reset battery state when done:
   ```bash
   adb shell dumpsys battery reset
   adb shell dumpsys deviceidle unforce
   ```
5. **Reboot Recovery Test**:
   - While a trip is active, reboot the phone.
   - **Expected**: `BootCompletedReceiver` restarts `TrackingForegroundService`, backup geofence, and watchdog automatically.
6. **Health Warning Tests**:
   - Turn off **Location / GPS** mid-trip → Critical `"GPS is turned off"` banner & notification appear.
   - Discharge or spoof battery `< 15%` (`adb shell dumpsys battery set level 12`) → Low battery warning banner appears.
   - Block GPS signal (shielded room / indoor basement) for `2+ min` → `"No GPS fix for 2+ minutes"` warning appears.

---

## 4. Per-OEM Reliability Checks (Bangladesh Devices)

Verify onboarding + **Keep It Working** steps on at least one device per brand:

- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**:
  - Autostart ON, Battery saver = *No restrictions*, *Show on Lock screen* + *Display pop-up windows while running in background* ON, Padlock in Recents.
  - Verify full-screen alarm wakes screen while locked.
- **Oppo (ColorOS) & Realme (Realme UI)**:
  - *Allow background activity* + *Allow auto-launch* ON, Battery optimization = *Don't optimize*, *Sleep Standby Optimization* OFF, locked in Recents.
- **Vivo / iQOO (Funtouch OS)**:
  - *High background power consumption* ON, iManager *Autostart* ON, locked in Recents.
- **Samsung (One UI)**:
  - App Battery = *Unrestricted*, added to *Never sleeping apps*, Power Saving Mode OFF.
- **Infinix / Tecno / itel (XOS / HiOS)**:
  - Phone Master *Auto-start Management* ON, Battery = *Unrestricted*, Power Marathon OFF, locked in Recents.

---

## 5. Long-Trip Soak Test (3+ Hours)

1. Start tracking on a 3+ hour inter-city bus trip (e.g. Dhaka → Chattogram / Sylhet / Bogura) with screen off in pocket.
2. Confirm:
   - Far-away adaptive polling (`45 s` far stationary / `20 s` far moving via `LocationPolicy`) keeps battery drain low (`[MEASURE ME]` %/hr — measure using `docs/BATTERY_BENCHMARK.md`).
   - Transition to `10 s` at `10 km` and `1.5 s` high accuracy at `2 km` occurs smoothly.
   - Final alarm wakes passenger reliably at the highway drop-off stop.
