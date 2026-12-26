# Testing Guide & Battery Measurement Procedure (`TESTING.md`)

> See also [docs/TESTING_CHECKLIST.md](docs/TESTING_CHECKLIST.md) for the device QA sign-off table and [docs/BATTERY_BENCHMARK.md](docs/BATTERY_BENCHMARK.md) for the repeatable benchmark script.

---

## 1. Automated Tests

### Unit Tests (JVM — no emulator required)
```bash
./gradlew testDebugUnitTest :shared:testDebugUnitTest
```
Covers (`81` unit tests total: `76` in `:app`, `5` in `:shared`):
- **Core Trigger, Distance & Duty-Cycling (`:app`)**:
  - `DistanceCalculatorTest`: Haversine straight-line distance accuracy, radius clamping (`10 m–20 km`), coordinate/unit formatting.
  - `AlarmTriggerEngineTest`: accuracy filtering (`<= 0` or `> 100 m`), 2-consecutive-fix confirmation, streak reset on exit, speed-aware early warning (`speed * 60 s > radius`), once-per-trip firing, invalid coordinate rejection.
  - `BackupGeofencePolicyTest`: enforces `max(selectedRadius, 150 m)` geofence registration and suppresses direct geofence arrival triggers when `< 100 m`.
  - `LocationPolicyTest` & `SimulatedPolicyCsvReplayTest`: activity-aware (`IN_VEHICLE`, `STILL`, `WALKING`, `ON_BICYCLE`) and speed/distance intervals, `100 km/h` `2x`-margin safety ceiling property checks, hysteresis, and recorded trip CSV replay.
  - `AlarmEscalationPolicyTest` (`<= 5 s` optional gradual ramp, instant target volume when disabled, `60 s` full escalation), `DestinationEntityContractTest`, `AdaptiveLocationPolicyTest`, `EtaCalculatorTest`, `TrackingHealthEvaluatorTest`, `SimulatedBusTripIntegrationTest`.
- **Voice, Quick Access, Community Stops & Field Recorder (`:app`)**:
  - `NumberToBanglaFormatterTest` & `VoiceAnnouncementSchedulerTest`: Bangla numeral/word conversion (`১০০`, `৫০০`, `১ কিলোমিটার`, `দেড় কিলোমিটার`) and non-repeating threshold scheduling.
  - `TripControlUseCaseTest` & `GlanceWidgetStateMapperTest`: shared start/cancel state transitions, permission/GPS checks, and widget state mapping.
  - `StopDeduplicatorTest`, `StopSyncPlannerTest`, `StopRepositoryOfflineFallbackTest`: spatial/name dedup, incremental bbox sync planning, offline Room fallback.
  - `WearBridgeTest`, `TripExportFormatterTest`, `OemReliabilityGuideTest`, `DestinationPickerViewModelTest`.
- **Wear Data Layer Contract (`:shared`)**:
  - `WearProtocolCodecTest` & `WearEventDeduplicatorTest`.

### Instrumented End-to-End Mock-Location Test (`MockLocationTripTest`)
`app/src/androidTest/java/com/destinationalarm/app/MockLocationTripTest.kt` drives the **real `TrackingForegroundService`** and **`WatchdogRecoveryHelper`** via `FusedLocationProviderClient` mock locations and Hilt `E2eEntryPoint` (without UI mocks).

What `MockLocationTripTest` executes today (`2` tests):
1. `mockLocationDrivesTrackingForegroundServiceToTriggerAlarmOnce`:
   - Grants location (`FINE`, `COARSE`, Android 10+ `ACCESS_BACKGROUND_LOCATION`), `POST_NOTIFICATIONS` (Android 13+), and `android:mock_location allow` via `UiAutomation` (skips cleanly via `Assume.assumeTrue` if mock locations remain disallowed).
   - Saves `"Shahbagh E2E"` (`23.7389, 90.3958`, `300 m` radius) via `DestinationRepository` and starts `TrackingForegroundService` (`ACTION_START`).
   - Feeds 4 mock GPS fixes (`accuracy = 10f`, `speed = 11f`, `1,200 ms` apart) from Farmgate (`23.7561, 90.3872`) -> Bangla Motor (`23.7450, 90.3910`) -> two consecutive fixes inside `300 m` (`23.7395, 90.3955` and `23.7390, 90.3958`).
   - Waits up to `15 s` and asserts `trackingState.alarmTriggered == true`, `alarmStateHolder.state.value.isRinging == true`, and `destinationName == "Shahbagh E2E"`.
   - Feeds one more in-radius fix (`23.7389, 90.3958`) and asserts `destinationId` does not re-trigger.
2. `watchdogRestoresTrackingAfterMidTripServiceStopAndCompletesAlarm`:
   - Saves `"Motijheel Watchdog E2E"` (`23.7330, 90.4172`, `300 m` radius), starts `TrackingForegroundService`, and pushes an initial far fix (`23.7561, 90.3872`).
   - Simulates a mid-trip service termination (`context.stopService(...)` + resets in-memory `TrackingSessionManager` while Room retains the active destination), calls `WatchdogRecoveryHelper.verifyAndRecover(context.applicationContext)`, and asserts `TrackingForegroundService` restarts automatically.
   - Feeds 2 in-radius fixes (`23.7335, 90.4172` and `23.7330, 90.4172`) and asserts the restored service triggers `AlarmPlaybackService` once for `"Motijheel Watchdog E2E"`.

#### How to Run `MockLocationTripTest` on Emulator or Real Phone
```bash
# 1. Grant mock-location app-op (and runtime permissions on real devices if needed)
adb shell appops set com.destinationalarm.app android:mock_location allow

# 2. Run the instrumented E2E suite on a connected emulator or USB-debugging phone
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.destinationalarm.app.MockLocationTripTest --no-daemon
```
*(Note: Requires a booted Android emulator or physical Android device attached over `adb`; unit-only JVM CI environments cannot run `connectedDebugAndroidTest`.)*

---

## 2. Manual Mock-GPS Simulation (Stage / Venue Fallback)

1. Install **Lockito** or **Fake GPS Route** and select it in **Developer Options -> Select mock location app**.
2. Create a route across Dhaka (e.g., *Uttara House Building -> Mohakhali -> detour via Gulshan 1 -> Farmgate*).
3. Open **NearBy Alert**, pick **Farmgate** with `300 m` radius, tap **Confirm**, and lock the phone screen.
4. Start the mock route and verify:
   - Persistent notification updates distance live.
   - Early approaching alert appears when entering `radius + speed * 60 s`.
   - Full-screen lock-screen alarm wakes the screen over lock on the 2nd consecutive in-radius fix.

---

## 3. Locked-Screen, Silent Mode & 60 s Escalation Test

1. Set device to **Silent / DND** and turn Media volume to `0`.
2. Tap **Test Alarm** on Home/Settings, or lock the screen immediately after starting a short mock route.
3. Verify `AlarmActivity` opens over the lock screen, plays via `USAGE_ALARM`, and vibrates.
4. Leave untouched for **60 seconds** -> verify the badge switches to escalated alarm, volume increases, and vibration intensifies.
5. Tap **Snooze 1 min**, lock screen, wait `60 s` -> verify `SnoozeReceiver` re-triggers the alarm.
6. Tap **I'm Awake / Stop Alarm** -> verify playback, vibration, and tracking stop cleanly.

---

## 4. Doze Mode & Killed-App Recovery Test

```bash
# Force Doze on a connected test device
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle

# Verify TrackingForegroundService stays alive
adb shell dumpsys activity services com.destinationalarm.app

# Test battery < 15% warning banner
adb shell dumpsys battery set level 12

# Restore normal battery reporting when finished
adb shell dumpsys battery reset
adb shell dumpsys deviceidle unforce
```
- **Swipe from Recents**: Start a trip, swipe NearBy Alert from Recents, wait for `TrackingWatchdogReceiver` / `TrackingWatchdogWorker` (or reboot the phone to test `BootCompletedReceiver`). Verify tracking resumes automatically or posts `"Tap to resume your trip"`, and `HomeScreen` reflects real status (`ALARM PAUSED` vs `ALARM ACTIVE`).

---

## 5. Per-OEM Manual Verification (Bangladesh Devices)

Follow **Keep It Working** inside the app for each ROM:
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Autostart ON, Battery saver -> *No restrictions*, *Show on Lock screen* + *Display pop-up windows while running in background* ON, Lock in Recents.
- **Oppo (ColorOS) & Realme (Realme UI)**: *Allow background activity* + *Allow auto-launch* ON, Battery optimization -> *Don't optimize*, *Sleep Standby Optimization* OFF, locked in Recents.
- **Vivo / iQOO (Funtouch OS)**: *High background power consumption* ON, iManager *Autostart* ON, locked in Recents.
- **Samsung (One UI)**: App Battery -> *Unrestricted*, added to *Never sleeping apps*, Power Saving OFF.
- **Infinix / Tecno / itel (XOS / HiOS)**: Phone Master *Auto-start Management* ON, Battery -> *Unrestricted*, Power Marathon OFF, locked in Recents.

---

## 6. Battery Usage Measurement Procedure

**Status: Not yet measured (`N = 0` runs recorded yet — `[MEASURE ME]`).** When hardware measurements are completed, report them in the form `"Measured on <phone>, Android <x>, <N> runs, <date>"` (marking simulated mock-GPS routes explicitly).

### Configured Polling Modes (`LocationPolicy`)
| Trip Condition | Location Priority & Interval | Measured Drain (`% / hr`) |
| :--- | :--- | :--- |
| Far & stationary (`> 10 km`, speed `< 1.5 m/s`, `STILL`) | `PRIORITY_BALANCED_POWER_ACCURACY`, `45 s` (clamped by `100 km/h` `2x` safety ceiling) | **Not yet measured** |
| Far moving (`> 10 km`) | `PRIORITY_BALANCED_POWER_ACCURACY`, `20 s` | **Not yet measured** |
| Mid range (`2 km – 10 km`) | `PRIORITY_BALANCED_POWER_ACCURACY`, `10 s` | **Not yet measured** |
| Close approach (`<= 2 km` or `<= 1.5x radius` or fast highway lookahead) | `PRIORITY_HIGH_ACCURACY`, `1.5 s – 2 s` | **Not yet measured** |

### How to Measure on a Physical Device (`dumpsys batterystats`)
Follow the full repeatable fixed vs. adaptive benchmark protocol in [docs/BATTERY_BENCHMARK.md](docs/BATTERY_BENCHMARK.md):
```bash
# 1. Fully charge or record starting battery %, unplug USB or use adb battery unplug, and reset batterystats
adb shell dumpsys battery unplug
adb shell dumpsys batterystats --reset

# 2. Run a fixed-interval baseline trip and an adaptive LocationPolicy trip over the same scripted mock/real route
#    with screen off (recommended: at least 60 minutes per run, 3 runs each).

# 3. Record ending battery % and extract per-UID drain stats after each run:
adb shell dumpsys batterystats --charged com.destinationalarm.app > batterystats_run.txt
```
Compute `drain_per_hour = (battery_start - battery_end) / duration_hours` alongside `Estimated power use (mAh)` for `com.destinationalarm.app` from `batterystats_run.txt`.

---

## 7. Voice Announcements & Audio Routing Checklist

See [docs/VOICE_ASSETS.md](docs/VOICE_ASSETS.md) covering missing Bangla voice installation, muted volume/DND, Bluetooth headphones, incoming call interruption, and locked-screen recovery.

---

## 8. Known Issues, Fixes & How to Verify Numbers

- **Fixes from code audits already shipped**:
  - `BackupGeofencePolicy` prevents Android's `150 m` Play Services geofence floor from prematurely sounding final alarms on `< 100 m` stops (triggers `BOOST_TRACKING_AND_APPROACHING` + picker notice).
  - `TrackingForegroundService` compares `(intervalMs, useHighAccuracy)` explicitly so policy tightening triggers immediately rather than being skipped on same-tier enums.
  - `NoOpVoiceFallbackPlayer` excludes synthesized placeholder `.wav` clips from release builds (`app/src/debug/res/raw/` only).
- **Pending field-test & hardware risks (`N = 0` CSVs yet)**: Physical OEM task killers, indoor/metal-bus GPS drops, and real `dumpsys batterystats` fixed-vs-adaptive deltas have zero recorded runs yet (`[MEASURE ME]`).
- **How to verify**: All trip CSVs belong in `docs/field-tests/` and are summarized via `python tools/report.py docs/field-tests/*.csv --out docs/field-tests`; automated unit/lint numbers are verified via `./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverCoreLogicReport --no-daemon`.
