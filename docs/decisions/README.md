# Architecture Decision Records (`docs/decisions/`)

Formal ADRs capturing the 6 foundational design trade-offs in **NearBy Alert (DestinationAlarm)**. A chronological engineering log is also maintained in [`DECISIONS.md`](../../DECISIONS.md).

| ADR | Decision | Status |
| :--- | :--- | :--- |
| [0001](0001-swappable-map-provider-osm-default.md) | Swappable `MapProvider` Interface with Free OpenStreetMap Default | Accepted |
| [0002](0002-foreground-service-plus-geofence-watchdog.md) | Foreground Location Service Paired with Backup Geofence & Watchdog Recovery | Accepted |
| [0003](0003-activity-aware-adaptive-duty-cycling.md) | Activity- & Speed-Aware Duty Cycling Bounded by a Mathematical Safety Ceiling | Accepted |
| [0004](0004-privacy-first-local-first-model.md) | Local-First Zero-Location-Upload Privacy Model & Store Policy Hygiene | Accepted |
| [0005](0005-optional-supabase-postgis-backend.md) | Optional Crowd-Sourced Bus Stops on Supabase (Postgres + PostGIS + RLS) | Accepted |
| [0006](0006-bangla-tts-with-offline-raw-fallback.md) | Complementary Spoken Bangla (`bn-BD`) TTS & Debug-Only Raw Placeholder Gate | Accepted |
