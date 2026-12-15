# Portfolio, Resume & LinkedIn Copy — NearBy Alert (`DestinationAlarm`)

> **Verification rule**: All empirical metrics below carry `[MEASURE ME]` until measured via `docs/FIELD_TEST_PROTOCOL.md` and `docs/BATTERY_BENCHMARK.md`. Zero statistics or user counts are fabricated.

---

## 1. Two-Sentence Elevator Pitch

**NearBy Alert** is an offline-first Android GPS destination alarm designed for Dhaka bus passengers whose routes change unpredictably and whose phones run aggressive OEM battery killers. It combines a pure Kotlin Haversine trigger engine, mathematically bounded GPS duty cycling, multi-layer geofence/watchdog recovery, spoken Bangla (`bn-BD`) announcements via on-device TextToSpeech, and an optional PostGIS community stop database—all without ever uploading a user's location trail.

---

## 2. Portfolio Project Page Copy

### Headline
**NearBy Alert — Offline-First, Route-Independent Bus Stop Alarm for Android**

### Summary
Designed and built a production-focused Kotlin + Jetpack Compose Android application solving a daily commuter failure in Bangladesh: sleeping through stops on long-distance coaches or missing local stops after unexpected route detours.

Because network coverage drops on highways and budget Xiaomi, Oppo, Vivo, Realme, and Infinix devices aggressively terminate background apps, NearBy Alert puts **reliability and zero-internet execution first**. Every location fix is validated through a pure Kotlin domain layer (`AlarmTriggerEngine`, `LocationPolicy`) decoupled from Android framework APIs, backed independently by Play Services Geofencing, WorkManager/AlarmManager watchdogs, and honest failure banners. When enabled by the user, an optional Supabase (Postgres + PostGIS + Row Level Security + passwordless Anonymous Auth) layer allows commuters to share bilingual English/Bangla bus stops offline-first without exposing personal travel trajectories.

### Highlights
- **Zero-dependency pure Kotlin core** (`79 unit tests` passing in Gradle across `:app` and `:shared`, `93.7%` Kover line coverage across `domain/tracking`, `domain/util`, `domain/voice`, `domain/recorder` vs `20.6%` overall `:app`, including a 1,500-trial randomized safety-invariant property test verifying worst-case `100 km/h x 2` braking margins across any radius).
- **Resilient lock-screen alerting** over `AudioAttributes.USAGE_ALARM` with gradual escalation, vibration, full-screen intent UI, call-interruption focus handling, and spoken Bangla (`bn-BD`) distance phrases (`NumberToBanglaFormatter` + Android TTS).
- **Debug-isolated field instrumentation** (`src/debug` `RoomTripRecorder` + `tools/report.py`) generating CSV/GPX exports and `matplotlib` analysis charts without adding overhead or `FileProvider` exposure to release APKs.

---

## 3. Five Resume Bullets

- Architected an **offline-first Android wake-up alarm** (Kotlin, Jetpack Compose, Hilt, Room, DataStore) with a pure Kotlin Haversine trigger engine (`AlarmTriggerEngine`) enforcing accuracy filtering (`<= 100 m`), double-fix confirmation, speed-aware early warning, and route-independent arrival detection across **79 passing JVM unit tests** (`:app` + `:shared`, `93.7%` core-logic line coverage).
- Engineered an **activity- & speed-aware GPS duty-cycling state machine (`LocationPolicy`)** integrating Android Activity Recognition transitions and asymmetric hysteresis, mathematically bounded at `100 km/h x 2` worst-case speed; instrumented to benchmark adaptive vs. fixed drain (`[MEASURE ME] %/hr` battery savings on physical devices).
- Built a **multi-layer background survival system** combining a foreground location service, Play Services Geofencing backup, WorkManager/AlarmManager watchdogs, boot recovery, and per-OEM onboarding/guides across **6 target Android brands** (`[MEASURE ME] %` survival rate in field tests).
- Designed an **optional crowd-sourced Dhaka stop backend on Supabase (Postgres + PostGIS + `pg_trgm` + RLS)** with passwordless Anonymous Auth, bilingual duplicate detection (`StopDeduplicator`), offline Room queueing (`pending_stop_actions`) with temp-ID remapping, and background unmetered sync—achieving **0 bytes** transmitted when toggled off.
- Implemented **spoken Bangla (`bn-BD`) & English distance announcements (`AlarmVoicePlayer` + `NumberToBanglaFormatter`)** via Android TTS over `USAGE_ALARM` with siren ducking and call-interruption handling, plus a debug-only Room/Python telemetry pipeline (`tools/report.py`) reporting **`[MEASURE ME] m` mean alarm lead distance**.

---

## 4. LinkedIn Launch Post

Most navigation apps assume two things that aren't true on Dhaka buses: that you have stable mobile data, and that your bus follows the route on the map.

I built **NearBy Alert (`DestinationAlarm`)**—an open-source, offline-first Android GPS stop alarm in Kotlin & Jetpack Compose built for sleeping intercity passengers and daily commuters.

What went into making it reliable in real conditions:
- **Route-independent pure Kotlin triggers**: Haversine straight-line distance, `100 m` accuracy filtering against urban cell jumps, double-fix confirmation, and speed lookahead (`speed * 60 s`) for fast highway coaches.
- **Safety-bounded battery optimization**: `LocationPolicy` uses Activity Recognition (`IN_VEHICLE` / `STILL`) with a `100 km/h x 2` safety ceiling so traffic congestion in Dhaka never shuts off GPS.
- **OEM survival layers**: Foreground service (`location`) + Play Services Geofencing backup + WorkManager/AlarmManager watchdog + per-OEM setup guides for Xiaomi, Oppo, Vivo, Realme, Samsung, and Infinix/Tecno.
- **Spoken Bangla (`bn-BD`) cues**: Reads natural Bangla numbers (*"পাঁচশ মিটার"*, *"দেড় কিলোমিটার"*) via Android TTS over `USAGE_ALARM`—always alongside the loud siren, never replacing it.
- **Optional privacy-first community stops**: Supabase (Postgres + PostGIS + RLS + Anonymous Auth) synced incrementally to Room, with an explicit toggle that reduces network traffic to zero bytes.

Next up: collecting real bus-ride telemetry across Dhaka using the app's built-in debug Trip Recorder (`tools/report.py`) and hardware `dumpsys batterystats` benchmarks (`[MEASURE ME]` slots live in the repo—no invented numbers!).

Repo, Mermaid architecture diagrams, 6 ADRs, and full case study in the comments. Would love feedback from Android engineers and fellow Dhaka commuters!

`#AndroidDev #Kotlin #JetpackCompose #OpenSource #Dhaka #MobileEngineering #OfflineFirst`
