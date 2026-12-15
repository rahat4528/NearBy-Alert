# NearBy Alert

[![Android CI](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml/badge.svg)](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml)
[![Website & Easy Guide](https://img.shields.io/badge/Website-Live%20Guide%20%26%20Demo-0EA5E9?logo=githubpages&logoColor=white)](https://rahat4528.github.io/NearBy-Alert/)
[![Download Android APK](https://img.shields.io/badge/Download%20APK-v1.0.0%20(4.8MB)-22C55E?logo=android&logoColor=white)](https://github.com/rahat4528/NearBy-Alert/releases/latest/download/NearBy-Alert-v1.0.0.apk)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/minSdk-26-orange.svg)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-purple.svg)](gradle/libs.versions.toml)

**A route-independent, offline-first GPS wake-up alarm built to keep sleeping and distracted bus passengers in Dhaka from missing their stop.**

[Live Website & Guide (EN / বাংলা)](https://rahat4528.github.io/NearBy-Alert/) • [Direct APK Download (v1.0.0)](https://github.com/rahat4528/NearBy-Alert/releases/latest/download/NearBy-Alert-v1.0.0.apk) • [GitHub Releases](https://github.com/rahat4528/NearBy-Alert/releases/tag/v1.0.0)

---

## Direct App Install & APK Download

> **No coding or setup required for passengers.** Download directly on any Android 8.0+ phone and follow the built-in **How to Use** guide inside the app.

1. **Download the APK**: [**NearBy-Alert-v1.0.0.apk (4.8 MB)**](https://github.com/rahat4528/NearBy-Alert/releases/latest/download/NearBy-Alert-v1.0.0.apk) (or visit [**GitHub Release v1.0.0**](https://github.com/rahat4528/NearBy-Alert/releases/tag/v1.0.0) with `SHA-256: 48d91472750b231a4ce7cb3f20b9346e9ae1fbac362732d235cb79d50969dad1`).
2. **Tap & Install**: Open the downloaded APK on your phone, allow *"Install unknown apps"* for your browser if prompted once, and tap **Install**.
3. **3-Tap Ride Setup**: Open NearBy Alert -> tap **Set Destination** (or save Home/Office) -> choose **500 m / 1 km** -> lock your screen and rest. Open **How to Use** & **Keep It Working** inside the app if you use Xiaomi, Oppo, Vivo, Realme, or Samsung.

---

## The Problem Story

On highways into Dhaka and crowded local buses across the city, a conductor often announces a stop only once—or takes an unannounced detour around construction or congestion. When you fall asleep on a long ride or lose track of landmarks in heavy traffic at night, turn-by-turn navigation isn't what you need: you need an alarm that watches **straight-line distance to your chosen stop radius**, survives Xiaomi/Oppo/Vivo/Infinix background task killers with your screen locked in your pocket, optionally speaks approaching cues in Bangla, and wakes you up **even with mobile data off and your phone on silent**.

---

## Demo & Screenshots (Real Device Captures in `docs/images/`)

> **No mockups or synthetic screens.** Every media asset under [`docs/images/`](docs/images/README.md) is captured directly from a real Android device or emulator using [`docs/CAPTURE_GUIDE.md`](docs/CAPTURE_GUIDE.md). Where mock GPS (`Lockito` or `adb emu geo fix`) was used for desk staging, the demo explicitly notes **"Simulated route"**.

### Demo (Simulated Route)
![NearBy Alert simulated route demo — picks destination in 3 taps, tracks offline with screen locked in Airplane Mode, and wakes user over the lock screen](docs/images/demo.gif)  
*Simulated route (staged with mock GPS) following [`docs/DEMO_SHOTLIST.md`](docs/DEMO_SHOTLIST.md) and [`docs/CAPTURE_GUIDE.md`](docs/CAPTURE_GUIDE.md).*

| # | Screen | What It Shows | Real Capture (`docs/images/`) |
| :-: | :--- | :--- | :---: |
| **1** | **Home** | Set Destination button, active/paused card, Favorites, 3-step guide card | ![NearBy Alert home screen showing Set Destination button, saved favorites, and 3-step beginner guide](docs/images/01-home.png) |
| **2** | **Pick Destination** | Free OpenStreetMap view centered on Dhaka, stop search, dropped pin | ![NearBy Alert map destination picker showing Dhaka bus stop search and pin drop](docs/images/02-pick-destination.png) |
| **3** | **Radius Picker** | Wake-up radius circle, `1 km`–`10 m` presets, slider & `< 100 m` accuracy notice | ![NearBy Alert radius selector showing wake-up circle on map and preset chips](docs/images/03-radius.png) |
| **4** | **Active Tracking** | Live straight-line connector, distance left, adaptive policy badge | ![NearBy Alert active trip screen tracking straight-line distance offline with live status badge](docs/images/04-tracking.png) |
| **5** | **Lock-Screen Alarm** | Full-screen `AlarmActivity` over lock screen with **I'm Awake / Stop Alarm** and **Snooze 1 min** | ![NearBy Alert full-screen wake-up alarm ringing over lock screen with Stop and Snooze 1 min buttons](docs/images/05-lock-screen-alarm.png) |
| **6** | **Ready Check & OEM Setup** | Quick Phone Setup permissions & **Keep It Working** OEM battery survival guide | ![NearBy Alert permission readiness checklist and 6-brand phone battery reliability guide](docs/images/06-ready-check.png) |
| **7** | **Settings (বাংলা)** | Full Bangla interface, spoken Bangla voice controls, and `<= 5 s` optional alarm ramp | ![NearBy Alert settings screen in Bangla showing spoken voice options and optional 5 second alarm ramp](docs/images/07-settings-bangla.png) |
| **8** | **Dark Mode** | High-contrast dark theme for comfortable reading on night bus rides | ![NearBy Alert dark mode screen designed for comfortable readability on night buses](docs/images/08-dark-mode.png) |

---

## Core Features

- **3-Tap Destination Setup + Built-In User Guide**: Search cached places, pick a favorite/recent stop, or tap/long-press on OpenStreetMap; choose preset (`1 km / 500 m / 300 m / 100 m / 10 m`) or custom (`10 m–20 km`) radius with non-blocking accuracy guidance when `< 100 m` is chosen, plus a plain-language **How to Use** guide (`UserGuideScreen`).
- **Route-Independent Pure Trigger Engine (`AlarmTriggerEngine`) & Geofence Guard (`BackupGeofencePolicy`)**:
  - Haversine straight-line distance (unaffected by bus route detours).
  - Filters noisy fixes (`accuracy <= 0` or `> 100 m`) without resetting streak prematurely.
  - Requires **2 consecutive in-radius fixes** to avoid false alarms from GPS jumps.
  - Speed-aware early warning (`speed * 60 s > radius`) alerts fast highway buses earlier.
  - Fires the final alarm **once per trip** (`TripControlUseCase` / `TrackingForegroundService`).
  - Play Services Geofencing registers at `max(radius, 150 m)`: for `< 100 m` stops it posts `"Approaching"` and boosts `TrackingForegroundService` into high accuracy rather than firing the final alarm early; for `>= 100 m` it acts as an independent backup trigger.
- **Activity-Aware, Speed-Aware GPS Duty Cycling (`LocationPolicy`)**:
  - Uses optional Play Services Activity Recognition transitions (`IN_VEHICLE`, `STILL`, `WALKING`, `ON_BICYCLE`) with full speed + distance fallback if declined.
  - Enforces a safety ceiling based on `100 km/h` worst-case bus speed with a `2x` margin (`maxSafeIntervalMs`), never turns off tracking on traffic `STILL`, and applies asymmetric hysteresis.
- **Multi-Layer Recovery**: Foreground service (`foregroundServiceType="location"`) + Play Services geofence backup + WorkManager/AlarmManager watchdog + Boot recovery notification (`"Tap to resume your trip"`).

---

## Privacy & Network Behavior (Matches Actual Code)

- **Active Trips Stay 100% Local**: Live GPS tracking coordinates, active trips, favorites, recents, and settings stay strictly in local Room and Preferences DataStore. The app contains **no ads**, **no user accounts**, and **no analytics SDKs**.
- **Outbound Network Requests in `app/src/main/`** (never required once a trip is armed; turn mobile data off anytime during the ride):
  1. **Map Tiles (`tile.openstreetmap.org` / optional `GoogleMapProvider`)**: `OsmMapProvider` loads viewport map tiles only while map UI (`DestinationPickerScreen` or `ActiveTrackingScreen`) is displayed online; `GoogleMapProvider` loads Google Maps SDK tiles only when built with `ENABLE_GOOGLE_MAPS=true` + `MAPS_API_KEY` AND chosen in Settings.
  2. **Online Stop Search / Reverse Geocoding (`nominatim.openstreetmap.org`)**: `CompositeGeocodingProvider` queries Android's system `Geocoder` and throttled OSM Nominatim (`1,100 ms`) or Google Places (`MAPS_API_KEY`) only for typed search terms or tapped destination pins, caching results 30 days in Room (`cached_geocodes`); offline hubs and saved stops require zero internet.
  3. **Optional Community Dhaka Bus Stops (`OkHttpSupabaseStopService`)**: `communityStopsEnabled` defaults `true` in `SettingsDataStore`, but `OkHttpSupabaseStopService.isConfigured()` stays `false` (`0` requests sent) whenever `SUPABASE_URL` / `SUPABASE_ANON_KEY` are blank (default standalone builds). When configured and left ON while online, it sends only coarse `~6 km` bounding boxes, voluntary stop additions/votes/reports, and a passwordless anonymous auth UUID—never trip tracks or personal info. Switching **Show Community Bus Stops** OFF in Settings cancels WorkManager sync immediately (`0` bytes uploaded) and falls back cleanly to Room.

---

## Architecture Overview

Built with **MVVM + Clean Architecture** across **3 Gradle modules**, strictly separating the offline core alarm pipeline from optional enhancements:

### Modules
| Module | Role | Min SDK | Key Contents |
| :--- | :--- | :---: | :--- |
| **`:app`** | Primary Android phone app | 26 | `domain/` (pure Kotlin logic), `data/` (Room, DataStore, OkHttp, Wear bridge), `service/`, `quickaccess/`, `ui/` (Jetpack Compose Material 3 + `MapProvider`), `di/` (Hilt), plus `src/debug` Trip Recorder vs `src/release` no-op bindings |
| **`:shared`** | Shared Wear Data Layer protocol | 26 | `WearContract` paths/capabilities, `WearProtocolCodec`, `WearEventDeduplicator` (pure JVM-testable contracts shared by phone and watch) |
| **`:wear`** | Optional Wear OS companion app | 30 | `WearAlertListenerService`, `WearHapticController`, `WearMainActivity`, `WearPhoneCommandSender` (phone works identically when no watch exists) |

### Core Offline Pipeline vs. Optional Modules
- **Required Offline Alarm Pipeline**: `DestinationPickerScreen` / `TripControlUseCase` -> Room (`DestinationEntity`) -> `TrackingForegroundService` (`FusedLocationProviderClient` + `LocationPolicy` + `AlarmTriggerEngine`) + `GeofenceManager` (`BackupGeofencePolicy`) + `TrackingWatchdogWorker` -> `AlarmPlaybackService` (`USAGE_ALARM`) + `AlarmActivity`. Works with zero network, locked screen, and all optional toggles off.
- **Optional / Toggleable Modules** (zero impact on core reliability when absent, denied, or disabled):
  - **Google Maps / Places (`ENABLE_GOOGLE_MAPS`)**: Build-flagged alternative behind `MapProvider` / `GeocodingProvider`; defaults cleanly to OSMDroid + offline hubs.
  - **Community Bus Stops (`settings.communityStopsEnabled`)**: Room cache + background `CommunityStopSyncWorker` (`UNMETERED` + battery-not-low constraints) to optional Supabase/PostGIS RPCs.
  - **Spoken Bangla & English Voice (`AlarmVoicePlayer`)**: Optional Android `TextToSpeech` (`bn-BD` / `en-US`) with `NumberToBanglaFormatter` + `VoiceAnnouncementScheduler`. Synthesized placeholder `.wav` clips live only in `app/src/debug/res/raw/` (`DebugVoiceFallbackPlayer`), while release builds bind `NoOpVoiceFallbackPlayer` with zero placeholder audio clips packaged ([docs/VOICE_ASSETS.md](docs/VOICE_ASSETS.md)).
  - **Activity Recognition (`ACTIVITY_RECOGNITION`)**: Optional permission checked by `ActivityRecognitionManager`; falls back to speed/distance polling if declined.
  - **Wear OS Companion (`WearBridge`)**: `CapabilityClient` check mirrors `APPROACHING` / `ARRIVED` / distance only if a paired Wear device is reachable, failing silently after short retry.
  - **Quick-Access Surfaces**: Jetpack Glance `NearByGlanceWidget`, `TripQuickSettingsTileService` (`unlockAndRun`), and top-3 launcher shortcuts sharing `TripControlUseCase`.
  - **Debug Trip Recorder (`src/debug` only)**: `RoomTripRecorder` + `TripLogScreen` + CSV/GPX exporter for `tools/report.py` (`NoOpTripRecorder` in release builds).

- **Deep Dive & 5 Mermaid Diagrams**: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- **Architectural Decisions**: [docs/decisions/](docs/decisions/README.md) & [DECISIONS.md](DECISIONS.md)

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & UI** | Kotlin (`2.0.21`), Jetpack Compose (Material 3), English (`values`) + বাংলা (`values-bn`) |
| **Architecture & DI** | MVVM + Clean Architecture packages (`:app`, `:shared`, `:wear`), Hilt (`2.52`), Coroutines & StateFlow |
| **Location & Activity** | `FusedLocationProviderClient`, Geofencing API, Activity Recognition Transition API |
| **Maps & Geocoding** | Swappable `MapProvider` (OSMDroid `6.1.20` default, optional Google Maps SDK), cached OSM Nominatim (`1,100 ms` throttle) + offline Dhaka presets |
| **Persistence & Background** | Room (`2.6.1`), Preferences DataStore (`1.1.1`), WorkManager (`2.10.0`), AlarmManager, Jetpack Glance |
| **Optional Community Backend** | Supabase (PostgreSQL + PostGIS + `pg_trgm` + Row Level Security + Anonymous Auth), OkHttp (`4.12.0`) |
| **Speech & Audio** | Android `TextToSpeech` (`bn-BD` / `en-US`), `AudioAttributes.USAGE_ALARM`, `MediaPlayer` + `VibrationEffect` (debug-only raw placeholders isolated from release) |
| **Quality & Tooling** | JUnit4, MockK, Google Truth, Turbine, Coroutines Test, ktlint (`12.1.2`), Kover (`0.9.1`), Android Lint, Python (`tools/report.py`) |

---

## Build, Run & Test

### 1. Prerequisites & Configuration
- JDK 17 and Android SDK (`compileSdk = 35`, `minSdk = 26`).
- Copy [local.properties.example](local.properties.example) to gitignored `local.properties` and set `sdk.dir`. Leave `MAPS_API_KEY`, `SUPABASE_URL`, and `SUPABASE_ANON_KEY` blank to run offline with free OpenStreetMap.
- Change the app title from a single config property (`APP_TITLE`) or toggle Google Maps (`ENABLE_GOOGLE_MAPS`) in `gradle.properties`. See [docs/SETUP_AND_RELEASE.md](docs/SETUP_AND_RELEASE.md) and [supabase/README.md](supabase/README.md).

### 2. Verification Commands
```bash
# Style check, Android Lint, all unit tests, Kover dual coverage reports, and debug APK
./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverXmlReport koverCoreLogicReport assembleDebug --no-daemon

# End-to-end mock-GPS instrumentation test (requires emulator or real phone; see TESTING.md)
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.destinationalarm.app.MockLocationTripTest --no-daemon

# Python field-test report parser tests (requires tools/requirements.txt)
python -m unittest discover -s tools -p "test_*.py" -v

# Signed release APK / bundle (requires gitignored keystore.properties)
./gradlew assembleRelease bundleRelease
```

---

## Test, Coverage & Measurement Summary

| Check / Benchmark | Latest Observed Result | Procedure / Evidence |
| :--- | :--- | :--- |
| **Automated JVM Unit Tests** | **81 passing** (`76` in `:app`, `5` in `:shared`; `0` skipped, `0` failures, `0` errors) | `./gradlew testDebugUnitTest :shared:testDebugUnitTest` |
| **Code Quality & Builds** | **`ktlintCheck`, `lintDebug`, `lintVitalRelease`, `assembleDebug`, `assembleRelease`, `bundleRelease` green** | Signed `1.0.0-rc1` APK (`4.7 MB`, `0` placeholder `.wav` files bundled) |
| **Kover Coverage (Overall `:app`)** | **`20.6%` line** (`1778/8638`), **`18.8%` branch** (`514/2727`) | `./gradlew koverXmlReport` (excludes generated Hilt/Room/`R`/`BuildConfig` classes) |
| **Kover Coverage (Core Logic)** | **`93.7%` line** (`725/774`), **`85.4%` branch** (`276/323`) | `./gradlew koverCoreLogicReport` (`domain/tracking` `93.0%`, `domain/util` `95.7%`, `domain/voice` `96.3%`, `domain/recorder` `92.1%`) |
| **Instrumented E2E (`MockLocationTripTest`)** | **Not yet run on device/emulator** (compiles cleanly via `compileDebugAndroidTestKotlin`) | See [TESTING.md](TESTING.md) |
| **Battery Drain (`% / hr`, Fixed vs. Adaptive)** | **Not yet measured (`N = 0` runs)** | Run `adb shell dumpsys batterystats --reset` before a 1-hr+ screen-off trip, then extract `adb shell dumpsys batterystats --charged com.destinationalarm.app` per [TESTING.md](TESTING.md#6-battery-usage-measurement-procedure) and [docs/BATTERY_BENCHMARK.md](docs/BATTERY_BENCHMARK.md) |
| **Real Dhaka Bus Ride Field Metrics & OEM Matrix** | **Not yet measured (`N = 0` CSVs in `docs/field-tests/`)** (`tools.test_report` passes with `.venv` `matplotlib`/`pandas` installed from `tools/requirements.txt`) | [docs/FIELD_TEST_PROTOCOL.md](docs/FIELD_TEST_PROTOCOL.md) & [docs/TESTING_CHECKLIST.md](docs/TESTING_CHECKLIST.md) |

### Known Issues, Pre-Release Fixes & How to Verify Numbers
- **Pre-release fixes from internal audits** (full log in [docs/AUDIT_REPORT.md](docs/AUDIT_REPORT.md) & [docs/FINAL_REPORT.md](docs/FINAL_REPORT.md)):
  - *Small-radius geofence early triggers*: Radii `< 100 m` could overshoot/trigger prematurely under Android's `150 m` geofence floor — fixed in [`BackupGeofencePolicy`](app/src/main/java/com/destinationalarm/app/domain/tracking/BackupGeofencePolicy.kt) so `< 100 m` boosts GPS tracking instead of firing the final alarm early, plus a non-blocking `< 100 m` picker notice.
  - *Policy tightening skipped on identical tier enum*: Fixed [`TrackingForegroundService`](app/src/main/java/com/destinationalarm/app/service/TrackingForegroundService.kt) to diff exact `(intervalMs, useHighAccuracy)` settings and handle `ACTION_RE_EVALUATE_POLICY`.
  - *Placeholder voice clips & 15 s alarm ramp*: Moved placeholder `voice_*.wav` files strictly to `app/src/debug/res/raw/` (`0` bundled in release APK) and capped optional gradual ramp at `5 s`.
- **Open field risks (`N = 0` field rides supplied yet)**: Aggressive OEM killers (Xiaomi/Oppo/Vivo/Infinix), tunnel/metal-bus GPS loss (`accuracy > 100 m`), Android 14+ revoked full-screen intent, and hardware `bn-BD` voice/Bluetooth/call routing still await real hardware logs in `docs/field-tests/`.
- **How to verify numbers**: Run `./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverCoreLogicReport --no-daemon` for code/test metrics, and place exported CSVs in `docs/field-tests/` before running `python tools/report.py docs/field-tests/*.csv --out docs/field-tests`.

---

## Documentation Index

- [Architecture & Mermaid Diagrams](docs/ARCHITECTURE.md) | [Decision Log](DECISIONS.md) | [ADRs](docs/decisions/README.md)
- [Testing Guide & Battery Measurement Procedure](TESTING.md) | [Battery Benchmark Protocol](docs/BATTERY_BENCHMARK.md) | [Field-Test Protocol](docs/FIELD_TEST_PROTOCOL.md)
- [Privacy & Threat Model](docs/PRIVACY.md) | [Play Submission Pack](docs/release/PLAY_SUBMISSION.md) | [Play Release Checklist](docs/release/RELEASE_CHECKLIST.md) | [Voice Assets](docs/VOICE_ASSETS.md)
- [Case Study](docs/CASE_STUDY.md) | [Capture Guide](docs/CAPTURE_GUIDE.md) | [Demo Shot List](docs/DEMO_SHOTLIST.md) | [Release Signing Guide](docs/SIGNING.md) | [Contributing](CONTRIBUTING.md) | [Changelog](CHANGELOG.md)

## License

Released under the [MIT License](LICENSE).
