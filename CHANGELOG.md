# Changelog

All notable changes to **NearBy Alert (`DestinationAlarm`)** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
### Changed
- Updated `README.md` with explicit multi-module architecture (`:app`, `:shared`, `:wear`), optional feature isolation, code-accurate privacy/network disclosures, CI badge, and latest Kover & unit test counts.
- Replaced all unmeasured battery drain estimates in `README.md` and `TESTING.md` with **Not yet measured** and step-by-step `adb shell dumpsys batterystats` measurement instructions, removing `< 5% / hour` claims from headings.
- Updated `TESTING.md` to accurately document the real `MockLocationTripTest` end-to-end instrumentation scenarios (`TrackingForegroundService` arrival trigger + `WatchdogRecoveryHelper` mid-trip restart) and current unit test suites.

### Added
- `images/` folder containing clearly marked screenshot placeholders (`screenshot_home.png`, `screenshot_picker.png`, `screenshot_tracking.png`, `screenshot_alarm.png`, `screenshot_settings.png`), demo animation placeholder (`demo.gif`), and [images/README.md](images/README.md).

## [1.0.0] - 2026-12-15
### Added
- **Core Route-Independent Bus Stop Alarm**: Swappable `MapProvider` (OpenStreetMap default, build-flagged Google Maps), cached rate-limited `GeocodingProvider` + offline Dhaka bus hubs, preset (`1 km`, `500 m`, `300 m`, `100 m`, `10 m`) and custom (`10 m–20 km`) radius picker with `< 100 m` accuracy advisory.
- **Background Reliability & Trigger Engine**: `TrackingForegroundService` (`foregroundServiceType="location"`), pure Kotlin `AlarmTriggerEngine` (Haversine distance, `100 m` accuracy filter, 2-fix confirmation, speed-aware early warning, single-fire guarantee), `BackupGeofencePolicy` (`max(radius, 150 m)` boost on `< 100 m`), WorkManager/AlarmManager watchdog, boot recovery notification, and health warnings.
- **Lock-Screen Wake-Up Alarm**: Full-screen `AlarmActivity` + `AlarmPlaybackService` (`USAGE_ALARM` audio stream, 15 s gradual ramp, 60 s escalation, 1-min snooze) + optional Bangla (`bn-BD`) / English `TextToSpeech` spoken distance cues (`NumberToBanglaFormatter`, `VoiceAnnouncementScheduler`, debug-only raw fallback).
- **Activity-Aware GPS Duty Cycling (`LocationPolicy`)**: Speed/distance/activity transition policy with `100 km/h` `2x`-margin safety ceiling, traffic `STILL` protection, asymmetric hysteresis, and optional `ACTIVITY_RECOGNITION` permission rationale.
- **Optional Crowd-Sourced Dhaka Bus Stops**: Opt-in Supabase + PostGIS backend (`OkHttpSupabaseStopService`, anonymous auth, RLS, `StopDeduplicator`, `CommunityStopSyncWorker` offline Room queue) that runs 100% offline with zero data sent when disabled.
- **Optional Wear OS Companion & Quick-Access Surfaces**: `:shared` Wear Data Layer protocol + `:wear` wrist haptics app, Jetpack Glance `NearByGlanceWidget`, `TripQuickSettingsTileService` (`unlockAndRun`), and top-3 launcher shortcuts sharing `TripControlUseCase`.
- **Non-Technical UX, Bilingual Guide & Release Hosting**: Plain-language English + বাংলা UI copy, built-in `UserGuideScreen`, 6-brand **Keep It Working** OEM reliability guide, bilingual GitHub Pages website (`gh-pages`), signed release APK (`v1.0.0`), debug-only `TripRecorder` + `tools/report.py`, and dual Kover coverage reporting (`koverCoreLogicReport`).
