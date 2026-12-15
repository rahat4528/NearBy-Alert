# Engineering Case Study: Designing a Detour-Proof, Offline Bus-Stop Alarm for Dhaka Commuters

## 1. Problem & Commuter Reality

Across Dhaka city buses and intercity coaches from Cumilla, Gazipur, or Sylhet, commuters face two daily obstacles that turn a missed stop into an expensive late-night detour:

1. **Verbal stop calls happen once—or never reach the back.** Amidst street noise, headphones, or sleep on 3-hour coach rides, passengers easily miss a conductor's single call.
2. **Routes detour constantly without warning.** Construction, VIP roadblocks, VIP escorts, and waterlogging routinely push buses onto parallel alleys and flyovers. An alarm tied to a predicted map polyline breaks the moment a bus leaves that road.

Existing stop alarms also tend to assume uninterrupted LTE connectivity, clean Pixel-like background execution, or cloud trip logging. **NearBy Alert** (`com.destinationalarm.app`) was designed around the opposite reality.

---

## 2. Users & Real-World Constraints

- **3-Tap Onboarding & Lock-Screen Wakefulness**: Boarding passengers need quick setup (`Set Destination` → pick stop/pin → confirm), night readability, and alerts that cut through **Silent / Do Not Disturb** (`AudioAttributes.USAGE_ALARM`, escalating vibration, and large lock-screen Stop/Snooze buttons).
- **Zero-Internet Tracking**: Rural highways drop mobile data and prepaid users turn data off. Once a destination is picked (from cache, 28 offline Dhaka presets in `DhakaOfflineHubs`, or tapping the map), GPS evaluation, speech fallback, and the lock-screen alarm must run with **0 network calls**.
- **Aggressive OEM Task Killers**: Devices common in Bangladesh—Xiaomi (MIUI/HyperOS), Oppo (ColorOS), Vivo (Funtouch OS), Realme, Samsung, and Infinix/Tecno (XOS)—routinely kill background processes when a screen stays locked in a pocket.
- **Zero-Cost Default Mapping & Strict Privacy**: Maps needed to run without Google billing by default (`OsmMapProvider`), while keeping live GPS history off the wire and complying with Google Play Background Location and battery-exemption rules.

---

## 3. Architecture & Key Engineering Trade-Offs

To test safety rules in milliseconds on the JVM instead of waiting on slow emulators, I organized `:app` into strict Clean Architecture layers (`domain/`, `data/`, `di/`, `service/`, `ui/`), ensuring **`domain/` imports zero Android framework classes**.

### Route-Independent Trigger & Safety-Bounded Duty Cycling
- **Haversine + Noise Immunity (`AlarmTriggerEngine`)**: Evaluates spherical distance regardless of heading or route detours, discards poor fixes (`accuracy <= 0` or `> 100 m`) without breaking streaks, requires **2 consecutive valid in-radius fixes** to defeat cell-tower jumps in dense areas like Motijheel or Old Dhaka, warns fast highway coaches early (`speed * 60 s > radius`), and locks `hasFiredFinalAlarm` once per trip.
- **Activity-Aware Battery Policy (`LocationPolicy`)**: Fixed `1.5 s` polling drains multi-hour rides, yet pausing GPS on `STILL` Activity Recognition events is dangerous in Dhaka traffic where gridlocked buses constantly report `STILL` before accelerating away. `LocationPolicy` therefore never turns GPS off on `STILL` (holding `10 s` at mid-range and relaxing to `45 s` only when `distance > 10 km` and `speed < 1.5 m/s`), uses 2-step asymmetric hysteresis to stop flapping, falls back cleanly if `ACTIVITY_RECOGNITION` is denied, and enforces a worst-case `100 km/h * 2` (`~55.56 m/s`) mathematical ceiling:
  `maxSafeIntervalMs = max(250, floor(((distance + radius) / 55.5556) * 1000))`

### Layered Background Reliability & Honest UI
Rather than trusting a single API, tracking pairs `TrackingForegroundService` (`START_STICKY`, `foregroundServiceType="location"`) with an independent Play Services **Geofence** backup, a 15-min WorkManager / 5-min AlarmManager **watchdog**, and boot restoration. Whenever Android 12+ background-launch restrictions prevent reviving the service automatically, the app posts `"Tap to resume your trip"` and displays a red `"TRACKING STOPPED"` banner on `HomeScreen` so users are never misled.

### Spoken Bangla (`bn-BD`) Cues & Optional Community Stops
To wake drowsy riders faster, `NumberToBanglaFormatter` converts distances into natural Bangla phrases (`৫০০ মিটার` → `"পাঁচশ মিটার"`, `১৫০০ মিটার` → `"দেড় কিলোমিটার"`), spoken via Android `TextToSpeech` in `AlarmVoicePlayer` (`USAGE_ALARM`) when `bn-BD` voice data is installed. Placeholder `voice_*.wav` clips are isolated to `app/src/debug/res/raw/` (`DebugVoiceFallbackPlayer`), while release builds bind `NoOpVoiceFallbackPlayer` with zero placeholder audio packaged ([docs/VOICE_ASSETS.md](VOICE_ASSETS.md)).

For informal Dhaka bus stops missing from global maps, an optional **Supabase (Postgres + PostGIS + `pg_trgm` + RLS + Anonymous Auth)** backend syncs incrementally into Room (`community_stops`, `pending_stop_actions`) via metered-aware `WorkManager`. Switching Community Stops **OFF** reduces network traffic to **0 bytes**.

---

## 4. Three Hardest Bugs Solved

### Bug 1: Coarse Tier Equality Skipping Policy Tightening
- **Symptom**: After upgrading from a 3-tier `AdaptiveLocationPolicy` to multi-factor `LocationPolicy`, `TrackingForegroundService` originally checked `currentTier == spec.tier && locationCallback != null` before re-registering Play Services updates. A bus accelerating inside the same conceptual tier—or entering a 60-second `STALE_RECOVERY` state—never received the tighter interval.
- **Fix**: Replaced enum gating with exact `(currentAppliedIntervalMs, currentAppliedUseHighAccuracy, locationCallback != null)` checks, added `ACTION_RE_EVALUATE_POLICY` wakeups whenever `ActivityTransitionReceiver` detects motion changes (`STILL -> IN_VEHICLE`), and scheduled periodic policy re-checks in the 20 s health loop.

### Bug 2: Temporary ID Collisions & Infinite Retries in Offline Stop Queues
- **Symptom**: Suggesting a stop offline assigns a temporary `local-<uuid>` ID. Confirming or syncing that stop later alongside server-assigned Postgres UUIDs risks orphaned queued votes and endless WorkManager retries on duplicate rejections (`DUPLICATE_STOP`).
- **Fix**: Built sequential `idRemap` resolution in `StopRepositoryImpl.flushPendingActionsInternal` backed by `communityStopDao.remapPendingStopId(oldId, serverId)` so downstream queued confirms/reports automatically target the real UUID, while classifying HTTP 4xx/duplicate errors in `OkHttpSupabaseStopService` to prune permanent rejections instead of looping.

### Bug 3: Audio Focus Contention Between Sirens, Missing Bangla TTS & Phone Calls
- **Symptom**: Full-volume alarm loops drown out spoken TTS guidance, budget phones offline often lack `bn-BD` voice packs (`LANG_MISSING_DATA`), and active phone calls triggering `AUDIOFOCUS_LOSS_TRANSIENT` can collide with ringing audio.
- **Fix**: `AlarmVoicePlayer` runs on `USAGE_ALARM + CONTENT_TYPE_SPEECH`, temporarily ducks `AlarmPlaybackService`'s siren loop (`0.25x`) guarded by an 8 s safety timeout, stops speech gracefully during transient call focus loss while attenuating the loop (`0.15x`) without stopping vibration or the lock-screen UI, and disables placeholder `res/raw` chimes in release builds so missing TTS skips cleanly without replacing the alarm.

---

## 5. Verification, Field Telemetry & Honest Status

- **Automated JVM & Lint Suite (`ktlintCheck`, `lintDebug`, `testDebugUnitTest`, `:shared:testDebugUnitTest`, `koverCoreLogicReport`, `assembleDebug`)**:
  - **81 unit tests passing** (`76` in `:app`, `5` in `:shared`; `0 skipped`, `0 failures`, `0 errors`), covering `AlarmTriggerEngine`, `BackupGeofencePolicy`, `1,500`-trial randomized property tests + CSV replay in `LocationPolicyTest` / `SimulatedPolicyCsvReplayTest`, `StopDeduplicatorTest`, `StopSyncPlannerTest`, `StopRepositoryOfflineFallbackTest`, `NumberToBanglaFormatterTest`, `VoiceAnnouncementSchedulerTest`, `TripControlUseCaseTest`, `GlanceWidgetStateMapperTest`, `WearBridgeTest`, and `WearProtocolCodecTest`.
  - **Kover Coverage (`:app`)**: Overall `20.6%` line (`1778/8638`), `18.8%` branch (`514/2727`); Core Logic packages (`domain/tracking`, `domain/util`, `domain/voice`, `domain/recorder`) `93.7%` line (`725/774`), `85.4%` branch (`276/323`) via `./gradlew koverCoreLogicReport`.
- **Debug Telemetry Isolation**: Built `src/debug` `RoomTripRecorder` + CSV/GPX exporter + Python charts (`tools/report.py`, `1/1` passing `test_report.py` unit test), cleanly excluded from `src/release` via `NoOpTripRecorder`.
- **Known Issues & Hardening Changes**:
  - *Small-radius geofence early fire (`150 m` OS floor)*: Resolved in `BackupGeofencePolicy` (`< 100 m` triggers `BOOST_TRACKING_AND_APPROACHING` instead of premature final alarm, plus picker advisory).
  - *Placeholder audio files & slow `15 s` alarm ramp*: Moved placeholder `voice_*.wav` clips exclusively to `app/src/debug/res/raw/` (`0` bundled in release) and capped optional gradual volume ramp at `5 s`.
- **Measured Hardware Results (`N = 0` runs provided yet)**:
  - Fixed (`1.5 s`) vs. adaptive battery drain (`%/hr`, `mAh`): **`[MEASURE ME]`** per [BATTERY_BENCHMARK.md](BATTERY_BENCHMARK.md).
  - Live Dhaka bus lead distance/time, outage gaps (`> 45 s`), and OEM kill-survival across Xiaomi/Oppo/Vivo/Realme/Samsung/Infinix: **`[MEASURE ME]`** per [FIELD_TEST_PROTOCOL.md](FIELD_TEST_PROTOCOL.md) and [TESTING_CHECKLIST.md](TESTING_CHECKLIST.md).
- **How to Verify Numbers**: Run `./gradlew ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverCoreLogicReport --no-daemon` for build/coverage figures, and run `python tools/report.py docs/field-tests/*.csv --out docs/field-tests` once exported CSVs are added to `docs/field-tests/`.

---

## 6. Lessons Learned & Next Steps

### Lessons
1. Keep safety invariants (`AlarmTriggerEngine`, `LocationPolicy`, `StopDeduplicator`, `NumberToBanglaFormatter`) in pure Kotlin so property tests validate edge cases long before field hardware runs.
2. Treat OEM background restrictions as explicit onboarding UX (**Keep It Working**) rather than hidden hacks.
3. Isolate optional cloud/voice enhancements behind fail-safes so network outages or missing TTS data never degrade core wake-up reliability.

### Next Steps
1. Record physical Dhaka city & highway bus rides using the debug Trip Recorder (`docs/FIELD_TEST_PROTOCOL.md`) and publish charts to `docs/field-tests/`.
2. Execute 3+3 fixed vs. adaptive `dumpsys batterystats` runs (`docs/BATTERY_BENCHMARK.md`) to populate `[MEASURE ME]` benchmarks.
3. Record native Bangla voice clips to enable offline pre-recorded fallback (`docs/VOICE_ASSETS.md`) and cut production Play release via [RELEASE_CHECKLIST.md](RELEASE_CHECKLIST.md).
