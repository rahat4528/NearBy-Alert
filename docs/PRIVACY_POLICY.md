# Privacy Policy — NearBy Alert (DestinationAlarm)

**Effective Date:** December 11, 2026

NearBy Alert ("the App") is built with a strict privacy-first, local-only architecture. There is **no backend server**, **no user account**, **no advertising SDK**, and **no analytics tracking**.

## 1. Data We Process (On-Device Only)
- **Location Data (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`)**:
  - Used exclusively on your device to calculate the straight-line distance to your selected bus stop, estimate arrival time, update the active trip notification, and trigger your wake-up alarm (including via backup geofencing when the screen is off or the app is in the background).
  - Location coordinates are **never uploaded, stored, or shared** with our servers or any third-party analytics/ad networks.
- **Saved Destinations & Settings**:
  - Favorites (such as Home, Office, University), recent stops, alarm tone choices, and preferences are stored locally on your device using Android Room and DataStore.

## 2. Optional Map & Place Search Requests
- **OpenStreetMap / Nominatim (Default Free Mode)**: When you search for a stop or drop a pin to look up an address, only the search query or tapped pin coordinates are sent to OpenStreetMap Nominatim / device Geocoder to fetch map tiles or address labels. Your live continuous GPS tracking stream is never sent to Nominatim.
- **Google Maps / Places (Optional Mode)**: If enabled in Settings with a Google API key, map tile and autocomplete requests are governed by Google's Privacy Policy.

## 3. Data Retention & Deletion
- All saved destinations and preferences remain solely on your device. You can delete any destination inside the app or clear all data at any time by uninstalling the app or clearing app storage in Android Settings.

## 4. Children's Privacy
The App does not knowingly collect personal information from anyone, including children under 13.

## 5. Contact
For privacy questions, open an issue on the project repository or contact the developer via the Google Play listing email.
