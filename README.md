# NearBy Alert (`DestinationAlarm`)

[![Android CI](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml/badge.svg)](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml)
[![Coverage (Kover)](https://img.shields.io/badge/coverage-Kover_XML_in_CI-blue)](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-green.svg)](LICENSE)
[![Android API](https://img.shields.io/badge/minSdk-26-orange.svg)](app/build.gradle.kts)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-purple.svg)](gradle/libs.versions.toml)

**A route-independent, offline-first GPS wake-up alarm built to keep sleeping and distracted bus passengers in Dhaka from missing their stop.**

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

- **3-Tap Destination Setup**: Search cached places, pick a favorite/recent stop, or tap/long-press anywhere on OpenStreetMap; set preset (`1 km / 500 m / 300 m / 100 m / 10 m`) or custom (`10 m–20 km`) radius with live circle overlay.
- **Route-Independent Pure Trigger Engine (`AlarmTriggerEngine`)**:
  - Haversine straight-line distance (unaffected by bus route detours).
  - Filters out noisy cell-tower fixes (`accuracy <= 0` or `> 100 m`) without breaking streaks.
  - Double confirmation (**2 consecutive in-radius fixes**) prevents false triggers.
  - Speed-aware early warning (`speed * 60 s > radius`) alerts fast highway buses early.
  - Fires the final alarm **strictly once per trip**.
- **Activity-Aware, Speed-Aware GPS Duty Cycling (`LocationPolicy`)**:
  - Uses Play Services Activity Recognition transitions (`IN_VEHICLE`, `STILL`, `WALKING`, `ON_BICYCLE`) with full fallback to speed + distance if declined.
  - Enforces a mathematical safety ceiling based on `100 km/h` worst-case speed with a `2x` margin so distant/stationary relaxation (`45 s` only when `> 10 km` and stationary) never misses a stop.
  - Never disables GPS on `STILL` (traffic jams) and applies asymmetric hysteresis (`2` consecutive steps to downgrade, immediate upgrade).
- **Multi-Layer Reliability & Recovery**:
  - Foreground location service (`foregroundServiceType="location"`) paired with an independent Play Services **Geofencing API backup**, **WorkManager/AlarmManager watchdog**, and **Boot receiver** (posts `"Tap to resume your trip"` if Android blocks background start).
  - Honest UI: never pretends tracking is active if the OS kills it.
- **Spoken Bangla (`bn-BD`) & English Voice Layer (`AlarmVoicePlayer`)**:
  - Reads pure Kotlin Bangla distance words (`NumberToBanglaFormatter`: `১০০`, `৫০০`, `১ কিলোমিটার`, `দেড় কিলোমিটার`) via Android TTS on `USAGE_ALARM` with temporary siren ducking, call-interruption handling, and automatic offline fallback to bundled `res/raw/voice_*.wav` clips when `bn-BD` TTS data is missing.
- **Optional Crowd-Sourced Dhaka Bus Stops (Supabase + PostGIS)**:
  - Passwordless Anonymous Auth only; never uploads GPS tracks, trips, or PII.
  - Room offline cache (`community_stops`, `pending_stop_actions`, `sync_regions`), bilingual duplicate detection (`StopDeduplicator`), `WorkManager` unmetered/battery-aware background sync, and a complete Settings opt-out toggle.

---

## Architecture Overview

Built on a clean, modularized package architecture inside a single `:app` Gradle module:

```text
app/src/main/java/com/destinationalarm/app/
├── domain/        # Pure Kotlin (0 Android deps): AlarmTriggerEngine, LocationPolicy,
│                  # StopDeduplicator, StopSyncPlanner, NumberToBanglaFormatter,
│                  # VoiceAnnouncementScheduler, TrackingHealthEvaluator, EtaCalculator
├── data/          # Room (destinations, cached_geocodes, community_stops, pending_stop_actions),
│                  # Preferences DataStore, OkHttp + Supabase REST/RPC + Anonymous Auth
├── service/       # TrackingForegroundService, AlarmPlaybackService, AlarmVoicePlayer,
│                  # GeofenceManager, TrackingWatchdogWorker, ActivityRecognitionManager,
│                  # CommunityStopSyncWorker, BootCompletedReceiver, SnoozeScheduler
├── ui/            # Jetpack Compose Material 3 screens + ViewModels + MapProvider abstraction
└── di/            # Hilt SingletonComponent bindings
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
| **Speech & Audio** | Android `TextToSpeech` (`bn-BD` / `en-US`), `AudioAttributes.USAGE_ALARM`, `MediaPlayer` + `VibrationEffect` + `res/raw` fallback WAVs |
| **Quality & Tooling** | JUnit4, MockK, Google Truth, Turbine, Coroutines Test, ktlint (`12.1.2`), Kover (`0.9.1`), Android Lint, Python (`tools/report.py`) |

---

## Build, Run & Test

### 1. Prerequisites & Configuration
- JDK 17 (Temurin 17 recommended) and Android SDK (`compileSdk = 35`, `minSdk = 26`).
- Copy [local.properties.example](local.properties.example) to gitignored `local.properties` and set `sdk.dir`. Leave `MAPS_API_KEY`, `SUPABASE_URL`, and `SUPABASE_ANON_KEY` blank to run completely offline with free OpenStreetMap.
- Rename the app from a single config property (`APP_TITLE`) or toggle Google Maps (`ENABLE_GOOGLE_MAPS`) in `gradle.properties`. See [docs/SETUP_AND_RELEASE.md](docs/SETUP_AND_RELEASE.md) and [supabase/README.md](supabase/README.md).

### 2. Verification Commands
```bash
# Style check, Android Lint, all unit tests, Kover coverage report, and debug APK
./gradlew ktlintCheck lintDebug testDebugUnitTest koverXmlReport assembleDebug --no-daemon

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
| **Automated JVM Suite** | **55 unit tests passing** (`0 skipped`, `0 failures`, `0 errors`), `ktlintCheck` + `lintDebug` + `assembleDebug` green | Latest CI / local Gradle run |
| **Fixed vs. Adaptive Battery Drain (`%/hr`)** | `[MEASURE ME]` | [docs/BATTERY_BENCHMARK.md](docs/BATTERY_BENCHMARK.md) |
| **Real Dhaka Bus Ride Lead Time & Gaps** | `[MEASURE ME]` (mock-GPS + CSV policy replay verified in JVM tests) | [docs/FIELD_TEST_PROTOCOL.md](docs/FIELD_TEST_PROTOCOL.md) |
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
