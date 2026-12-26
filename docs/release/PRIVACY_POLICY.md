# Privacy Policy — NearBy Alert

**Effective Date:** December 15, 2026  
**Package ID:** `com.destinationalarm.app`  
**Contact Email:** `[INSERT_SUPPORT_EMAIL]`  

NearBy Alert ("the App") is an offline-first GPS bus-stop alarm built with strict privacy protections. Your core alarm works without accounts, without analytics SDKs, without advertisements, and without sending your live location trail to any server.

---

## 1. Data Processed Strictly On Your Device (Never Uploaded)
- **Live GPS Tracking (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`)**:
  - Accessed **only while an alarm trip is active** to calculate the straight-line distance to your selected bus stop, estimate arrival time, show the live tracking notification, and trigger backup geofences or recovery if the OS restarts tracking with the screen locked.
  - Your live GPS fixes, active destinations, routes, Favorites (`Home`, `Office`, `University`), and Recent stops stay exclusively in your phone's local Room database and DataStore. They are **never uploaded or sold**.
- **Physical Activity (`ACTIVITY_RECOGNITION`, Optional)**:
  - Used purely on-device to detect `IN_VEHICLE` / `STILL` / `WALKING` / `ON_BICYCLE` transitions so distant stationary waits save battery without missing stops. Raw activity transitions never leave your device, and all alarms work normally if you decline this permission.
- **Voice & Notification Preferences**:
  - Alarm tone choice, volume, vibration pattern, English/Bangla language preference, spoken voice thresholds, and speech rate stay on-device in Android DataStore.

---

## 2. Optional Online Features (User-Controlled)
1. **OpenStreetMap Tiles, Address Lookup & Device Geocoder (Default Free Maps)**:
   - When viewing map screens online, map tiles load around the visible area from `tile.openstreetmap.org`.
   - When searching for a stop or tapping a pin online (if not already in offline hubs or the 30-day Room cache), typed search text or tapped pin coordinates are queried via Android's built-in `Geocoder` and OpenStreetMap Nominatim (`nominatim.openstreetmap.org`, throttled to <= 1 req / 1.1 s with `NearByAlert-Android/1.0`). Continuous live GPS tracking is never streamed to Nominatim, and once your stop is set you can turn off mobile data completely.
   - If the build includes a Google Maps API key AND you explicitly select Google Maps in **Settings → Map Provider**, map tile and Places autocomplete/details requests go to Google and are governed by [Google's Privacy Policy](https://policies.google.com/privacy).
2. **Optional Crowd-Sourced Dhaka Bus Stops (Supabase + PostGIS)**:
   - In standard open-source/release builds where Supabase credentials are left blank, **0 bytes** leave your device for community stops. When configured at build time, the toggle starts enabled unless switched **OFF** anytime in **Settings → Show Community Bus Stops** (turning it OFF stops all WorkManager sync and backend requests immediately -> **0 bytes** sent).
   - When enabled and online:
     - **Syncing stops** sends only a coarse bounding box (~6 km) and last-sync timestamp to fetch community bus stop names and coordinates.
     - **Contributing a stop, confirmation vote, or report** uses **passwordless Anonymous Authentication** (a random device-generated UUID with **no email, phone number, name, or device ID**) and sends only the bus stop name (English/Bangla), pinned stop coordinate, vote (`+1`/`-1`), or report reason.
     - Live passenger trips and destinations are **never** linked or transmitted.

---

## 3. Permissions & Why Each Exists
- **Precise & Background Location**: Distance calculation & backup lock-screen alarm delivery while a trip is active.
- **Notifications & Full-Screen Intent**: Ongoing distance notification and full-screen Wake-Up Stop/Snooze alarm UI over the lock screen.
- **Physical Activity (Optional)**: Battery-saving GPS duty cycling when stationary far from your stop.
- **Audio (`USAGE_ALARM`) & Vibration**: Ensures wake-up alarms and Bangla/English spoken announcements play even in Silent/DND mode.

---

## 4. Data Retention, Control & Deletion
- **On-device data**: Delete saved stops anytime inside the app, or clear all data by uninstalling NearBy Alert or clearing app storage in Android Settings.
- **Opting out of network sync**: Toggle **Show Community Bus Stops** OFF inside Settings to halt all background WorkManager sync and future uploads immediately.
- **Community stop removal requests**: Because contributions are anonymous, individual user accounts carry no personal profile; to request hiding or removal of an inaccurate public bus stop record, use the in-app **Report** button on the stop or contact `[INSERT_SUPPORT_EMAIL]` with the stop name and coordinates.

---

## 5. Safety Disclaimer & Children's Privacy
- **Not safety-critical**: GPS accuracy depends on satellite visibility, weather, tunnels, and OEM device settings. **Do not rely on this app as your only way to reach your stop.**
- **Children's Privacy**: The App is intended for general transit commuters aged 13+ and does not knowingly collect personal information from children.
- **Changes**: Policy updates will be posted at this URL with a revised Effective Date.
