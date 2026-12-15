# ADR 0001: Swappable `MapProvider` Interface with Free OpenStreetMap Default

- **Status**: Accepted
- **Date**: 2026-12-11
- **Context**: A bus-stop alarm needs an interactive map for pinning destinations and visualizing the wake-up radius. Using Google Maps SDK by default introduces billing dependencies, requires API keys before any contributor can build the app, and complicates open-source deployment.
- **Options Considered**:
  1. **Google Maps SDK only**: Familiar tiles and Places autocomplete, but blocks zero-cost builds without a billed Cloud project.
  2. **OSMDroid only**: Free and billing-free, but locks out teams/deployments that want Google Maps styling or Places search.
  3. **Interface abstraction (`MapProvider` + `GeocodingProvider`)**: Default to free OpenStreetMap (`OsmMapProvider` + throttled Nominatim + offline Dhaka hubs) and keep `GoogleMapProvider` switchable via `ENABLE_GOOGLE_MAPS` + `MAPS_API_KEY`.
- **Decision**: Choose Option 3 (`MapProvider` + `GeocodingProvider`). Enforce Nominatim's `1 req/s` usage policy via a `Mutex` (`1,100 ms` spacing), `User-Agent`, Room 30-day forward/reverse caching, and 28 built-in offline Dhaka stops (`DhakaOfflineHubs`).
- **Consequences**: Any developer can clone and run the full app out of the box with blank API keys; cached stops work offline; tile/search providers remain cleanly decoupled behind Compose wrappers.
