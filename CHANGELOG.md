# Changelog

All notable changes to **NearBy Alert (DestinationAlarm)** will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]
### Fixed
- The arrival alarm now sounds and vibrates when Do Not Disturb mutes alarms ("Total silence"), and the trip screen warns about it.
- The alarm tone reaches normal volume in 5 seconds instead of 15.
- Alarm no longer misses stops the bus crosses between two GPS fixes or during a GPS outage.
- A cached GPS fix delivered twice no longer counts as arrival confirmation.
- Re-opening the active trip no longer silences a ringing or snoozed alarm.
- The alarm starts before logging, widget, voice and watch updates, so none of them can delay or block it.
- Snooze is timed inside the running service instead of depending on exact-alarm permission.
- A synthesized tone plays when the phone's alarm sound is missing or set to "None".
- The alarm notification no longer uses `setSilent`, which stops it from popping up on screen.
- Pressing Stop while the alarm is still starting no longer lets it ring afterwards.
- Cancelling a trip just as its alarm starts, or re-arming right after cancelling, no longer crashes the app.
- Stopping a trip while it is still starting no longer leaves it running, and the watchdog cannot revive a cancelled trip.
- "Stop Tracking" in the notification now ends the trip, instead of leaving it to restart after a reboot.
- The watchdog now restarts a tracking service that was destroyed without the app process dying.
- Starting a saved stop with GPS off or permissions missing now explains the problem instead of doing nothing.
- Deleting the armed stop cancels its trip.
- Service notifications and health warnings follow the in-app language (English / বাংলা).

### Changed
- Saved stops are excluded from Android cloud backup.
- Room schemas are exported, and upgrades from schema v3 can no longer erase favorites silently.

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
