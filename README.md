# NearBy Alert (DestinationAlarm)

An offline-capable, reliability-first GPS destination wake-up alarm Android app built for bus commuters in **Dhaka, Bangladesh** — including sleeping long-distance highway passengers and local-bus riders whose routes can detour unexpectedly.

---

## Key Capabilities

- **3-Tap Alarm Setup**: Tap **Set Destination** → pick/search stop & wake-up radius (`10 m` to `20 km`, presets `1 km / 500 m / 300 m / 100 m / 10 m`) → tap **Set Destination Alarm**.
- **Swappable Map Layer (`MapProvider`)**: Defaults to **OpenStreetMap (`OSMDroid`) + Nominatim + built-in offline Dhaka bus hubs** (zero billing / no API key required), with **Google Maps + Places SDK** as an optional alternative.
- **Route-Independent Pure Kotlin Trigger Engine**:
  - Haversine straight-line distance (survives any bus detour).
  - Filters poor-accuracy GPS fixes (`> 100 m`) without breaking valid streaks.
  - Requires **2 consecutive in-radius fixes** to prevent false alarms from GPS jumps.
  - **Smart speed lookahead**: fires an early approaching alert if `speed * 60s > radiusMeters`.
  - Fires the final alarm **strictly once per trip**.
- **Adaptive GPS Polling**: `30 s` balanced (`> 10 km`) → `10 s` balanced (`2–10 km`) → `1.5 s` high accuracy (`<= 2 km`).
- **Wake-Up Alarm & Lock-Screen UI**: `USAGE_ALARM` audio stream (bypasses Silent/DND), gradual 15 s volume ramp, **60 s unacknowledged escalation** (100% volume + continuous vibration), full-screen intent over lock screen with **I'm Awake / Stop Alarm** and **Snooze 1 min** buttons.
- **Multi-Layer Reliability & OEM Support**:
  - Foreground service (`foregroundServiceType="location"`) + `PARTIAL_WAKE_LOCK` during transitions.
  - Backup **Play Services Geofencing API** trigger + **WorkManager & AlarmManager Watchdog** + **BootCompletedReceiver**.
  - Live health warnings: GPS off, location permission revoked, battery `< 15%`, no GPS fix for `2+ min`.
  - Guided 6-step permissions onboarding + **"Keep It Working"** per-OEM guide (Xiaomi, Oppo, Vivo, Realme, Samsung, Infinix/Tecno).
- **Privacy-First & Bilingual**: 100% on-device storage (Room + DataStore, no backend) with instant **English** and **বাংলা (Bangla)** switching, dark night-bus theme, and single-config app name (`APP_TITLE` in `gradle.properties`).

---

## Project Structure

```text
app/src/main/java/com/destinationalarm/app/
├── data/
│   ├── alarm/          # AlarmStateHolder
│   ├── health/         # SystemHealthMonitor
│   ├── local/          # Room database, DAO, entity, DataStore preferences
│   ├── location/       # FusedLocationProvider
│   ├── remote/         # DhakaOfflineHubs
│   ├── repository/     # DestinationRepositoryImpl, CompositePlaceSearchRepository, SettingsRepositoryImpl
│   └── tracking/       # TrackingSessionManager
├── di/                 # Hilt modules (Database, Location, Repository, Tracking)
├── domain/
│   ├── alarm/          # AlarmEscalationPolicy, AlarmRuntimeState
│   ├── health/         # TrackingHealthEvaluator (pure Kotlin)
│   ├── help/           # OemReliabilityGuide (EN/BN per-brand steps)
│   ├── model/          # Destination, GeoPoint, AppSettings, PlaceSearchResult
│   ├── repository/     # Repository contracts
│   ├── tracking/       # AlarmTriggerEngine, AdaptiveLocationPolicy, EtaCalculator (pure Kotlin)
│   └── util/           # DistanceCalculator (Haversine + formatting)
├── service/            # TrackingForegroundService, AlarmPlaybackService, SnoozeReceiver/Scheduler,
│                       # GeofenceManager/BroadcastReceiver, TrackingWatchdogWorker, BootCompletedReceiver
└── ui/
    ├── alarm/          # AlarmActivity (full-screen lock-screen UI)
    ├── help/           # OemHelpScreen
    ├── home/           # HomeScreen + HomeViewModel
    ├── i18n/           # AppStrings (English + Bangla)
    ├── map/            # MapProvider interface, OsmMapProvider, GoogleMapProvider
    ├── navigation/     # DestinationAlarmNavHost
    ├── onboarding/     # OnboardingScreen + OnboardingViewModel
    ├── picker/         # DestinationPickerScreen + DestinationPickerViewModel
    ├── settings/       # SettingsScreen + SettingsViewModel
    ├── theme/          # Material 3 light/night-bus dark theme
    └── tracking/       # ActiveTrackingScreen + ActiveTrackingViewModel
```

---

## Quick Start

1. Copy `local.properties.example` to `local.properties` and verify `sdk.dir`. (`MAPS_API_KEY` is optional; leave blank for free OpenStreetMap mode.)
2. To rename the app title in one place, edit `APP_TITLE` in `gradle.properties`.
3. Run unit tests & build debug APK:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

## Documentation

- [Setup, Signing & AAB/APK Release Guide](docs/SETUP_AND_RELEASE.md)
- [Manual QA & OEM Testing Checklist](docs/TESTING_CHECKLIST.md)
- [Privacy Policy Draft](docs/PRIVACY_POLICY.md)
- [Play Store Background Location & Foreground Service Declaration](docs/PLAY_STORE_BACKGROUND_LOCATION.md)
