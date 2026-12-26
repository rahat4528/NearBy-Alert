# Google Play Store Compliance: Background Location, Data Safety & Full-Screen Intent

Use the text below when completing **App Content → Sensitive Permissions** and **Data Safety** forms in Google Play Console.

---

## 1. Background Location Permission (`ACCESS_BACKGROUND_LOCATION`) Justification

### Core Feature Description
> NearBy Alert is a GPS destination wake-up alarm designed for sleeping bus passengers and commuters. When a passenger sets a destination stop and locks their phone or puts it in their pocket, the app must continue monitoring their distance to the chosen stop and trigger a full-screen wake-up alarm upon arrival — even if the screen is off or the app was pushed to the background by the OS.

### Why Foreground-Only Location Is Insufficient
> During 1–8 hour bus journeys, users turn off their screen to sleep or switch to other apps. Without background location access (`ACCESS_BACKGROUND_LOCATION`), Play Services backup geofencing cannot operate if the operating system or OEM battery manager suspends the app, and active trips cannot be reliably restored or monitored after device Doze or reboot.

### Prominent In-App Disclosure (Implemented in `OnboardingScreen`)
Before launching the system `ACCESS_BACKGROUND_LOCATION` prompt, the app shows an explicit modal disclosure dialog (`onboarding_bg_disclosure_body`, or `onboarding_bg_disclosure_body_with_community` when Community Stops is enabled & configured):
> *"NearBy Alert collects precise and background location data ONLY while a bus trip alarm is active, so it can monitor distance to your chosen stop and trigger your wake-up alarm even when the screen is off, the phone is in your pocket, or the app is not open on screen. All location tracking data stays strictly on your device and is never shared or uploaded."*

*(For exact Community Stops disclosure text and complete Play Console form answers, see [docs/release/POLICY_DECLARATIONS.md](release/POLICY_DECLARATIONS.md).)*

### Video Demonstration Checklist for Play Review
Record a short screen-recording (< 60s) showing:
1. Launching the app and viewing **Quick Phone Setup** prominent disclosure for Background Location.
2. Granting **While using the app** → **Allow all the time**.
3. Picking a destination on the map, choosing a radius (`500 m`), and tapping **Confirm**.
4. Locking the screen / navigating to home screen while the persistent notification displays remaining distance.
5. Simulating arrival so the full-screen wake-up alarm appears.

---

## 2. Foreground Service (`foregroundServiceType="location"`) Justification

- **Service**: `TrackingForegroundService`
- **Use Case**: User-initiated continuous GPS distance tracking during an active bus journey (`Set Destination Alarm` → `Cancel Tracking` or `I'm Awake / Stop Alarm`).
- **User Visibility**: Displays an ongoing, silent, low-priority persistent notification with real-time distance remaining, ETA, and a one-tap **Stop Tracking** action.

---

## 3. Full-Screen Intent (`USE_FULL_SCREEN_INTENT`) Justification

- **Category**: **Alarm** (`NotificationCompat.CATEGORY_ALARM`)
- **Justification**: The core purpose of NearBy Alert is waking sleeping bus passengers before they miss their stop. Standard heads-up notifications cannot reliably wake a sleeping user whose phone is locked in a pocket or bag. `AlarmPlaybackService` posts an alarm-category notification with `setFullScreenIntent` to display `AlarmActivity` directly over the lock screen with oversized **I'm Awake / Stop Alarm** and **Snooze 1 min** buttons.

---

## 4. Exact Alarm (`SCHEDULE_EXACT_ALARM`) Justification

- **Justification**: Used strictly when the user taps **Snooze 1 min** on an active arrival alarm, so the 60-second snooze wakes the passenger reliably even in Doze mode. Falls back cleanly to `setAndAllowWhileIdle` if exact-alarm permission is not granted.

---

## 5. Google Play Data Safety Summary (See `docs/release/DATA_SAFETY.md` for Full Mode A / Mode B Tables)

- **When `SUPABASE_URL` is blank (offline-only release build)**: **No** backend data collected or shared (`OkHttpSupabaseStopService.isConfigured() == false`, zero analytics/ads SDKs; OSM map tile & place search requests contain no user identifiers).
- **When `SUPABASE_URL` & `SUPABASE_ANON_KEY` are configured (Community Stops enabled by default, toggleable OFF in Settings)**: Collects only optional user-contributed bus stops (`name_en`, `name_bn`, pinned coordinates, `+1/-1` votes, report reason), coarse bounding-box sync regions, and a random passwordless Anonymous Auth UUID — **never** live trip GPS history, email, phone, or device identifiers. See [docs/release/DATA_SAFETY.md](release/DATA_SAFETY.md).
