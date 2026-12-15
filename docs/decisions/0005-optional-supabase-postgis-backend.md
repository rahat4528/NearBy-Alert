# ADR 0005: Optional Crowd-Sourced Bus Stops on Supabase (Postgres + PostGIS + RLS)

- **Status**: Accepted
- **Date**: 2026-12-11
- **Context**: Official Dhaka bus-stop datasets are incomplete or omit local informal stop names in Bangla and English. Adding a shared community database helps passengers find stops faster, provided network failures or server unavailability never delay alarms or leak rider trajectories.
- **Options Considered**:
  1. **Custom backend service (FastAPI / Node + self-hosted Postgres)**: Full control, but adds server ops, authentication boilerplate, and maintenance burden.
  2. **Firebase Firestore**: Good mobile sync, but lacks native PostGIS spatial polygons/meter distance queries (`ST_DWithin`) and SQL trigram similarity triggers for duplicate filtering.
  3. **Optional Supabase (Postgres + PostGIS + `pg_trgm` + RLS + passwordless Anonymous Auth) + Room Offline Cache**: Native geospatial indexing, server-side moderation (`N` confirmations -> `approved`, `M` reports -> `hidden`) and duplicate rejection in SQL triggers, anonymous UID scoping with no email/phone, Room offline fallback + WorkManager exponential backoff, and a complete Settings opt-out toggle.
- **Decision**: Choose Option 3 behind `SupabaseStopService` and `OkHttpClient`, storing keys only in gitignored `local.properties` / CI secrets.
- **Consequences**: App operates identically offline or when Supabase keys are omitted; network outages queue mutations cleanly in Room (`pending_stop_actions`) with temp ID remapping (`local-*` -> server UUID) once online.
