# Technical Interview Preparation — NearBy Alert

Grounded strictly in the actual codebase (`app/`, `supabase/`, `docs/`, and `tools/`).

---

## Part 1: 12 Likely Technical Questions & Repository-Grounded Answers

### 1. Why did you implement your own `TrackingForegroundService` polling + `AlarmTriggerEngine` instead of just registering a Play Services Geofence?
Geofences alone are coalesced and batched by Android under Doze mode—delayed `GEOFENCE_TRANSITION_ENTER` callbacks by even 60–120 seconds will cause a passenger on a highway bus (or targeting a `100 m–300 m` urban stop) to overshoot completely. Conversely, a foreground service (`foregroundServiceType="location"`) maintains continuous callback cadence while locked, while `GeofenceManager` remains registered as an **independent second layer** if OEM task killers still interfere.

### 2. Why did you build a swappable `MapProvider` and default to OpenStreetMap instead of Google Maps?
Two reasons: (1) zero API keys or Cloud billing are required for anyone cloning the repo or using the free app in Bangladesh, and (2) isolating `OsmMapProvider` behind a Compose `MapProvider` interface (`MapViewportState`) lets a production deployment turn on `GoogleMapProvider` + Places API purely via `ENABLE_GOOGLE_MAPS` + `MAPS_API_KEY` without changing picker or tracking ViewModels.

### 3. How does `AlarmTriggerEngine` prevent false alarms caused by noisy urban GPS / cell-tower jumps?
First, `evaluate()` drops any fix with non-finite/out-of-range coordinates or `accuracyMeters <= 0f || accuracyMeters > 100f` (`FixIgnoredReason.POOR_ACCURACY`), leaving the consecutive-fix counter intact instead of clearing progress on a brief tunnel dip. Second, it requires `requiredConsecutiveFixes = 2` consecutive valid in-radius fixes before emitting `TriggerEvent.FinalAlarm`. Third, `TriggerState.hasFiredFinalAlarm` guarantees the final alarm fires at most once per trip.

### 4. If Activity Recognition says `STILL` in a Dhaka traffic jam, won't `LocationPolicy` fall asleep and miss the stop when traffic clears?
No—by design, `STILL` **never** stops tracking. In `LocationPolicy.kt`, `STILL` still polls at `1,500 ms` inside `<= 2 km` (or `2 * radius`), holds `10,000 ms` balanced polling between `2 km–10 km`, and only relaxes to `45,000 ms` (`RELAXED_FAR_STILL`) when **both** `distance > 10,000 m` and `speed < 1.5 m/s`. Even then, `computeMaxSafeIntervalMs` clamps the interval assuming `100 km/h * 2 = ~55.56 m/s` worst-case velocity, and `ActivityTransitionReceiver` sends `ACTION_RE_EVALUATE_POLICY` immediately if motion resumes (`IN_VEHICLE`).

### 5. What if a user denies `ACTIVITY_RECOGNITION` permission on Android 10+?
`ActivityRecognitionManager.hasActivityPermission()` returns `false`, `TrackingSessionManager.detectedActivity` remains `DetectedActivityType.UNKNOWN`, and `LocationPolicy` executes using distance, radius, speed, accuracy, and fix staleness alone—the safety invariant and all alarm functionality still work identically.

### 6. Why did you build a pure Kotlin `NumberToBanglaFormatter` instead of delegating everything to `TextToSpeech`?
Android TTS engines handle raw ASCII/Unicode digits inconsistently across Bangla (`bn-BD`) voices and miss colloquial distance expressions like **`দেড় কিলোমিটার`** (`1.5 km`) or **`আড়াই কিলোমিটার`** (`2.5 km`). Converting integers through an explicit `0..99` cardinal table (`BANGLA_0_TO_99`) and unit rules makes spoken output natural, unambiguous, and unit-tested (`NumberToBanglaFormatterTest`) independent of the TTS binary.

### 7. What happens if `TextToSpeech` fails, has no `bn-BD` voice pack offline, or gets interrupted by a phone call?
- Missing `bn-BD` voice data is detected in `AlarmVoicePlayer` (`TextToSpeech.LANG_MISSING_DATA`), surfaces an `ACTION_INSTALL_TTS_DATA` prompt in Settings, and skips spoken playback cleanly in release builds (`NoOpVoiceFallbackPlayer` with zero placeholder audio clips packaged in release; `DebugVoiceFallbackPlayer` uses `src/debug/res/raw/` in debug).
- Because `AlarmPlaybackService` starts its siren and `VibrationEffect` unconditionally, voice failure can never prevent wake-up.
- On incoming/active phone calls (`AUDIOFOCUS_LOSS_TRANSIENT`), `AlarmVoicePlayer.stopSpeaking()` cancels voice playback and `AlarmPlaybackService` gently attenuates loop siren volume (`0.15x`) without crashing, keeping vibration and the lock-screen UI running.

### 8. How do you survive Android 12+ background-launch restrictions and OEM task killers (Xiaomi, Oppo, Vivo, Infinix)?
Through defense-in-depth plus honesty: (1) `TrackingForegroundService` starts with `START_STICKY` and `FOREGROUND_SERVICE_LOCATION`; (2) `TrackingWatchdogWorker` (15-min WorkManager + 5-min AlarmManager ping) and `BootCompletedReceiver` watch for dead services when an active `Destination` remains in Room; (3) Onboarding explains permissions and routes users to system battery settings + a 6-brand **Keep It Working** guide; (4) if Android blocks restarting the foreground service after reboot, the app posts `"Tap to resume your trip"` and displays a red `"TRACKING STOPPED"` banner on `HomeScreen` so the passenger is never falsely reassured.

### 9. Why did you choose Supabase (Postgres + PostGIS) for the optional community database, and how do you enforce privacy?
PostGIS provides native meter-accurate `ST_DWithin` spatial queries and geometry GIST bounding-box indexes (`stops_in_bbox`), while `pg_trgm` lets SQL `BEFORE INSERT` triggers block duplicate stop names within `150 m` right at the DB boundary. Privacy is enforced by: (a) **Anonymous Auth only** (no emails/phones), (b) Row Level Security limiting edits/votes/reports to `auth.uid()`, (c) transmitting only coarse bounding boxes and explicit stop submissions (never GPS tracks or active destinations), and (d) an explicit Settings toggle that stops WorkManager sync and reduces remote traffic to zero bytes.

### 10. Explain how you handle offline mutations and ID conflicts in `StopRepositoryImpl`.
Offline stop suggestions create an optimistic local stop (`id = "local-<uuid>"`) and insert a `PendingStopActionEntity` row in Room with exponential backoff (`StopSyncPlanner.computeRetryBackoffMs`). When online flush (`flushPendingActionsInternal`) uploads `SUGGEST` via `submit_community_stop`, Postgres returns a canonical UUID; the repository deletes the temp stop, stores the server row, and remaps any queued `CONFIRM`/`REPORT` rows targeting that temp ID via `remapPendingStopId`. Permanent `DUPLICATE_STOP` rejections prune stale queued rows rather than retrying endlessly.

### 11. How do you prevent debug field-test logging from leaking into Play Store production builds?
The entire recording subsystem (`RoomTripRecorder`, `DebugTripDatabase`, `TripLogScreen`, CSV/GPX `FileProvider`) lives inside the `app/src/debug/` source set, while `app/src/release/` binds a lightweight `NoOpTripRecorder` and null `TripLogScreenProvider`. Release APKs/AABs compiled with `isMinifyEnabled = true` and `isShrinkResources = true` contain zero trip-logging tables or export authorities.

### 12. What is your testing strategy for an app whose real behavior depends on movement, Doze, and GPS noise?
Three layers: (1) **Fast deterministic JVM tests (`81` passing tests across `:app` (`76`) and `:shared` (`5`), `93.7%` Kover core-logic line coverage)** covering pure Kotlin math (`AlarmTriggerEngine`, `BackupGeofencePolicy`, `LocationPolicy` 1,500-trial property tests + CSV replay, `StopDeduplicator`, `StopSyncPlanner`, `StopRepositoryOfflineFallbackTest`, `NumberToBanglaFormatter`, `VoiceAnnouncementScheduler`, `TripControlUseCase`, `GlanceWidgetStateMapper`, `WearBridge`/`WearProtocolCodec`); (2) **Build/lint CI gates** (`ktlintCheck`, `lintDebug`, `koverXmlReport`, `koverCoreLogicReport`, `assembleDebug`, and Python `tools/test_report.py`); and (3) **End-to-end mock-location service tests (`MockLocationTripTest`) & structured hardware verification protocols** (`docs/TESTING_CHECKLIST.md`, `docs/FIELD_TEST_PROTOCOL.md`, `docs/BATTERY_BENCHMARK.md`, `docs/VOICE_ASSETS.md`, `docs/WEAR_TESTING.md`, `docs/QUICK_ACCESS_TESTING.md`) for physical OEM phones (currently awaiting physical ride measurements tagged `[MEASURE ME]`, `N = 0` trips yet).

---

## Part 2: Three STAR Engineering Stories

### Story 1: Proving No Missed Stops Under Adaptive Battery Saving (`LocationPolicy`)
- **Situation**: Early tracking used fixed 3-tier distance polling (`30 s / 10 s / 1.5 s`), which couldn't safely pause or slow down further when passengers were stuck in gridlock or stationary at highway rest stops 30 km out—yet blindly slowing polling on `STILL` Activity Recognition events risked missing stops if traffic suddenly cleared.
- **Task**: Cut idle/far GPS polling overhead via Activity Recognition without introducing any possibility of missing a stop radius (even at `100 km/h` and small `10 m` radii), while cleanly handling users who deny the physical activity permission.
- **Action**: Designed a pure Kotlin state machine (`LocationPolicy`) computing a hard ceiling `maxSafeIntervalMs` from `(distance + radius) / (100 km/h * 2)`, allowing `45 s` polling only when both far (`> 10 km`) and stationary, adding 2-step asymmetric hysteresis to stop boundary flapping, and proving the invariant across **1,500 randomized trials** plus a Dhaka Uttara→Farmgate CSV replay before wiring `TrackingForegroundService`.
- **Result**: Verified mathematically across every tested input combination (`LocationPolicyTest`) with `ACTION_RE_EVALUATE_POLICY` wakeups on activity transitions and clean GPS-only fallback when permission is denied; physical phone drain savings ready to benchmark via `docs/BATTERY_BENCHMARK.md` (`[MEASURE ME]`).

### Story 2: Recovering from Temporary ID Conflicts in an Offline-First Sync Queue
- **Situation**: Commuters riding out of cellular coverage often want to tag a missing stop or confirm an unverified stop immediately, then let the phone sync once back on Wi-Fi—without blocking or crashing background GPS alarm tracking.
- **Task**: Architect an offline queue that handles bilingual duplicate detection before upload, survives app kills, reconciles client-side temp IDs with Postgres-generated UUIDs, and backs off cleanly on transient outages.
- **Action**: Built Room persistence (`community_stops`, `pending_stop_actions`, `sync_regions`), a pure Kotlin Levenshtein/Jaccard bilingual detector (`StopDeduplicator`), `StopSyncPlanner` reconciliation + exponential backoff (`30 s` to `1 hr`), and an unmetered/battery-not-low `CommunityStopSyncWorker` that remaps `local-*` IDs to server UUIDs during sequential queue flush while dropping permanent duplicate errors.
- **Result**: All offline fallback, queue remapping, disabled-toggle zero-network guarantees, and conflict resolution paths are verified in `StopRepositoryOfflineFallbackTest` and `StopSyncPlannerTest`, completely decoupled from alarm delivery.

### Story 3: Designing Voice Alerts Without Compromising the Core Wake-Up Alarm
- **Situation**: TextToSpeech in Bangla (`bn-BD`) dramatically improves usability for sleepy passengers on noisy buses, but budget devices frequently lack offline Bangla TTS packs and incoming WhatsApp/GSM calls contend for Android audio focus.
- **Task**: Add configurable Bangla & English spoken threshold and arrival announcements that feel natural in Bangla numerals/words (`৫০০ মিটার`, `দেড় কিলোমিটার`) and remain failsafe if TTS crashes, lacks voice data, or loses audio focus.
- **Action**: Wrote `NumberToBanglaFormatter` + `VoiceAnnouncementScheduler` (persisting spoken thresholds per destination in DataStore against process death), built `AlarmVoicePlayer` on `USAGE_ALARM + CONTENT_TYPE_SPEECH` with `0.25x` loop-siren ducking backed by an 8-second recovery timeout, handled `AUDIOFOCUS_LOSS_TRANSIENT` for calls, and gated placeholder `res/raw` tones to debug builds while documenting studio voice requirements in `docs/VOICE_ASSETS.md`.
- **Result**: Verified all formatting edge cases (`10`, `100`, `999`, `1000`, `1500`, `2500`) and threshold scheduling in unit tests; documented studio voice replacements and 5 manual hardware tests in `docs/VOICE_ASSETS.md`.
