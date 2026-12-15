# ADR 0004: Local-First Zero-Location-Upload Privacy Model & Store Policy Hygiene

- **Status**: Accepted
- **Date**: 2026-12-11
- **Context**: GPS destination alarms sit at the intersection of sensitive Android permissions (`ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, `USE_FULL_SCREEN_INTENT`) and Play Store policy scrutiny. Commuters also distrust transit apps that silently harvest movement trails.
- **Options Considered**:
  1. **Cloud-connected trip telemetry & silent `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`**: Easy analytics, but high Play Store rejection risk and violates passenger trust.
  2. **Strictly local-first runtime with explicit consent dialogs & policy-compliant settings redirects**: Zero GPS track or alarm history ever uploaded; prominent in-app disclosures precede `ACCESS_BACKGROUND_LOCATION` and optional `ACTIVITY_RECOGNITION`; onboarding links to `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS` rather than requesting `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`.
- **Decision**: Choose Option 2. Keep all runtime telemetry (even debug Trip Recorder CSV/GPX logs under `src/debug`) strictly local on-device, exclude recording classes from `src/release`, and document the exact byte inventory in `docs/PRIVACY.md` and `docs/PLAY_STORE_BACKGROUND_LOCATION.md`.
- **Consequences**: App telemetry for QA requires explicit user opt-in and Share Sheet export from debug builds; Play Store compliance flows stay cleanly aligned with Google Play policies.
