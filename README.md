# NearBy Alert (`DestinationAlarm`)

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
3. **3-Tap Ride Setup**: Open NearBy Alert -> tap **Set Destination** (or save Home/Office) -> choose **500 m / 1 km** -> lock your screen and rest. Also open **How to Use** & **Keep It Working** inside the app if you use Xiaomi, Oppo, Vivo, Realme, or Samsung.

---

## The Problem Story

On highways into Dhaka and crowded local buses across the city, a conductor often announces a stop only once—or takes an unannounced detour around construction or congestion. When you fall asleep on a 3-hour ride from Cumilla or Gazipur, or lose track of landmarks in heavy traffic at night, turn-by-turn navigation isn't what you need: you need an alarm that watches **straight-line distance to your chosen stop radius**, survives aggressive Xiaomi/Oppo/Vivo/Infinix background task killers with your screen locked in your pocket, speaks approaching cues in Bangla (`bn-BD`), and wakes you up **even with zero mobile data and your phone on silent**.

---

## Demo & Screenshots

> **Demo GIF / Video Placeholder**: `[Insert docs/field-tests/demo.gif recorded following docs/DEMO_SCRIPT.md]`

| Screen | What It Does | Screenshot Slot |
| :--- | :--- | :---: |
| **1. Home (3-Tap Entry)** | Big **Set Destination** button, honest **Live Tracking / Stopped** status banner, 1-tap Favorites (`Home`, `Office`, `University`), Recent stops, **Test Alarm**, **Reliability Setup** | `[screenshot_home.png]` |
| **2. Map, Search & Radius Picker** | Free **OpenStreetMap** (`OsmMapProvider`) or build-flagged Google Maps, cached search (community Dhaka stops + Nominatim + offline hubs), tap/long-press pin, suggest/confirm/report community stops, `10 m–20 km` radius circle | `[screenshot_picker.png]` |
| **3. Active Tracking & Duty-Cycle Pill** | Live straight-line map overlay, remaining distance, smoothed ETA, speed & accuracy pills, live duty-cycle badge (`LocationPolicy`), and health warning banners (`GPS off`, `Battery < 15%`, `2+ min stale fix`) | `[screenshot_tracking.png]` |
| **4. Lock-Screen Wake-Up Alarm** | Pulsing full-screen `AlarmActivity` over lock screen, `USAGE_ALARM` siren + escalating vibration, complementary spoken Bangla (`bn-BD`) arrival cue, big **I'm Awake / Stop Alarm** and **Snooze 1 min** buttons | `[screenshot_alarm.png]` |
| **5. Onboarding, OEM Help & Settings** | Prominent background-location disclosure, `ACTIVITY_RECOGNITION` battery-saver rationale, 6-brand **Keep It Working** guide, EN/বাংলা switcher, Voice & Community DB controls | `[screenshot_settings.png]` |

---

## Core Features

- **3-Tap Destination Setup**: Search cached places, pick a favorite/recent stop, or tap/long-press anywhere on OpenStreetMap; set preset (`1 km / 500 m / 300 m / 100 m / 10 m`) or custom (`10 m–20 km`) radius with live circle overlay and a non-blocking accuracy recommendation whenever `< 100 m` is chosen.
- **Route-Independent Pure Trigger Engine (`AlarmTriggerEngine`) & Geofence Guard (`BackupGeofencePolicy`)**:
  - Haversine straight-line distance (unaffected by bus route detours).
  - Filters out noisy cell-tower fixes (`accuracy <= 0` or `> 100 m`) without breaking streaks.
  - Double confirmation (**2 consecutive in-radius fixes**) prevents false triggers.
  - Speed-aware early warning (`speed * 60 s > radius`) alerts fast highway buses early.
  - Fires the final alarm **strictly once per trip**.
  - Play Services Geofencing registers at `max(radius, 150 m)`: for `< 100 m` stops it fires the `"Approaching"` warning and boosts/restarts `TrackingForegroundService` in high-accuracy mode (leaving the final trigger to the live GPS service); for `>= 100 m` it acts as an independent final-alarm backup.
- **Activity-Aware, Speed-Aware GPS Duty Cycling (`LocationPolicy`)**:
  - Uses Play Services Activity Recognition transitions (`IN_VEHICLE`, `STILL`, `WALKING`, `ON_BICYCLE`) with full fallback to speed + distance if declined.
  - Enforces a mathematical safety ceiling based on `100 km/h` worst-case speed with a `2x` margin so distant/stationary relaxation (`45 s` only when `> 10 km` and stationary) never misses a stop.
  - Never disables GPS on `STILL` (traffic jams) and applies asymmetric hysteresis (`2` consecutive steps to downgrade, immediate upgrade).
- **Multi-Layer Reliability & Recovery**:
  - Foreground location service (`foregroundServiceType="location"`) paired with an independent Play Services **Geofencing API backup**, **WorkManager/AlarmManager watchdog**, and **Boot receiver** (posts `"Tap to resume your trip"` if Android blocks background start).
  - Honest UI: never pretends tracking is active if the OS kills it.
- **Spoken Bangla (`bn-BD`) & English Voice Layer (`AlarmVoicePlayer`)**:
  - Reads pure Kotlin Bangla distance words (`NumberToBanglaFormatter`: `১০০`, `৫০০`, `১ কিলোমিটার`, `দেড় কিলোমিটার`) via Android `TextToSpeech` (`bn-BD` / `en-US` voice data when installed) on `USAGE_ALARM` with temporary siren ducking and call-interruption handling. Bundled `res/raw/voice_*.wav` clips are synthesized debug-only placeholders disabled in release (`BuildConfig.DEBUG`) until studio recordings replace them (`docs/VOICE_ASSETS.md`).
- **Optional Crowd-Sourced Dhaka Bus Stops (Supabase + PostGIS)**:
  - Passwordless Anonymous Auth only; never uploads GPS tracks, trips, or PII.
  - Room offline cache (`community_stops`, `pending_stop_actions`, `sync_regions`), bilingual duplicate detection (`StopDeduplicator`), `WorkManager` unmetered/battery-aware background sync, and a complete Settings opt-out toggle.

- **Optional Wear OS Companion (`:shared` + `:wear`)**: Mirrors live distance, `APPROACHING`, and `ARRIVED` wrist vibrations (`VibrationEffect`) over Wearable Data Layer (`MessageClient`, `DataClient`, `CapabilityClient`), with remote **Stop** / **Snooze** back to the phone. Zero phone dependency when no watch is paired.
- **One-Tap Quick Access (Widget, Tile, Shortcuts)**: Jetpack Glance home-screen widget (small/medium, light/dark, EN/বাংলা, `~30 s` throttled active sync), Quick Settings `TileService` (`unlockAndRun` when locked), and top-3 dynamic launcher shortcuts sharing a single `TripControlUseCase`.

---

## Architecture Overview

Built on Clean Architecture layers across 3 Gradle modules (`:app`, `:shared`, `:wear`):

```text
app/src/main/java/com/destinationalarm/app/
├── domain/        # Pure Kotlin (0 Android deps): AlarmTriggerEngine, LocationPolicy,
│                  # StopDeduplicator, StopSyncPlanner, NumberToBanglaFormatter,
│                  # VoiceAnnouncementScheduler, TrackingHealthEvaluator, TripControlUseCase
├── data/          # Room, DataStore, OkHttp Supabase REST/RPC, PlayServicesWearBridge, Quick Access
├── service/       # TrackingForegroundService, AlarmPlaybackService, AlarmVoicePlayer,
│                  # GeofenceManager, TrackingWatchdogWorker, TripQuickSettingsTileService,
│                  # WearPhoneListenerService, ActivityRecognitionManager, BootCompletedReceiver
├── quickaccess/   # NearByGlanceWidget (Jetpack Glance AppWidget)
├── ui/            # Jetpack Compose Material 3 screens + ViewModels + MapProvider abstraction
└── di/            # Hilt SingletonComponent bindings
shared/            # Pure Wear Data Layer protocol constants, codec, and deduplicator (:shared)
wear/              # Optional Compose for Wear OS companion (:wear)
```

- **Deep Dive & 5 Mermaid Diagrams**: See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).
- **Architectural Decision Records**: See [docs/decisions/](docs/decisions/README.md) and [DECISIONS.md](DECISIONS.md).

---

## Tech Stack

| Layer | Technology |
| :--- | :--- |
| **Language & UI** | Kotlin (`2.0.21`), Jetpack Compose (Material 3), English (`values`) + বাংলা (`values-bn`) |
| **Architecture & DI** | MVVM + Clean Architecture packages, Hilt (`2.52`), Kotlin Coroutines & StateFlow |
| **Location & Activity** | `FusedLocationProviderClient`, Geofencing API, Activity Recognition Transition API |
| **Maps & Geocoding** | Swappable `MapProvider` (OSMDroid `6.1.20` default, optional Google Maps SDK), cached OSM Nominatim (`1,100 ms` throttle) + offline Dhaka presets |
| **Persistence & Background** | Room (`2.6.1`), Preferences DataStore (`1.1.1`), WorkManager (`2.10.0`), AlarmManager |
| **Optional Community Backend** | Supabase (PostgreSQL + PostGIS + `pg_trgm` + Row Level Security + Anonymous Auth), OkHttp (`4.12.0`) |
| **Speech & Audio** | Android `TextToSpeech` (`bn-BD` / `en-US`), `AudioAttributes.USAGE_ALARM`, `MediaPlayer` + `VibrationEffect` (debug-only `res/raw` placeholders disabled in release) |
| **Quality & Tooling** | JUnit4, MockK, Google Truth, Turbine, Coroutines Test, ktlint (`12.1.2`), Kover (`0.9.1`), Android Lint, Python (`tools/report.py`) |

---

## Build, Run & Test

### 1. Prerequisites & Configuration
- JDK 17 (Temurin 17 recommended) and Android SDK (`compileSdk = 35`, `minSdk = 26`).
- Copy [local.properties.example](local.properties.example) to gitignored `local.properties` and set `sdk.dir`. Leave `MAPS_API_KEY`, `SUPABASE_URL`, and `SUPABASE_ANON_KEY` blank to run completely offline with free OpenStreetMap.
- Rename the app from a single config property (`APP_TITLE`) or toggle Google Maps (`ENABLE_GOOGLE_MAPS`) in `gradle.properties`. See [docs/SETUP_AND_RELEASE.md](docs/SETUP_AND_RELEASE.md) and [supabase/README.md](supabase/README.md).

### 2. Verification Commands
```bash
# Style check, Android Lint, all unit tests, Kover dual coverage reports, and debug APK
./gradlew ktlintCheck lintDebug testDebugUnitTest koverXmlReport koverCoreLogicReport assembleDebug --no-daemon

# End-to-end mock-GPS instrumentation test (requires emulator or real phone; see docs/TESTING_CHECKLIST.md)
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.destinationalarm.app.MockLocationTripTest --no-daemon

# Python field-test report parser tests
python -m unittest discover -s tools -p "test_*.py" -v

# Signed release bundle (requires keystore.properties)
./gradlew bundleRelease
```

---

## Field-Test & Battery Benchmark Summary

All empirical field rides and on-device battery runs are marked `[MEASURE ME]` until recorded on physical hardware using the debug-only Trip Recorder (`tools/report.py`) and `adb shell dumpsys batterystats`:

| Check / Artifact | Measured Result | Protocol / Evidence |
| :--- | :--- | :--- |
| **Automated JVM Suite** | **79 unit tests passing** (`74` in `:app`, `5` in `:shared`; `0` skipped, `0 failures`, `0 errors`), `ktlintCheck` + `lintDebug` + `assembleDebug` + `assembleRelease` green | Latest local Gradle run on `main` |
| **Kover Coverage (Overall `:app`)** | **`20.2%` line** (`1743/8622`), **`18.5%` branch** (`514/2777`) | All non-generated classes across `ui/`, `service/`, `data/`, `quickaccess/`, `debug/`, and `domain/` (excludes Hilt/Room/`R`/`BuildConfig` generated code only) |
| **Kover Coverage (Core Logic)** | **`93.7%` line** (`725/774`), **`85.4%` branch** (`276/323`) | `./gradlew koverCoreLogicReport` aggregating `domain/tracking` (`93.0%`), `domain/util` (`95.7%`), `domain/voice` (`96.3%`), and `domain/recorder` (`92.1%`) |
| **Instrumented E2E (`MockLocationTripTest`)** | `[UNVERIFIED ON DEVICE]` (compiles cleanly via `:app:compileDebugAndroidTestKotlin`) | Drives real `TrackingForegroundService` + `WatchdogRecoveryHelper` (`docs/TESTING_CHECKLIST.md`) |
| **Fixed vs. Adaptive Battery Drain (`%/hr`)** | `[MEASURE ME]` | [docs/BATTERY_BENCHMARK.md](docs/BATTERY_BENCHMARK.md) |
| **Real Dhaka Bus Ride Lead Time & Gaps** | `[MEASURE ME]` (JVM policy CSV replay verified in `SimulatedPolicyCsvReplayTest`) | [docs/FIELD_TEST_PROTOCOL.md](docs/FIELD_TEST_PROTOCOL.md) |
| **OEM Kill-Survival Matrix (6 Brands)** | `[MEASURE ME]` per physical device (`docs/TESTING_CHECKLIST.md`) | [docs/TESTING_CHECKLIST.md](docs/TESTING_CHECKLIST.md) |

---

## Roadmap

- Execute multi-ride physical field tests across Dhaka city routes & intercity corridors (`docs/FIELD_TEST_PROTOCOL.md`) and publish charts in `docs/field-tests/`.
- Run 3+3 fixed vs. adaptive battery benchmarks using `dumpsys batterystats` & Perfetto (`docs/BATTERY_BENCHMARK.md`).
- Replace synthesized fallback chimes in `app/src/main/res/raw/` with native Bangla studio voice clips (`docs/VOICE_ASSETS.md`).
- Deploy production Supabase + PostGIS project (`supabase/`) and ship `v1.0.0` via [docs/RELEASE_CHECKLIST.md](docs/RELEASE_CHECKLIST.md).

---

## Documentation Index

- [Architecture & Mermaid Diagrams](docs/ARCHITECTURE.md)
- [Case Study (~1,200 words)](docs/CASE_STUDY.md)
- [Architecture Decision Records (`docs/decisions/`)](docs/decisions/README.md) & [Full Decision Log](DECISIONS.md)
- [Privacy, Data Model & Threat Model](docs/PRIVACY.md) | [Play Store Privacy Policy](docs/PRIVACY_POLICY.md) | [Background Location & FSI Justification](docs/PLAY_STORE_BACKGROUND_LOCATION.md)
- [Battery Benchmark Protocol](docs/BATTERY_BENCHMARK.md) | [Field-Test Ride Protocol](docs/FIELD_TEST_PROTOCOL.md) | [Voice Assets & Audio Checklist](docs/VOICE_ASSETS.md)
- [90s Demo Video Script](docs/DEMO_SCRIPT.md) | [Portfolio & Resume Copy](docs/PORTFOLIO_COPY.md) | [Technical Interview Prep](docs/INTERVIEW_PREP.md)
- [Release Checklist (`v1.0.0`)](docs/RELEASE_CHECKLIST.md) | [Setup & Release Guide](docs/SETUP_AND_RELEASE.md) | [Contributing](CONTRIBUTING.md)

## License

Released under the [MIT License](LICENSE).
