# Privacy Policy — NearBy Alert

**Effective Date:** December 15, 2026
**Package ID:** `com.destinationalarm.app`

NearBy Alert ("the App") is an offline-first GPS bus-stop alarm built with strict privacy protections. Your core alarm works without accounts, without analytics SDKs, without advertisements, and without sending your live location trail to any server. An optional crowd-sourced Dhaka Bus Stops database transmits 0 bytes when backend keys are omitted (default standalone build) or whenever **Show Community Bus Stops** is toggled OFF in Settings. For the complete Play Console hostable version, see [docs/release/PRIVACY_POLICY.md](release/PRIVACY_POLICY.md).

## 1. Data We Process (On-Device Only)
- **Location Data (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`)**:
  - Used exclusively on your device while an alarm trip is active to calculate the straight-line distance to your selected bus stop, estimate arrival time, update the active trip notification, and trigger your wake-up alarm (including via backup geofencing when the screen is off or the app is in the background).
  - Live trip GPS tracks are **never uploaded, stored, or shared** with our servers or any third-party analytics/ad networks.
- **Physical Activity (`ACTIVITY_RECOGNITION`, Optional)**:
  - Used purely on-device to detect stationary traffic far from your stop and save battery; declining it changes nothing about your privacy and all alarms still work.
- **Saved Destinations & Settings**:
  - Favorites (such as Home, Office, University), recent stops, alarm tone choices, voice settings, and preferences are stored locally on your device using Android Room and DataStore.

## 2. Optional Online Features (User-Controlled)
- **OpenStreetMap Tiles, Nominatim Search & Pin Lookup (Default Free Mode)**: When browsing map screens online, tiles load around the viewport from `tile.openstreetmap.org`. When searching stops or tapping to look up a pin address online, typed queries or tapped pin coordinates are checked against Android's system `Geocoder` and `nominatim.openstreetmap.org` (cached locally in Room for 30 days). Continuous live GPS tracking is never streamed to Nominatim.
- **Google Maps / Places (Optional Mode)**: Activated only in builds configured with `MAPS_API_KEY` when selected in **Settings → Map Provider**, governed by Google's Privacy Policy.
- **Crowd-Sourced Dhaka Bus Stops (Optional Supabase + PostGIS Backend)**: In standalone builds with blank `SUPABASE_URL`/`SUPABASE_ANON_KEY`, 0 requests are made. When configured at build time and enabled in **Settings → Show Community Bus Stops**, periodic unmetered Wi-Fi sync fetches stops in a coarse `~6 km` bounding box (using last known region) and voluntary stop suggestions/votes/reports use passwordless Anonymous Auth (a random UUID with no email, phone, name, or device ID). Live trip routes are never uploaded, and toggling **Show Community Bus Stops** OFF reduces backend traffic to zero bytes.

## 3. Data Retention & Deletion
- All saved destinations and preferences remain solely on your device. You can delete any destination inside the app or clear all data at any time by uninstalling the app or clearing app storage in Android Settings.

## 4. Children's Privacy
The App does not knowingly collect personal information from anyone, including children under 13.

## 5. Contact
For privacy questions, open an issue on the project repository or contact the developer via the Google Play listing email.
