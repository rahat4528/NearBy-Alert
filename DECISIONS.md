# Architectural & Engineering Decisions (`DECISIONS.md`)

This log records every major technical decision, alternative considered, and trade-off made while building **NearBy Alert (DestinationAlarm)**.

---

## 1. Single-Config App Name (`APP_TITLE`)
- **Decision**: Define `APP_TITLE` in `gradle.properties`, injected into `resValue("string", "app_name", ...)` and `BuildConfig.APP_TITLE`.
- **Rationale**: Renaming the working title from `"DestinationAlarm"` to `"NearBy Alert"` (or any future brand name) requires changing a single line with zero code edits across layouts or manifests.

## 2. Single `:app` Module with Clean Architecture Packages
- **Decision**: Organize `:app` into `domain/`, `data/`, `di/`, `service/`, and `ui/` packages instead of splitting into 5+ Gradle subprojects.
- **Rationale**: Keeps incremental Gradle builds fast while preserving strict dependency boundaries (`domain` has zero Android framework imports and runs pure JVM unit tests).

## 3. Swappable `MapProvider` Interface — OpenStreetMap Default + Build-Flagged Google Maps
- **Decision**: Abstract map rendering behind `MapProvider` (`OsmMapProvider` using OSMDroid as default, `GoogleMapProvider` as optional alternative gated by `ENABLE_GOOGLE_MAPS` in `gradle.properties` + `MAPS_API_KEY` in `local.properties`).
- **Rationale**: Guarantees 100% free operation without billing or API keys for Bangladeshi users and open-source evaluation, while allowing Google Maps to be enabled via build flag + API key without touching UI code.

## 4. `GeocodingProvider` Interface with Room Cache & Nominatim Rate Limiter
- **Decision**: Route search & reverse geocoding through `GeocodingProvider` (`CompositeGeocodingProvider`) backed by:
  1. Built-in `DhakaOfflineHubs` (28 major Dhaka bus stands/interchanges for instant offline lookup).
  2. Room `cached_geocodes` table (30-day TTL on forward queries and `~11 m` 4-decimal-place reverse-geocode grid keys).
  3. OpenStreetMap Nominatim guarded by a `Mutex` enforcing a minimum `1,100 ms` delay between requests and an identifying `User-Agent`, strictly respecting Nominatim's 1 req/s usage policy.
  4. Device `Geocoder` and optional Google Places SDK (only when `ENABLE_GOOGLE_MAPS` + `MAPS_API_KEY` are present and Google Maps is selected).

## 5. Pure Kotlin `AlarmTriggerEngine` Parameters
- **Accuracy Threshold (`100 m`)**: Fixes with `accuracy <= 0` or `accuracy > 100 m` are ignored without resetting the consecutive-fix counter.
  - *Trade-off*: Prevents wild 300 m–2 km cell-tower jumps inside Dhaka concrete canyons from triggering false alarms, while still allowing `10 m–80 m` urban GPS fixes to confirm arrival even for `10 m–100 m` radii.
- **Double Confirmation (`2` consecutive in-radius fixes)**: Single GPS glitches cannot trigger the alarm; any valid out-of-radius fix resets the counter to `0`.
- **Speed-Aware Early Warning (`speed * 60 s > radiusMeters`)**: Fast highway buses (e.g., `72 km/h = 20 m/s` → `1,200 m` in 60 s) receive an early `"Approaching"` warning at `distance <= radius + speed * 60 s` (plus optional `2x radius` warning for slower city buses).
- **Once-Per-Trip Guarantee**: `TriggerState.hasFiredFinalAlarm` permanently locks out duplicate final triggers for that trip.

## 6. Adaptive GPS Polling & Battery Target (`< 5% / hour`)
- **Decision**: `AdaptiveLocationPolicy` switches intervals dynamically:
  - `> 10 km`: `30 s` interval (`PRIORITY_BALANCED_POWER_ACCURACY`)
  - `2 km – 10 km`: `10 s` interval (`PRIORITY_BALANCED_POWER_ACCURACY`)
  - `<= 2 km` (or `<= 1.5x radius`): `1.5 s` interval (`PRIORITY_HIGH_ACCURACY`)
- **WakeLock Scope**: `TrackingForegroundService` does **not** hold a continuous 3-hour `PARTIAL_WAKE_LOCK`. It relies on `FusedLocationProviderClient` wakeups and acquires a brief 10-second `PARTIAL_WAKE_LOCK` only during trigger transitions, while `AlarmPlaybackService` holds a bounded wake lock only while actively ringing.

## 7. Play Store Compliance for Battery & Background Location
- **Decision**: Do **not** declare `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` or trigger the silent whitelist dialog; instead explain battery optimization in Onboarding and open `Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`. Show an explicit **Background Location Disclosure** dialog before launching `ACCESS_BACKGROUND_LOCATION`.
- **Rationale**: Google Play rejects apps that request `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` without a narrow exempted category, and strictly requires prominent disclosure before `ACCESS_BACKGROUND_LOCATION`.

## 8. Resource-Backed English & Bangla Localization (`enableSplit = false`)
- **Decision**: Place 100% of UI copy in `res/values/strings.xml` and `res/values-bn/strings.xml`, apply runtime locale switching via `Context.localizedFor(language)`, and set `bundle.language.enableSplit = false` in `app/build.gradle.kts`.
- **Rationale**: Ensures Google Play AAB distribution never strips Bangla resources on English-configured phones when the user switches to Bangla inside Settings.

## 9. Multi-Layer Recovery Without Misleading UI State
- **Decision**: Combine `TrackingForegroundService` (`START_STICKY`) + Play Services `GeofenceManager` backup + `TrackingWatchdogWorker` (15-min WorkManager + 5-min AlarmManager ping) + `BootCompletedReceiver`. If OS restrictions block starting the foreground service after reboot, post `"Tap to resume your trip"` and show a red `"TRACKING STOPPED • TAP TO RESUME"` card on `HomeScreen`.
- **Rationale**: Never mislead a sleeping passenger into believing an alarm is armed when background tracking has died.
