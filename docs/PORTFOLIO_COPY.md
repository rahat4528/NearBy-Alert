# Portfolio, Resume & LinkedIn Copy — NearBy Alert

> **Strict Honesty Rule**: Currently **`N = 0` field trip CSVs and `0` physical `batterystats` benchmark runs** have been supplied in [`docs/field-tests/`](field-tests/). Every empirical hardware/trip metric below keeps **`[MEASURE ME]`** until real CSVs and battery logs are recorded and processed with `tools/report.py`. Only verified build, test, and static analysis numbers from this repository are reported as facts.

---

## 1. Two-Sentence Elevator Pitch

**NearBy Alert** is an offline-first Android GPS destination alarm designed for Dhaka bus passengers whose routes detour unpredictably and whose phones run aggressive OEM battery killers. It combines a pure Kotlin Haversine trigger engine, a safety-bounded GPS duty-cycling policy (`100 km/h` `2x` margin), multi-layer geofence/watchdog recovery, optional Bangla (`bn-BD`) TextToSpeech announcements, and an opt-outable PostGIS stop database—without ever uploading a user's live location trail.

---

## 2. Portfolio Project Page Paragraph

### Headline
**NearBy Alert — Offline-First, Route-Independent Bus Stop Alarm for Android**

### Summary Paragraph
Designed and built a Kotlin + Jetpack Compose Android application solving a real transit problem in Bangladesh: sleeping past stops on highway coaches or missing local bus stops after unannounced route detours. Rather than relying on turn-by-turn navigation or persistent mobile data, **NearBy Alert** (`com.destinationalarm.app`) evaluates straight-line Haversine distance inside a framework-free pure Kotlin domain layer (`81` passing JVM unit tests across `:app` and `:shared`, `93.7%` Kover line coverage across core logic packages `domain/tracking`, `domain/util`, `domain/voice`, `domain/recorder` vs. `20.6%` overall `:app`, verified across `1,500` randomized safety-invariant trials), backed independently by Play Services Geofencing (`max(radius, 150 m)`, boost-only below `100 m`), WorkManager/AlarmManager watchdogs, and a 6-brand OEM setup guide. Spoken Bangla (`bn-BD`) distance cues layer over `AudioAttributes.USAGE_ALARM` without ever delaying the core siren, placeholder `.wav` clips are strictly confined to debug builds (`0` bundled in release APK), and an optional Supabase/PostGIS community stop cache reduces network traffic to `0` bytes when toggled off or built without keys. Hardware field-ride and battery drain benchmarks await physical CSV/log submission (**`N = 0` trips measured yet — `[MEASURE ME]`**).

---

## 3. Five Resume Bullets (`Built X using Y, which achieved Z`)

*(Every unmeasured hardware/trip slot keeps `[MEASURE ME]` until verified on `N` real runs.)*

- **Built** an offline-first GPS bus-stop wake-up alarm **using** Kotlin, Jetpack Compose, Hilt, Room, DataStore, and a pure-Kotlin Haversine engine (`AlarmTriggerEngine` with `100 m` accuracy filtering, 2-fix confirmation, and speed-aware early warning), **which achieved** route-independent single-fire trigger correctness across **`81` passing JVM unit tests** (`93.7%` Kover line coverage on core logic; real-bus alarm lead distance/time: **`[MEASURE ME]` across `N = 0` trips**).
- **Built** an activity- and speed-aware GPS duty-cycling controller (`LocationPolicy`) **using** Android Activity Recognition transitions (`IN_VEHICLE`, `STILL`, `WALKING`, `ON_BICYCLE`) and asymmetric hysteresis, **which achieved** zero worst-case `100 km/h x 2` boundary-overshoot violations across **`1,500` randomized property trials** and a deterministic Dhaka route CSV replay (physical adaptive vs. fixed battery delta: **`[MEASURE ME] %/hr` across `3+3` runs**).
- **Built** a multi-layer background survival architecture **using** a foreground `location` service, Play Services backup geofences (`max(radius, 150 m)` boost-only below `100 m`), `WorkManager`/`AlarmManager` watchdogs, and boot recovery plus a 6-brand **Keep It Working** guide, **which achieved** automated mid-trip kill recovery in instrumentation code (`MockLocationTripTest` compiles cleanly; OEM pocket survival rate: **`[MEASURE ME]%` across `N = 0` rides**).
- **Built** an optional crowd-sourced Dhaka bus-stop sync layer **using** Supabase (Postgres + PostGIS + `pg_trgm` RLS + Anonymous Auth), Room offline queues with temp-ID remapping (`pending_stop_actions`), and unmetered `WorkManager` sync, **which achieved** **`0` bytes uploaded** when toggled off or built without credentials and full offline cache fallback verified in repository unit tests.
- **Built** a Bangla (`bn-BD`) & English alarm audio pipeline (`NumberToBanglaFormatter`, `AlarmVoicePlayer`) plus debug-only field instrumentation (`RoomTripRecorder`, `tools/report.py`) **using** `AudioAttributes.USAGE_ALARM` with ducking, `<= 5 s` optional volume ramp, and `matplotlib` analysis, **which achieved** `0` placeholder `.wav` files in the signed `4.7 MB` R8 release APK and clean automated CSV/GPX chart generation (`1/1` passing `tools/test_report.py` unit test; field ride lead distance: **`[MEASURE ME]`**).

---

## 4. LinkedIn Launch Post

Most navigation apps assume two things that aren't true on Dhaka buses: that you have stable mobile data, and that your bus follows the route on the map.

I built **NearBy Alert** (`com.destinationalarm.app`)—an open-source, offline-first Android GPS stop alarm in Kotlin & Jetpack Compose built for sleeping intercity passengers and daily commuters.

What went into making it reliable:
- **Route-independent pure Kotlin triggers**: Haversine straight-line distance, `100 m` accuracy filtering against urban jumps, double-fix confirmation, and speed lookahead (`speed * 60 s`) verified by **`81` unit tests** (`93.7%` Kover core-logic line coverage).
- **Safety-bounded duty cycling**: `LocationPolicy` uses Activity Recognition transitions (`IN_VEHICLE` / `STILL`) clamped by a `100 km/h x 2` safety ceiling so traffic standstill never shuts off tracking.
- **OEM survival layers**: Foreground `location` service + `max(radius, 150 m)` Geofencing backup + WorkManager/AlarmManager watchdogs + 6-brand setup steps (Xiaomi, Oppo, Vivo, Realme, Samsung, Infinix/Tecno).
- **Spoken Bangla (`bn-BD`) cues**: Converts natural Bangla numerals/words (*"পাঁচশ মিটার"*, *"দেড় কিলোমিটার"*) via device TextToSpeech alongside the `USAGE_ALARM` siren (`0` placeholder `.wav`s shipped in release builds).
- **Privacy-first by construction**: Live GPS tracks stay strictly in local Room storage; optional Supabase/PostGIS community stop sync sends `0` bytes when toggled OFF or unconfigured.

Next up: publishing physical Dhaka bus telemetry using the built-in debug Trip Recorder (`tools/report.py`) and hardware `dumpsys batterystats` A/B benchmarks (`[MEASURE ME]` slots live in the repo—no invented numbers!).

Repo, Mermaid architecture diagrams, ADRs, and full case study in the comments. Would love feedback from Android engineers and fellow Dhaka commuters!

`#AndroidDev #Kotlin #JetpackCompose #OpenSource #Dhaka #MobileEngineering #OfflineFirst`

---

## 5. Eight Interview Questions About Measurements & Reliability (Honest Answers)

1. **How did you measure battery drain (`%/hr`), and why keep `[MEASURE ME]` instead of a ballpark `%`?**
   We wrote a repeatable protocol in [`docs/BATTERY_BENCHMARK.md`](BATTERY_BENCHMARK.md) comparing fixed `1,500 ms` `PRIORITY_HIGH_ACCURACY` polling against `LocationPolicy` (`>= 3` runs each, unplugged over Wi-Fi `adb tcpip 5555`, screen off, `adb shell dumpsys batterystats --reset` -> `--charged com.destinationalarm.app`). No physical device run has been logged yet (`N = 0`), so any `%` would be fabricated. Keeping `[MEASURE ME]` proves every reported number can be traced to a real `batterystats` dump and CSV.

2. **What failed or broke during development and testing before release?**
   Three real issues caught during audits changed the code:
   - **Small-radius geofence early fire**: `GeofenceManager` must register Play Services geofences at `>= 150 m` for OS reliability, which originally risked firing final alarms early for `10 m–99 m` stops. Fixed via `BackupGeofencePolicy`: `< 100 m` triggers `BOOST_TRACKING_AND_APPROACHING` (warning + high-accuracy GPS boost) instead of firing the final alarm early, plus a non-blocking `< 100 m` accuracy advisory in the picker.
   - **Coarse tier equality skipping updates**: Early polling logic only re-registered `FusedLocationProviderClient` on tier enum changes, missing interval tightening within the same tier. Fixed by comparing exact `(intervalMs, useHighAccuracy, callback != null)` and handling `ACTION_RE_EVALUATE_POLICY` broadcasts.
   - **Placeholder audio leakage**: Synthesized test `.wav` clips originally lived in `src/main/res/raw/`. Physically isolated them to `app/src/debug/res/raw/` (`DebugVoiceFallbackPlayer` vs. `NoOpVoiceFallbackPlayer` in release), verified `0` `.wav` files in `app-release.apk`.

3. **How do you separate simulated mock-GPS results from real bus rides?**
   We never treat simulated desk runs (`Lockito` or `adb emu geo fix`) as live-bus OEM/RF evidence. Every test log requires a `Real Ride` vs. `Simulated` column, mock-GPS demos must carry the `"Simulated route"` label ([`docs/CAPTURE_GUIDE.md`](CAPTURE_GUIDE.md)), and real traffic/pocket survival is tracked separately in [`docs/FIELD_TEST_PROTOCOL.md`](FIELD_TEST_PROTOCOL.md).

4. **How do you measure alarm lead time and missed stops from exported CSVs?**
   `tools/report.py` reads the debug `RoomTripRecorder` CSV (`FIX` and `EVENT` rows), finds the first `ALARM_FIRED` or `GEOFENCE_FIRED` row, computes `lead_distance_m = distance_m` at trigger, and measures **actual lead time** (`closest_approach_timestamp - alarm_timestamp`) from post-alarm fixes if the ride continued past the pin—falling back to `distance / speed` (`est`) only if recording stopped at arrival, labeled explicitly as `actual` vs. `est`.

5. **Why does the app reject fixes with `accuracy > 100 m`, and doesn't that miss fixes in tunnels?**
   Urban cell/Wi-Fi jumps can jump several hundred meters inside buildings or dense intersections like Motijheel. `AlarmTriggerEngine` drops `accuracy <= 0` or `> 100 m` fixes without resetting an in-progress streak, `LocationPolicy` shifts into `STALE_RECOVERY` (`2 s` high accuracy), and `TrackingHealthEvaluator` raises `"No GPS fix for 2+ minutes"` if no valid fix arrives for `120 s`—reporting gaps (`> 45 s`) explicitly in `tools/report.py`.

6. **How do you prevent debug logging from distorting battery numbers or leaking user location in production?**
   `RoomTripRecorder` (`DebugTripDatabase`, `TripLogScreen`, CSV/GPX `FileProvider`) lives strictly inside `app/src/debug/`. Release builds compile `NoOpTripRecorder`, leaving zero SQLite write amplification per GPS fix and zero export file providers in Play Store builds.

7. **What happens if `N` is small (`N = 3` rides on one Xiaomi phone)? Can you generalize to "all Android phones"?**
   No. Small-N telemetry is labeled explicitly as early single-device evidence (e.g., *"3 simulated/live trips on <Device>, Android <X>, <Date> — early single-device result"*). OEM background killing varies sharply across MIUI/HyperOS, ColorOS, Funtouch OS, One UI, and XOS, which is why our checklist requires at least 3 distinct OEM classes.

8. **How can an interviewer or reviewer verify every claim in this portfolio in under 2 minutes?**
   By following **How to Verify My Numbers** below: running `./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverCoreLogicReport` for code/coverage metrics and inspecting [`docs/field-tests/`](field-tests/) + running `python tools/report.py` once trip CSVs are present.

---

## 6. How to Verify My Numbers

- **Code, Lint & JVM Test Metrics (`81` tests, `93.7%` Kover core-logic line coverage)**:
  ```bash
  ./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverCoreLogicReport --no-daemon
  ```
  Outputs test XMLs in `app/build/test-results/` & `shared/build/test-results/` and Kover XML/text reports in `app/build/reports/kover/core-logic-report.txt`.
- **Field-Test Trip Metrics & Charts (`tools/report.py`)**:
  - Exported CSVs belong in [`docs/field-tests/`](field-tests/) *(currently `N = 0` files — only `.gitkeep` is present)*.
  - Regenerate charts & summary Markdown anytime:
    ```bash
    pip install -r tools/requirements.txt
    python -m unittest discover -s tools -p "test_*.py" -v
    python tools/report.py docs/field-tests/*.csv --out docs/field-tests
    ```
- **Hardware Battery Benchmarks**: Raw `adb shell dumpsys batterystats --charged com.destinationalarm.app` logs and Perfetto traces belong alongside the table in [`docs/BATTERY_BENCHMARK.md`](BATTERY_BENCHMARK.md).
