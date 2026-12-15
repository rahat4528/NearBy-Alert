# NearBy Alert (DestinationAlarm)

[![Android CI](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml/badge.svg)](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml)
[![Coverage (Kover)](https://img.shields.io/badge/coverage-Kover_XML_in_CI-blue)](https://github.com/rahat4528/NearBy-Alert/actions/workflows/ci.yml)

An offline-capable, reliability-first GPS destination wake-up alarm Android app built for bus commuters in **Dhaka, Bangladesh** — including sleeping long-distance highway passengers and local-bus riders whose routes can detour unexpectedly.

---

## Screenshots & Core Flow (3-Tap Alarm Setup)

| Screen | What It Shows |
| :--- | :--- |
| **1. Home** | Large **Set Destination** CTA, honest Live Tracking / Stopped status card, 1-tap **Favorites** (`Home`, `Office`, `University`), **Recent Stops**, **Test Alarm**, and **Reliability Setup** chip |
| **2. Map & Radius Picker** | Free **OpenStreetMap** (`OsmMapProvider`, optional Google Maps via `ENABLE_GOOGLE_MAPS` flag), search bar with cached Nominatim + built-in Dhaka hubs, tap/long-press pin, address + coordinates, presets (`1 km / 500 m / 300 m / 100 m / 10 m`), custom `10 m–20 km` slider & meter field, live radius circle |
| **3. Active Tracking** | Live user + stop markers + straight-line connector, large remaining distance, smoothed offline ETA, speed & GPS accuracy pills, live health warning banners (`GPS off`, `Battery < 15%`, `2+ min stale fix`), **Cancel Tracking** |
| **4. Lock-Screen Alarm** | Full-screen pulsing alert over PIN/pattern lock, `USAGE_ALARM` audio + vibration, 15 s gradual ramp, 60 s escalation, large **I'm Awake / Stop Alarm** & **Snooze 1 min** buttons |
| **5. Reliability & Settings** | 6-step permissions onboarding (with prominent Background Location disclosure), **Keep It Working** guide (Xiaomi, Oppo, Vivo, Realme, Samsung, Infinix/Tecno), tone picker, vibration, volume, English / বাংলা toggle, dark night-bus mode |

---

## Architecture Overview

- **Pattern**: Single `:app` module, MVVM + Clean Architecture (`domain/`, `data/`, `di/`, `service/`, `ui/`), Hilt DI, Coroutines + Flow, Room, Preferences DataStore.
- **Swappable `MapProvider`**: `OsmMapProvider` (free, zero billing) by default; `GoogleMapProvider` switchable via `ENABLE_GOOGLE_MAPS` build flag + `MAPS_API_KEY`.
- **Rate-Limited, Cached `GeocodingProvider`**: Room cache (`cached_geocodes`, 30-day TTL) + `1,100 ms` Nominatim request throttle + offline Dhaka bus hubs (`DhakaOfflineHubs`) + optional Google Places.
- **Pure Kotlin Trigger Engine (`AlarmTriggerEngine`)**:
  - Haversine straight-line distance (route-independent).
  - Ignores poor-accuracy fixes (`> 100 m` or `<= 0 m`) without breaking streaks.
  - Requires **2 consecutive in-radius fixes** before firing.
  - **Speed-aware early warning**: fires `ApproachingWarning` when `speed * 60 s > radius`.
  - Fires final alarm **strictly once per trip**.
- **Multi-Layer Reliability**:
  - `TrackingForegroundService` (`foregroundServiceType="location"`) with `30 s / 10 s / 1.5 s` adaptive GPS intervals.
  - Independent backup `GeofenceManager` + `GeofenceBroadcastReceiver`.
  - `TrackingWatchdogWorker` (15-min WorkManager + 5-min AlarmManager ping) & `BootCompletedReceiver`.
- **Privacy-First**: Zero backend, zero accounts, zero analytics/ads; English & বাংলা (`values/strings.xml`, `values-bn/strings.xml`).

---

## Setup & How to Run

1. **Configure SDK & Optional API Key**: Copy `local.properties.example` to `local.properties` and set `sdk.dir`. Leave `MAPS_API_KEY=` blank for free OpenStreetMap mode.
2. **App Name & Build Flags**: Edit `APP_TITLE` or `ENABLE_GOOGLE_MAPS` in `gradle.properties`.
3. **Build & Test**:
   ```bash
   ./gradlew testDebugUnitTest lintDebug assembleDebug
   ./gradlew bundleRelease
   ```
   See [docs/SETUP_AND_RELEASE.md](docs/SETUP_AND_RELEASE.md) for keystore signing & Play Store release steps.

---

## Known Limitations

- **Tunnels, Flyovers & Deep Indoors**: GPS satellite signals cannot penetrate underground tunnels or steel-roofed bus terminals. When no valid GPS fix arrives for `2+ minutes`, the app displays a `"No GPS fix for 2+ minutes"` warning recommending moving closer to a bus window; Play Services network/fused fallback (`BALANCED_POWER_ACCURACY` / geofence) may still estimate coarse location from cell/Wi-Fi.
- **Dense Urban Canyons (Old Dhaka / Motijheel)**: Multipath reflections between tall buildings can cause `20–80 m` GPS drift; for ultra-small `10 m` radii, prefer `100 m–300 m` in dense city centers.
- **Aggressive OEM Task Killers**: Xiaomi MIUI/HyperOS, Oppo ColorOS, Vivo Funtouch OS, Realme UI, and Infinix/Tecno XOS can still terminate background services if the user skips the **Keep It Working** autostart & battery steps.
- **Battery Usage**: `[MEASURE ME]` — measure per device using the debug **Trip Recorder** (`tools/report.py`) or `adb shell dumpsys batterystats com.destinationalarm.app` (see [FIELD_TEST_PROTOCOL.md](docs/FIELD_TEST_PROTOCOL.md)).

---

## Project Documentation & Deliverables

- [Architectural Decisions (`DECISIONS.md`)](DECISIONS.md)
- [Testing Guide & Battery Report (`TESTING.md`)](TESTING.md)
- [Manual QA & OEM Checklist](docs/TESTING_CHECKLIST.md)
- [Field-Test Protocol & Ride Log Template](docs/FIELD_TEST_PROTOCOL.md)
- [Changelog (`CHANGELOG.md`)](CHANGELOG.md)
- [Setup, Signing & AAB/APK Build Guide](docs/SETUP_AND_RELEASE.md)
- [Privacy Policy](docs/PRIVACY_POLICY.md)
- [Play Store Background Location, Data Safety & FSI Declaration](docs/PLAY_STORE_BACKGROUND_LOCATION.md)
