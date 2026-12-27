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

---

## 10. Debug-Only `TripRecorder` Isolation (`src/debug` vs `src/release`)
- **Context**: Field-test instrumentation must log every GPS fix, battery %, trigger state, and lifecycle event locally without adding overhead, UI clutter, or `FileProvider` exposure to production Play Store releases.
- **Options Considered**:
  1. Single Room database in `src/main/` gated by `BuildConfig.DEBUG` checks.
  2. Separate `TripRecorder` & `TripLogScreenProvider` interfaces bound to `RoomTripRecorder` + `DebugTripDatabase` + `FileProvider` inside `app/src/debug/`, and `NoOpTripRecorder` inside `app/src/release/`.
- **Choice**: Option 2 (`src/debug` vs `src/release` source sets + `tripRecorderEnabled` default `false` in DataStore).
- **Trade-offs**: Slightly more Hilt binding boilerplate across two build-type source sets, in exchange for zero recording tables, zero `FileProvider`, and zero dead Trip Log UI in release APKs/AABs.

## 11. Self-Contained CSV + GPX 1.1 Export Schema
- **Context**: `tools/report.py` needs destination coordinates, radius, fixes, and events to compute lead distance, lead time, fix intervals, accuracy, battery drain, and outage gaps.
- **Options Considered**: Export two files per ride (metadata JSON + fixes CSV) vs embed destination metadata columns (`dest_name,dest_lat,dest_lng,dest_radius_m`) into each CSV row.
- **Choice**: Embed destination metadata in the CSV and write `TripExportFormatter` as pure Kotlin (TDD first) with RFC-4180 CSV & GPX 1.1 escaping.
- **Trade-offs**: Minor column repetition per row (~30 bytes) makes exporting/sharing via Android Share Sheet a single-file action and keeps `tools/report.py` stateless.

## 12. CI Quality Gates (`ktlint` + `Kover` + Android Lint + Python Report Tests)
- **Context**: Need automated formatting, lint, test, coverage, and artifact verification on every push/PR without breaking Compose naming conventions (`@Composable fun HomeScreen()`).
- **Choice**: `org.jlleitschuh.gradle.ktlint` (`12.1.2`) configured with `.editorconfig` (`ktlint_function_naming_ignore_when_annotated_with = Composable`) + `org.jetbrains.kotlinx.kover` (`0.9.1`) excluding Hilt/Room generated classes, plus `tools.test_report` in GitHub Actions.
- **Trade-offs**: Requires running `./gradlew ktlintFormat` before committing Kotlin edits if formatting drifts, while keeping CI strictly deterministic on a fresh clone.

## 13. Tag-Triggered Release Workflow (`v*`)
- **Context**: Release tags (`v*`) must build signed APK + AAB automatically without committing any keystore or passwords.
- **Choice**: `.github/workflows/release.yml` decodes `ANDROID_KEYSTORE_BASE64` and writes `keystore.properties` dynamically from GitHub repository secrets, then attaches `app-release.apk`, `app-release.aab`, and `mapping.txt` to a GitHub Release with auto-generated commit notes.
- **Trade-offs**: Tag pushes fail fast if signing secrets are unconfigured, preventing accidental unsigned release artifacts.

## 14. Activity-Aware GPS Duty Cycling & Hard Safety Ceiling (`LocationPolicy`)
- **Context**: Fixed high-accuracy GPS polling drains battery on multi-hour Dhaka and intercity bus trips, yet relaxing intervals purely on activity detection risks missing stops when buses accelerate out of congestion or enter highway stretches.
- **Choice**: Implemented a pure Kotlin `LocationPolicy` state machine driven by distance, radius, speed, `DetectedActivityType`, accuracy, and time since last fix, with:
  1. A hard mathematical safety ceiling `maxSafeIntervalMs = floor(((distance + radius) / (100 km/h * 2)) * 1000)` (clamped >= `250 ms`) so a worst-case 100 km/h bus (with factor-2 safety margin = ~55.56 m/s) cannot travel from outside the radius (`d > R`) to completely past the far side (`d + R`) between two fixes.
  2. Never stopping GPS on `STILL`: buses in Dhaka traffic report `STILL` repeatedly, so `STILL` keeps `10 s` balanced polling at mid-range and only relaxes to `45 s` when `distance > 10 km` and speed `< 1.5 m/s`, while Geofencing API backup stays active.
  3. Asymmetric hysteresis: escalating precision happens immediately in 1 step, while downgrading precision requires 2 consecutive matching observations to prevent boundary flapping.
  4. Optional `ACTIVITY_RECOGNITION` runtime permission with clear onboarding rationale; declining falls back cleanly to GPS speed + distance logic.
- **Trade-offs**: Higher battery savings when stationary far away (`> 10 km`), balanced with immediate wake-up to `1.5 s–2 s` high-accuracy polling whenever distance closes, speed exceeds 54 km/h within highway lookahead, activity changes to moving, or fixes become stale (`> 60 s`).

## 15. Optional Supabase + PostGIS Community Bus-Stop Architecture
- **Context**: Commuters need Dhaka local stop names (including Bangla & English variants), but adding a backend must never violate the app's offline alarm guarantee or expose passenger travel history.
- **Choice**: Built an optional Supabase backend (Postgres + PostGIS + `pg_trgm` + Row Level Security + passwordless Anonymous Auth) behind `SupabaseStopService` + `StopRepositoryImpl` backed by Room (`community_stops`, `pending_stop_actions`, `sync_regions`) and `CommunityStopSyncWorker` (`NetworkType.UNMETERED` + `setRequiresBatteryNotLow(true)`). Switching off **Enable Crowd-Sourced Bus Stops** in Settings halts all network calls and cancels background sync jobs.
- **Trade-offs**: Lightweight `OkHttpClient` REST/RPC integration avoids heavy Supabase SDK transitive dependencies and keeps pure unit testing fast, while requiring explicit RLS + SQL trigger enforcement on the Supabase project side.

## 16. Client + Server Bilingual Stop Deduplication
- **Context**: Different riders may suggest the same stop with minor spelling differences (`Farmgate` vs `Farm Gate`, Bangla vs English) while nearby distinct stops still need to coexist.
- **Choice**: Enforced matching thresholds (`150 m` spatial radius + `0.55` similarity ratio after stripping noise tokens like `bus`, `stand`, `বাস`, `স্ট্যান্ড`) both in Postgres `BEFORE INSERT` trigger (`pg_trgm` + `ST_DWithin`) and offline-first in pure Kotlin `StopDeduplicator`.
- **Trade-offs**: Offline suggestions are pre-validated immediately against Room caches and re-validated server-side upon queue flush; permanent server rejections cleanly prune stale local pending rows instead of infinite retry loops.

## 17. Complementary Bangla/English Voice Announcements & Offline Raw Fallback
- **Context**: Sleeping or distracted bus passengers benefit from spoken Bangla (`bn-BD`) distance and arrival announcements, yet OEM phones often ship without downloaded Bangla TTS voice data and alarms must still wake users when TTS fails or calls interrupt.
- **Choice**: Implemented `NumberToBanglaFormatter` and `VoiceAnnouncementScheduler` as pure Kotlin classes (persisting spoken threshold IDs per active destination in DataStore to survive process death), paired with `AlarmVoicePlayer` (`USAGE_ALARM` + `CONTENT_TYPE_SPEECH`, temporary loop ducking during playback). Synthesized `res/raw/voice_*.wav` placeholder clips are restricted to `BuildConfig.DEBUG` builds and disabled in `release` builds until studio recordings are added.
- **Trade-offs**: Spoken cues add ~2.5–3s of ducking on the primary siren rather than silencing it, preserving the primary alarm & vibration guarantee even in silent mode or missing-TTS environments. In release builds without downloaded TTS voice data, spoken cues skip silently while loud alarm sound + vibration still wake the user.

## 18. Optional Wear OS Companion (`:shared` Protocol + `:wear` App)
- **Context**: Wrist vibrations wake passengers faster in noisy Dhaka traffic without pulling a phone from a pocket, yet the phone alarm must never depend on Bluetooth or a paired watch.
- **Choice**: Added a pure Kotlin `:shared` protocol module (`WearContract` v1, `WearProtocolCodec`, `WearEventDeduplicator`) and a Wear OS Compose `:wear` module sharing `applicationId = "com.destinationalarm.app"`. Phone events mirror `TrackingForegroundService` / `AlarmPlaybackService` via `WearBridge` (`CapabilityClient` guard + `MessageClient` with 3-retry short backoff + throttled `DataClient` distance updates) without modifying `AlarmTriggerEngine`.
- **Trade-offs**: Fire-and-forget backoff prioritizes phone autonomy—if Bluetooth drops mid-trip, `PlayServicesWearBridge` gives up silently after ~2.8s while local alarms keep running cleanly, and the watch surfaces a clear disconnection indicator.

## 19. Quick-Access Surfaces & Android 12–15+ Background FGS Compliance
- **Context**: One-tap trip start/cancel from a Home-Screen Glance Widget, Quick Settings `TileService`, and Dynamic Launcher Shortcuts risks hitting Android 12+ (`API 31+`) `ForegroundServiceStartNotAllowedException` and Android 14+ (`API 34+`) `FOREGROUND_SERVICE_LOCATION` while-in-use restrictions when invoked from outside an active `Activity`.
- **Choice**: Consolidated `startTrip`, `cancelTrip`, and `getTripState` into pure Kotlin `TripControlUseCase` backed by `TripRuntimeGateway` and reconciled against live `TrackingForegroundService.isServiceRunning` so stale post-crash database rows never masquerade as active trips. Per-entry-point Android 12–15+ behavior and fallback routing:
  - **Home-Screen Widget (`NearByGlanceWidget`)**: Glance `ActionCallback` runs from a background `BroadcastReceiver` context. On Android 12–13, `startForegroundService(location)` from a widget receiver requires either a foreground `PendingIntent.getActivity` hop or `ACCESS_BACKGROUND_LOCATION`; on Android 14–15+, OEM background restrictions or missing background-location grant can still throw `ForegroundServiceStartNotAllowedException` / `SecurityException`. `StartFavoriteWidgetAction` attempts `TripControlUseCase.startTrip` and routes any `PermissionsMissing`, `GpsDisabled`, or `RequiresForegroundUiRoute` result directly into `MainActivity` (`FLAG_ACTIVITY_NEW_TASK`), which satisfies Android's visible-window exemption for FGS start. Active widget updates use zero wake locks and are throttled to `30 s` inside `TrackingForegroundService` (plus immediate transition refreshes and cold-start reconciliation in `DestinationAlarmApp`).
  - **Quick Settings Tile (`TripQuickSettingsTileService`)**: While unlocked, `TileService` has an active System UI panel window, yet `ACCESS_BACKGROUND_LOCATION` or API 34+ location FGS rules can still block direct background starts on some OEM builds. When locked (`isLocked`), cancellation requires `unlockAndRun` plus confirmation once unlocked; when inactive, starting runs through `TripControlUseCase` and falls back to `startActivityAndCollapse(PendingIntent)` into `MainActivity` (`API 34+` PendingIntent overload, legacy `Intent` overload `< API 34`) if permissions/GPS are missing or FGS start is denied. Settings exposes `StatusBarManager.requestAddTileService` (`API 33+`) with manual instructions for older Android versions.
  - **Dynamic Launcher Shortcuts (`LauncherShortcutManager`)**: Uses `ShortcutManagerCompat` for top 3 favorites targeting `MainActivity` (`ACTION_SHORTCUT_START_TRIP`), which inherently launches a foreground `Activity` window and therefore satisfies Android 12–15+ foreground service start exemptions across all API levels while delegating execution to the same `TripControlUseCase`.
- **Trade-offs**: Routing blocked widget/tile starts through `MainActivity` adds a brief screen transition when OS/OEM policy blocks headless FGS launch, guaranteeing the trip never fails silently while preserving one-tap startup whenever background-location + OEM exemptions permit.

## 20. Small-Radius Geofence Safety (`< 100 m`)
- **Context**: Play Services Geofencing documentation recommends at least `100–150 m` radius for reliable coarse monitoring, so firing the final alarm on coarse geofence entry for small user stops (`10 m – 99 m`) can wake riders significantly early while the live tracking service is still refining fixes.
- **Choice**: Introduced pure Kotlin `BackupGeofencePolicy` (`geofenceRadiusMeters = max(selected, 150 m)`):
  - For radii `>= 100 m`, geofence entry keeps the existing final-alarm backup behavior unchanged.
  - For radii `< 100 m`, geofence entry never fires the final alarm; instead `GeofenceBroadcastReceiver` fires the `Approaching` notification once and sends `ACTION_BOOST_HIGH_ACCURACY` / `EXTRA_FORCE_HIGH_ACCURACY` to `TrackingForegroundService` (with a `"Tap to resume"` prompt if background FGS start is blocked), leaving exact confirmation to the service's 2-fix GPS engine.
  - Added a non-blocking accuracy notice in `DestinationPickerScreen` whenever a user picks `< 100 m`, recommending `100 m`.
- **Trade-offs**: Preserves `>= 100 m` reliability verbatim while preventing early alarms on small urban pins when the bus brushes within 150 m of a 10 m–50 m stop.

## 21. Pass-Through Detection, Duplicate Fixes & Radius-Scaled Accuracy
- **Context**: Requiring two in-radius fixes misses stops the bus crosses between fixes (a 10 m radius at 50 km/h) or during a GPS outage. The fused provider also re-delivers its cached fix when the request changes, which counted as a "second" confirmation.
- **Choice**: `AlarmTriggerEngine` also fires when the straight line between the last two outside fixes crosses the radius at a plausible speed (`<= 162 km/h`). Fixes that are not newer than the previous one (monotonic clock) are ignored. The accuracy limit is `max(100 m, radius / 3)`, capped at `1 km`.
- **Trade-offs**: After a long outage the straight line is only an approximation of the route, so a detour can ring the alarm early. Waking early was preferred to sleeping past the stop.

## 22. Ring First, Record Later
- **Context**: Logging, widget, voice and watch updates ran before the alarm was started, so any slow or failing step could delay or lose it. Re-opening the trip screen restarted the trip and stopped a ringing alarm.
- **Choice**: `TrackingForegroundService` handles state on one thread, starts the alarm immediately after evaluation, and runs optional work separately with failures logged. Starting the already-active trip is a no-op, and recovery starts (`EXTRA_IS_RECOVERY`) never clear alerts. `AlarmLauncher` falls back from foreground start to plain start to an insistent alarm notification.
- **Trade-offs**: `AlarmPlaybackService` now stays in the foreground during a snooze, holding a wake lock for one minute, because Android 14+ denies exact alarms by default and may deliver the snooze late. `AlarmManager` remains the backup if the process is killed.

## 23. No Cloud Backup of Trips; Real Migrations From Schema v3
- **Context**: `allowBackup="true"` let Android copy saved stops to the user's Google account, contradicting the "stays on your device" promise. Any future schema bump would have silently erased favorites.
- **Choice**: `allowBackup="false"`, exported Room schemas (`app/schemas/`), and destructive fallback limited to pre-release versions 1 and 2.
- **Trade-offs**: Favorites no longer follow the user to a new phone through cloud backup. Every schema change from v3 needs a written migration.

## 24. Ringing Through "Total Silence"
- **Context**: Alarms already pass silent mode and normal Do Not Disturb. "Total silence" mutes the alarm stream and blocks alarm vibration, and Android 15+ gives apps no way to lift it.
- **Choice**: When the alarm stream is muted, `AlarmPlaybackService` plays the tone as `USAGE_VOICE_COMMUNICATION` on the built-in speaker and vibrates as `USAGE_COMMUNICATION_REQUEST`, which stay audible like calls. A health warning links to the Do Not Disturb settings.
- **Trade-offs**: This is not officially supported and may stop working on some phones or future versions, so the warning stays. Loudness follows the call volume, and Android 8 plays it through the quiet earpiece. Verified on one phone (vivo I2305, Android 16).
