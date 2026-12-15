# Supabase Crowd-Sourced Dhaka Bus-Stop Backend

Optional, privacy-preserving Supabase backend using **Postgres + PostGIS + pg_trgm + Row Level Security (RLS)** and **Anonymous Auth**.

The Android app works **100% offline without configuring Supabase**. Enabling it lets commuters share bus stops (Bangla + English names) and crowd-verify them.

---

## 1. Create Supabase Project & Enable Extensions

1. Create a new Supabase project in the closest region (`ap-southeast-1` Singapore for lowest latency from Bangladesh).
2. In **Authentication -> Providers -> Anonymous Sign-Ins**:
   - Toggle **Enable Anonymous Sign-Ins** **ON** (no email/phone providers required).
   - Keep rate limits conservative in Supabase Auth settings.
3. In **SQL Editor**, run the migration file:
   - [202612110001_community_stops.sql](migrations/202612110001_community_stops.sql)
4. Optionally load starter Dhaka bus stops:
   - Run [seed.sql](seed/seed.sql) in the SQL Editor (or adapt [dhaka_stops_seed.json](seed/dhaka_stops_seed.json)).

---

## 2. Configure Moderation Thresholds

Thresholds are stored cleanly in `public.stop_moderation_config` (`id = 1`) and enforced by triggers:

```sql
UPDATE public.stop_moderation_config
SET approval_threshold = 3,          -- N independent +1 votes to promote pending -> approved
    hide_report_threshold = 3,       -- M distinct reports to move stop -> hidden
    duplicate_radius_meters = 150.0, -- Radius for spatial duplicate check
    duplicate_similarity_threshold = 0.55,
    max_submissions_per_hour = 5,
    max_actions_per_hour = 30
WHERE id = 1;
```

---

## 3. Configure Android & CI Keys (Never Commit Keys)

### Local development (`local.properties`, gitignored)

Copy `local.properties.example` to `local.properties` and add your Supabase project URL and **anon (publishable) key** only (never use `service_role` in client apps!):

```properties
SUPABASE_URL=https://YOUR_PROJECT_REF.supabase.co
SUPABASE_ANON_KEY=YOUR_SUPABASE_ANON_KEY
```

### GitHub Actions CI/Release Secrets

Add optional repository secrets/variables if building connected release artifacts:
- `SUPABASE_URL`
- `SUPABASE_ANON_KEY`

When blank or unset, the Android app compiles cleanly and runs completely offline using Room caches and built-in offline Dhaka landmarks.

---

## 4. Verify Deployment with `curl`

1. Obtain an anonymous JWT:

```bash
curl -X POST "https://YOUR_PROJECT_REF.supabase.co/auth/v1/signup" \
  -H "apikey: YOUR_SUPABASE_ANON_KEY" \
  -H "Content-Type: application/json" \
  -d '{}'
```

2. Query approved stops near Farmgate (`stops_near_point` RPC):

```bash
curl -X POST "https://YOUR_PROJECT_REF.supabase.co/rest/v1/rpc/stops_near_point" \
  -H "apikey: YOUR_SUPABASE_ANON_KEY" \
  -H "Authorization: Bearer <ACCESS_TOKEN>" \
  -H "Content-Type: application/json" \
  -d '{"target_lat": 23.7561, "target_lng": 90.3872, "radius_meters": 5000}'
```

3. Test cross-device moderation flow:
   - Device A submits a new stop via `submit_community_stop` (status = `pending`, `confirm_count = 1`).
   - Device B (and C when `approval_threshold = 3`) calls `POST /rest/v1/stop_confirmations` with `{"stop_id":"...","vote":1}`.
   - Once confirmations reach `approval_threshold`, `stops.status` automatically transitions to `'approved'` and appears on public queries.
