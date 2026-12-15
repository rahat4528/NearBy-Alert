# Changelog

All notable changes to **NearBy Alert** (`com.destinationalarm.app`) will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
- Pending physical device captures (`docs/images/*`), field rides, Play Console declarations review, and GitHub Actions workflow push (`workflow` OAuth scope).
- Added repeatable real-device media capture kit (`docs/CAPTURE_GUIDE.md`, `docs/DEMO_SHOTLIST.md`, `scripts/adb-demo-mode.*`, `scripts/capture-screenshots.*`, `scripts/record-screen.*`, `scripts/convert-media.*`, `scripts/stage-demo-route.*`) and editable Play Store SVG templates under `docs/play-assets/`, removing synthetic placeholder PNGs/GIFs.
- Prepared public GitHub Release & Play Store submission pack: updated `.github/workflows/release.yml` to output signed `NearBy-Alert-<tag>.apk/.aab` + Wear APK/AAB + `mapping.txt` + `SHA256SUMS.txt` and generate release notes from `CHANGELOG.md` with sideload instructions, supported Android versions, known limitations, and `#keep-it-working` link; added `scripts/pre-release-gate.{sh,ps1}` (refuses tagging on failed lint/tests/signed build/signature/`versionCode`/`versionName`); added `docs/release/PLAY_SUBMISSION.md`; aligned `OnboardingScreen.kt`, `website/privacy.html`, `docs/release/privacy-policy.html`, `PRIVACY_POLICY.md`, `DATA_SAFETY.md`, `PRIVACY.md`, `LISTING_EN.md`, `LISTING_BN.md`, and `README.md` with actual code & Play char limits.

## [1.0.0-rc1] - 2026-12-15
### Changed
- Standardized fallback project naming across Gradle (`settings.gradle.kts` `NearByAlert`, `app/build.gradle.kts` `"NearBy Alert"`, `wear` `"NearBy Alert Watch"`) while keeping permanent `applicationId = "com.destinationalarm.app"`.
- Tightened optional gradual alarm volume ramp in `AlarmEscalationPolicy` from `15 s` to at most **`5 s`** (`RAMP_DURATION_SECONDS = 5L`, optional via Settings toggle; starts immediately at target volume when off).
- Physically removed synthesized placeholder `.wav` clips from `src/main/res/raw/` into `app/src/debug/res/raw/` behind a `VoiceFallbackPlayer` interface (`DebugVoiceFallbackPlayer` in debug, `NoOpVoiceFallbackPlayer` in release builds), verified `0` `.wav` files bundled inside `app-release.apk`.
- Updated `README.md`, `TESTING.md`, `DECISIONS.md`, and Play compliance docs to replace every battery drain estimate with **Not yet measured** + measurement procedure, update `MockLocationTripTest` docs, add `images/` placeholders, and update latest unit test (`81`) & Kover (`20.6%` overall / `93.7%` core logic) metrics.
- Bumped `:app` and `:wear` versions to `versionCode = 2`, `versionName = "1.0.0-rc1"`.

## [1.0.0] - 2026-12-15
### Added
- **Core Route-Independent Bus Stop Alarm**: Swappable `MapProvider` (OpenStreetMap default, build-flagged Google Maps), cached rate-limited `GeocodingProvider` + offline Dhaka bus hubs, preset (`1 km`, `500 m`, `300 m`, `100 m`, `10 m`) and custom (`10 m–20 km`) radius picker with `< 100 m` accuracy advisory.
- **Background Reliability & Trigger Engine**: `TrackingForegroundService` (`foregroundServiceType="location"`), pure Kotlin `AlarmTriggerEngine` (Haversine distance, `100 m` accuracy filter, 2-fix confirmation, speed-aware early warning, single-fire guarantee), `BackupGeofencePolicy` (`max(radius, 150 m)` boost on `< 100 m`), WorkManager/AlarmManager watchdog, boot recovery notification, and health warnings.
- **Lock-Screen Wake-Up Alarm**: Full-screen `AlarmActivity` + `AlarmPlaybackService` (`USAGE_ALARM` audio stream, 60 s full escalation, 1-min snooze) + optional Bangla (`bn-BD`) / English `TextToSpeech` spoken distance cues (`NumberToBanglaFormatter`, `VoiceAnnouncementScheduler`).
- **Activity-Aware GPS Duty Cycling (`LocationPolicy`)**: Speed/distance/activity transition policy with `100 km/h` `2x`-margin safety ceiling, traffic `STILL` protection, asymmetric hysteresis, and optional `ACTIVITY_RECOGNITION` permission rationale.
- **Optional Crowd-Sourced Dhaka Bus Stops**: Opt-in Supabase + PostGIS backend (`OkHttpSupabaseStopService`, anonymous auth, RLS, `StopDeduplicator`, `CommunityStopSyncWorker` offline Room queue) that runs 100% offline with zero data sent when disabled.
- **Optional Wear OS Companion & Quick-Access Surfaces**: `:shared` Wear Data Layer protocol + `:wear` wrist haptics app, Jetpack Glance `NearByGlanceWidget`, `TripQuickSettingsTileService` (`unlockAndRun`), and top-3 launcher shortcuts sharing `TripControlUseCase`.
- **Non-Technical UX, Bilingual Guide & Release Hosting**: Plain-language English + বাংলা UI copy, built-in `UserGuideScreen`, 6-brand **Keep It Working** OEM reliability guide, bilingual GitHub Pages website (`gh-pages`), debug-only `TripRecorder` + `tools/report.py`, and dual Kover coverage reporting (`koverCoreLogicReport`).
