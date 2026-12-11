# Google Play Store Declarations: Background Location & Foreground Service

Use the text below when completing the **App Content → Sensitive Permissions** forms in Google Play Console.

---

## 1. Background Location Permission (`ACCESS_BACKGROUND_LOCATION`) Justification

### Core Feature Description
> NearBy Alert is a GPS destination wake-up alarm designed for sleeping bus passengers and commuters. When a passenger sets a destination stop and locks their phone or puts it in their pocket, the app must continue monitoring their distance to the chosen stop and trigger a full-screen wake-up alarm upon arrival — even if the screen is off or the app was pushed to the background by the OS.

### Why Foreground-Only Location Is Insufficient
> During 1–8 hour bus journeys, users turn off their screen to sleep or switch to other apps. Without background location access (`ACCESS_BACKGROUND_LOCATION`), Play Services backup geofencing cannot operate if the operating system or OEM battery manager suspends the app, and active trips cannot be reliably restored or monitored after device Doze or reboot.

### Prominent In-App Disclosure Summary (Implemented in Onboarding)
Before requesting `ACCESS_BACKGROUND_LOCATION`, the **Reliability Setup (`OnboardingScreen`)** explicitly explains:
> *"Allow Background Location (All the time): Allows backup geofencing and recovery if the OS stops the UI while your screen is off in your pocket."*
Users only trigger the system background permission prompt after tapping **Allow Always** on that disclosure screen.

### Video Demonstration Checklist for Play Review
Record a short screen-recording (< 60s) showing:
1. Launching the app and viewing the **Reliability Setup** prominent disclosure for Background Location.
2. Granting **While using the app** → **Allow all the time**.
3. Picking a destination on the map, choosing a radius (`500 m`), and tapping **Set Destination Alarm**.
4. Locking the screen / navigating to home screen while the persistent **"Tracking to <Stop> • X km left"** notification remains visible.
5. Simulating arrival so the full-screen wake-up alarm appears.

---

## 2. Foreground Service (`foregroundServiceType="location"`) Justification

- **Service**: `TrackingForegroundService`
- **Use Case**: User-initiated continuous GPS distance tracking during an active bus journey (`Set Destination Alarm` → `Cancel Tracking` or `Stop Alarm`).
- **User Visibility**: Displays an ongoing, silent, low-priority persistent notification with real-time distance remaining, ETA, and a one-tap **Stop Tracking** action.

---

## 3. Exact Alarm (`SCHEDULE_EXACT_ALARM`) & Full-Screen Intent (`USE_FULL_SCREEN_INTENT`) Notes

- **Exact Alarm**: Used strictly for the user-requested **Snooze 1 min** alarm timer during an active arrival alarm; degrades gracefully to `setAndAllowWhileIdle` if revoked.
- **Full-Screen Intent**: Used strictly to wake the sleeping bus passenger over the lock screen when arriving within the destination radius (`CATEGORY_ALARM` notification).
