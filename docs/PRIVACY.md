# Privacy, Data Model & Threat Model — NearBy Alert

NearBy Alert (`com.destinationalarm.app`) is **privacy-first and offline-first**: its core wake-up alarm works without internet access, without user accounts, and without ever transmitting your travel history. Enabling the **Community Dhaka Bus Stops** feature is **strictly optional** and can be turned completely off at any time in **Settings** (when Supabase keys are omitted at build time, community sync is completely inert).

---

## 1. Exact Data Inventory: What Stays Local vs. What Leaves the Device

### Always Strictly On-Device (NEVER Uploaded or Shared)
- **Live GPS fix stream & movement trajectory** (`FusedLocationProviderClient` updates)
- **Active destination / chosen bus stop alarm & radius**
- **Saved Favorite destinations & Recent stop history** (Room `destinations` table)
- **Trip recordings** (debug-only `debug_trips.db` CSV/GPX exports remain local unless manually shared via the Android Share Sheet)
- **Preferences** (alarm tone, volume, vibration, language, units, theme, debug toggle) in `DataStore`
- **PII**: Zero emails, zero phone numbers, zero names/usernames, zero advertising IDs (`AD_ID`), zero device IMEI/MAC/SSAID.

### What Leaves the Device ONLY When You Opt Into External Services

| Feature | Default State | Network Endpoint | Exact Bytes Transmitted | Can Be Disabled? |
| :--- | :--- | :--- | :--- | :--- |
| **Core GPS Tracking & Alarm** | Enabled (Offline) | **None** | **0 bytes** | Always offline |
| **Community Bus Stops Sync** | Toggle starts `true`, inactive when keys blank or offline | `SUPABASE_URL/rest/v1/rpc/stops_in_bbox` | Coarse map/region **bounding box** (`min_lat, min_lng, max_lat, max_lng`) + incremental `since_updated_at` timestamp + random anonymous JWT (`sub` UUID). **Never** continuous user trace. | Yes (**Settings -> Show Community Bus Stops = OFF** -> stops all requests & WorkManager sync) |
| **Suggest / Confirm / Report Stop** | User action only | `SUPABASE_URL/rest/v1/rpc/submit_community_stop`, `/rest/v1/stop_confirmations`, `/rest/v1/reports` | Only the **pinned stop's** `name_bn`, `name_en`, `(lat, lng)` OR `(stop_id, vote)` OR `(stop_id, reason)`, signed with your random anonymous UUID. | Yes (Settings toggle OR don't tap Suggest/Confirm/Report) |
| **OpenStreetMap Tiles & Search** | Active when viewing maps / searching online | `tile.openstreetmap.org`, `nominatim.openstreetmap.org` | Viewport tile coords (`z/x/y`) while map screens are open online, plus typed search text or tapped destination pin coordinates (not continuous tracking). Offline presets & cached Room stops resolve locally without network. | Works offline with cached data |

When **Show Community Bus Stops** is toggled **OFF** (or when `SUPABASE_URL` / `SUPABASE_ANON_KEY` are blank), **0 bytes** are sent to Supabase and `CommunityStopSyncScheduler` cancels all scheduled WorkManager sync jobs.

---

## 2. Data Model

```
┌─────────────────────────────────────┐         ┌──────────────────────────────────────┐
│            public.stops             │         │       public.stop_confirmations      │
├─────────────────────────────────────┤         ├──────────────────────────────────────┤
│ id (UUID, PK)                       │◄───────┐│ stop_id (UUID, FK -> stops.id, PK)   │
│ name_bn (TEXT)                      │        ├│ user_id (UUID = auth.uid(), PK)      │
│ name_en (TEXT)                      │        ││ vote (SMALLINT: +1 or -1)            │
│ geom (PostGIS geography Point 4326) │        ││ created_at / updated_at (TIMESTAMPTZ)│
│ status ('pending'|'approved'|'hidden')       │└──────────────────────────────────────┘
│ submitted_by (UUID = auth.uid())    │        │
│ confirm_count (INT, trigger-owned)  │        │┌──────────────────────────────────────┐
│ report_count (INT, trigger-owned)   │        ││            public.reports            │
│ created_at / updated_at             │        ├├──────────────────────────────────────┤
└─────────────────────────────────────┘        └│ id (UUID, PK), stop_id (UUID, FK)    │
                                                │ user_id (UUID = auth.uid())          │
                                                │ reason (ENUM text), details (TEXT)   │
                                                └──────────────────────────────────────┘
```

Local Android Room cache ([CommunityStopEntity.kt](../app/src/main/java/com/destinationalarm/app/data/local/entity/CommunityStopEntity.kt)) mirrors non-hidden stops into `community_stops`, tracks bounding-box cursors in `sync_regions`, and buffers offline mutations in `pending_stop_actions`.

---

## 3. Threat Model & Mitigations

| Threat | Vector | Mitigation Implemented | Residual Risk / Limitation |
| :--- | :--- | :--- | :--- |
| **Passenger tracking via backend logs** | Correlating frequent location queries or submissions back to a passenger | App **never** uploads GPS tracks; sync fetches coarse `~6 km` radius bounding boxes on unmetered Wi-Fi (max every 15 min) or explicit search, and anonymous auth UUIDs hold no email/phone/PII. | Supabase/Cloudflare edge logs temporarily observe client IP during voluntary sync; users on sensitive connections can toggle **Community Bus Stops = OFF**. |
| **Sybil / self-confirmation bypass** | Attacker mints multiple anonymous accounts to promote fake stops (`pending` -> `approved`) | `(stop_id, user_id)` primary key enforces 1 vote per anonymous UID; configurable `approval_threshold` (`N = 3`) in Postgres triggers; server-side hourly submission (`5/hr`) and vote/report (`30/hr`) limits; Supabase Anonymous Auth + CAPTCHA/rate-limits can be tuned at edge. | Without phone/email KYC, a determined attacker rotating IPs/sessions could generate multiple anon UIDs; raising `approval_threshold` in `stop_moderation_config` mitigates without app update. |
| **Destructive vandalism / deleting real stops** | Malicious actor reports legitimate busy hubs (e.g., Farmgate) to hide them | `UNIQUE (stop_id, user_id)` caps each user to 1 report per stop; `hide_report_threshold` (`M = 3`) is configurable; stops move to `'hidden'` (soft-hidden, auditable in SQL) rather than hard-deleted, allowing fast admin restore. | Coordinated M distinct accounts could temporarily hide an approved stop until moderator review. |
| **Edit/tamper of others' stops or counts** | Calling `PATCH /rest/v1/stops` to alter coordinates or inflate `confirm_count` | Postgres **Row Level Security (RLS)** blocks updates/deletes on stops owned by other `auth.uid()`s; client inserts force `status = 'pending'`; `confirm_count`, `report_count`, and status promotions are maintained strictly by `SECURITY DEFINER` triggers. | Author may adjust typos on their own still-`pending` stop before approval; approved stops are immutable to clients. |
| **Map clutter / duplicate spam** | Submitting slight spelling variants of an existing stop | **Dual deduplication**: client-side `StopDeduplicator` + Postgres `enforce_stop_submission_rules` trigger (`pg_trgm` trigram similarity `>= 0.55` in Bangla or English within `150 m`). | Totally unrelated names within `150 m` are still allowed intentionally (e.g., opposite-side or distinct nearby counters). |
| **Client-extracted Supabase `anon` key** | Reverse engineering the APK reveals `BuildConfig.SUPABASE_ANON_KEY` | This key is explicitly a **publishable anon key** designed for client shipping; **`service_role` keys are never compiled into Android or git**; all authorization is enforced server-side in Postgres RLS policies + triggers. | Same as any mobile BaaS app: rate limits in Supabase Dashboard and RLS rules protect data integrity if the anon key is extracted. |
| **Network outage / airplane mode breaking alarms** | Failed HTTP calls blocking foreground location tracking or throwing uncaught exceptions | Tracking (`TrackingForegroundService` + `AlarmTriggerEngine` + `GeofenceManager`) has **zero dependencies** on `StopRepository` or Supabase; all sync I/O is isolated in `StopRepositoryImpl` (`Dispatchers.IO` + `runCatching`) with Room fallback. | Pending community votes/suggestions wait in `pending_stop_actions` until connectivity resumes. |

---

## 4. Credential Hygiene

- Local development keys (`SUPABASE_URL`, `SUPABASE_ANON_KEY`, `MAPS_API_KEY`) live strictly in `local.properties` (listed in `.gitignore`).
- Release builds read secrets dynamically from CI environment/secrets (`SUPABASE_URL`, `SUPABASE_ANON_KEY`) without writing them into version-controlled files.
