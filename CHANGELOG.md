# Changelog

All notable changes to **NearBy Alert (DestinationAlarm)** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
### Added
- Debug-only **Trip Recorder** (`RoomTripRecorder`, separate `DebugTripDatabase`, off by default) logging GPS fixes, battery %, trigger/service state, and key lifecycle events (`ALARM_FIRED`, `EARLY_WARNING_FIRED`, `GEOFENCE_FIRED`, `SERVICE_RESTARTED_BY_WATCHDOG`, `GPS_LOST`, `GPS_RECOVERED`).
- Debug **Trip Log** screen with local CSV and GPX 1.1 export via `FileProvider` share sheet.
- Python field-test analysis script (`tools/report.py`) generating Markdown summary tables and PNG charts into `docs/field-tests/`.
- Field-test ride protocol (`docs/FIELD_TEST_PROTOCOL.md`).
- GitHub Actions CI (`ci.yml` with `ktlintCheck`, `lintDebug`, `testDebugUnitTest`, `koverXmlReport`, `assembleDebug`, and Python report tests) and tag-triggered release publishing (`release.yml`).
- Dependabot configuration, PR template, issue templates, and README badges.

## [1.0.0] - 2026-12-11
### Added
- Map destination picker with swappable `MapProvider` (OpenStreetMap default, build-flagged Google Maps) and cached rate-limited `GeocodingProvider` + offline Dhaka bus hubs.
- Preset (`1 km`, `500 m`, `300 m`, `100 m`, `10 m`) and custom (`10 m–20 km`) radius selector with map circle overlay.
- `TrackingForegroundService` with adaptive GPS intervals (`30 s` / `10 s` / `1.5 s`) and pure Kotlin `AlarmTriggerEngine` (Haversine distance, `100 m` accuracy filter, 2-fix confirmation, speed-aware early warning, single-fire guarantee).
- Full-screen lock-screen `AlarmActivity` + `AlarmPlaybackService` (`USAGE_ALARM` audio, 15 s gradual ramp, 60 s escalation, 1-min snooze).
- Backup Play Services Geofencing, WorkManager/AlarmManager watchdog, boot recovery, and live health warnings.
- Guided 6-step onboarding with prominent background-location disclosure, 6-OEM reliability guide, Settings, and English + বাংলা (Bangla) localization.
