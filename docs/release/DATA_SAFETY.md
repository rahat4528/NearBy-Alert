# Google Play Console Data Safety Form Answers

Every answer below matches the actual implementation in `app/` and `supabase/`. Complete **Monitor and improve → App content → Data safety** cleanly by choosing the table corresponding to your release build configuration (`SUPABASE_URL` omitted vs. configured). `[VERIFY IN CONSOLE]` for Play Console UI step wording.

---

## Mode A: Offline-Only Release (`SUPABASE_URL` blank — No Community Backend Connected)

Use this configuration when shipping the pure on-device version with `SUPABASE_URL=` blank in `local.properties` / CI secrets (no `TripRecorder`, since release builds swap in `NoOpTripRecorder`):

| Console Prompt | Answer | Code Justification |
| :--- | :--- | :--- |
| Does your app collect or share any of the required user data types? | **No** | Zero backend configured; `OkHttpSupabaseStopService.isConfigured()` returns `false`, making 0 Supabase requests even though `communityStopsEnabled` defaults `true`. OSM tiles (`tile.openstreetmap.org`), typed search queries, and user-tapped pin coordinates (`nominatim.openstreetmap.org` reverse lookup + device `Geocoder`, cached 30 days) carry zero user identifiers (`[VERIFY IN CONSOLE]` whether Play requires disclosure for map tile/search requests — generally exempted as ephemeral non-linked requests when user-initiated, confirm in Console). |
| Is all user data collected encrypted in transit? | **N/A** | No developer backend receives user data. |
| Do you provide a way to request data deletion? | **N/A** | Destinations, favorites, and settings live only in local Room / DataStore. |
| Analytics / Crashlytics / Advertising SDKs | **None** | `app/build.gradle.kts` includes zero ad, attribution, or crash-reporting SDKs. |

---

## Mode B: Community Bus Stops Enabled (`SUPABASE_URL` & `SUPABASE_ANON_KEY` Configured)

Use this configuration when deploying with the Supabase + PostGIS backend (`supabase/`):

### High-Level Questions
1. **Does your app collect or share any of the required user data types?** → **Yes** *(optional user-contributed bus-stop data + anonymous auth token; GPS tracking history is NEVER collected)*.
2. **Is all of the user data collected by your app encrypted in transit?** → **Yes** (`https://<project>.supabase.co` TLS).
3. **Which of the following methods of account creation does your app support?** → **Other / Anonymous Authentication only** (`[VERIFY IN CONSOLE]` — no email, phone, password, OAuth, or username; uninstalling clears the anonymous session).
4. **Do you provide a way for users to request that their data is deleted?** → **Yes / Explained in Privacy Policy** *(plus in-app **Settings → Show Community Bus Stops = OFF** stops all network requests immediately; `[VERIFY IN CONSOLE]` whether Play requires an external web form URL since no PII accounts exist)*.

### Data Types Collected (Strictly Limited Scope)

| Data Type | Collected? | Shared (Third Parties)? | Optional / Required? | Purposes | Repo Verification |
| :--- | :---: | :---: | :--- | :--- | :--- |
| **Precise / Approximate Location** | **Collected ONLY if Community Stops used** *(Pinned stop coordinates submitted OR coarse ~6 km bbox query seeded from map/device region during sync)* — Live trip GPS tracks are **NEVER** sent! | Shared publicly on community map **only** for the bus stop coordinates a rider voluntarily submits via *Suggest this stop* | **Optional** (user can disable **Show Community Bus Stops** in Settings) | **App functionality** (shared stop map lookup & spam moderation) | `OkHttpSupabaseStopService.fetchStopsInBbox`, `submitStop`; `TrackingForegroundService` makes 0 network uploads |
| **App Activity → Other user-generated content** (`name_en`, `name_bn`, votes, reports) | **Yes** (only when user submits, confirms, or reports a stop) | Approved stop names & confirmation counts are visible to other community users | **Optional** | **App functionality, Fraud prevention & compliance** (rate limits + moderation) | `StopRepositoryImpl.suggestStop`, `confirmStop`, `reportStop` |
| **User IDs** (Random Anonymous Supabase UUID) | **Yes** (ephemeral random UUID when Community Stops auth signs in) | **No** (not publicly exposed in `stops_in_bbox` RPC) | **Optional** | **App functionality, Fraud/abuse prevention** (1 vote/report per user + hourly rate limit via RLS) | `SupabaseAuthManager` (`POST /auth/v1/signup` `{}`) |
| **Name, Email, Phone, Contacts, Crash Logs, Device IDs, Ad IDs** | **No** | **No** | N/A | N/A | Zero PII fields in `AppDatabase`, `SettingsDataStore`, or `supabase/` tables |

> **Important Note on Debug Trip Recorder**: `RoomTripRecorder`, `DebugTripDatabase`, and `TripLogScreen` exist strictly inside `app/src/debug/`. Release AABs/APKs bind `NoOpTripRecorder`, so zero trip logs are recorded in production releases.
