# Google Play Console Policy Declarations & Permission Audit

Copy these answers directly into **Google Play Console → Monitor and improve → App content**.  
Items marked **`[VERIFY IN CONSOLE]`** depend on live Console form wording, deadline enforcement, or Pre-launch report inspection and must be confirmed directly inside Play Console before clicking **Submit for review**.

---

## 1. Background Location (`ACCESS_BACKGROUND_LOCATION`)

### Prominent In-App Disclosure (`OnboardingScreen.kt`)
Shown as an explicit modal dialog **before** the Android system `ACCESS_BACKGROUND_LOCATION` prompt:
- **When Community Stops is OFF or unconfigured (`onboarding_bg_disclosure_body`)**:
  > *"NearBy Alert collects precise and background location data ONLY while a bus trip alarm is active, so it can monitor distance to your chosen stop and trigger your wake-up alarm even when the screen is off, the phone is in your pocket, or the app is not open on screen. All location tracking data stays strictly on your device and is never shared or uploaded."*
- **When Community Stops is configured and ON (`onboarding_bg_disclosure_body_with_community`)**:
  > *"NearBy Alert collects precise and background location data ONLY while a bus trip alarm is active, to monitor distance to your chosen stop and trigger your wake-up alarm even when the screen is off or in your pocket. Your trip GPS trail stays strictly on your device and is never uploaded. Only if you keep the optional Community Bus Stops database enabled are coarse map bounding boxes and voluntary stop suggestions sent anonymously (disable anytime in Settings)."*

### Play Console Form Answers
1. **Core feature description (`[VERIFY IN CONSOLE]` exact character cap)**:
   > NearBy Alert is a GPS destination wake-up alarm for bus commuters in Bangladesh. A passenger picks their destination bus stop and alert radius (10 m to 20 km), arms the trip, locks their phone, and sleeps or puts the device in a pocket. While the trip is active, the app monitors distance to the stop continuously so a loud `USAGE_ALARM` ring, vibration, spoken cue, and lock-screen prompt wake the passenger before they miss their stop—regardless of route detours or mobile data loss.
2. **Why foreground-only location is insufficient (`[VERIFY IN CONSOLE]`)**:
   > Bus journeys commonly last 1 to 8 hours while the passenger's screen is off inside a pocket or while using other apps. If the operating system or OEM task killer terminates or suspends the foreground service—or if the device reboots mid-trip—foreground-only access cannot evaluate Play Services backup geofences (`GeofenceManager`), restore active monitoring after reboot (`BootCompletedReceiver`), or reliably complete trip arrival detection in the background. Background location is requested ONLY while an alarm trip is armed.
3. **User-visible benefit**:
   > Prevents sleeping or distracted bus passengers from overshooting stops on highway and city routes by guaranteeing independent backup geofence delivery and crash/reboot recovery even when the screen is locked.
4. **Demo Video URL**: Attach YouTube Unlisted link recorded using `docs/release/VIDEO_SCRIPTS.md` (Video 1).

---

## 2. Foreground Service Permissions (`FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`)

### `FOREGROUND_SERVICE_LOCATION` (`TrackingForegroundService`)
- **Use Case**: User-initiated continuous distance-to-stop monitoring starting when the passenger taps **Set Destination Alarm** and ending automatically when they tap **Cancel Tracking** or **I'm Awake / Stop Alarm**.
- **Visible Indicator**: Silent, ongoing persistent notification displaying `"Tracking to <Stop> • <Distance> left"`, current ETA, and an immediate **Stop Tracking** action button.
- **Demo Video**: See `docs/release/VIDEO_SCRIPTS.md` (Video 2, or combined sequence showing ongoing notification + live distance update + Stop action). `[VERIFY IN CONSOLE]`

### `FOREGROUND_SERVICE_MEDIA_PLAYBACK` (`AlarmPlaybackService`)
- **Use Case**: Plays the wake-up alarm audio over `AudioAttributes.USAGE_ALARM` (plus optional Bangla/English spoken arrival prompt) as soon as arrival occurs until the user presses **Stop Alarm** or **Snooze 1 min**. `[VERIFY IN CONSOLE]` whether Console prompts separately for `mediaPlayback` or accepts alarm audio justification under **Alarm / Utility** foreground services.

---

## 3. Full-Screen Intent (`USE_FULL_SCREEN_INTENT`)

- **Console Category**: **Alarm** (`NotificationCompat.CATEGORY_ALARM`).
- **Justification**: NearBy Alert is an alarm-clock-style wake-up trigger for sleeping transit passengers. On a locked phone in a pocket or dark bus cabin, a passive heads-up notification cannot wake a sleeping commuter before the bus passes their stop. When `NotificationManager.canUseFullScreenIntent()` is granted (default on Android 14+ for approved alarm apps), `AlarmPlaybackService` displays `AlarmActivity` directly over the lock screen with oversized **I'm Awake / Stop Alarm** and **Snooze 1 min** buttons. `[VERIFY IN CONSOLE]`
- **Graceful Fallback When Denied / Revoked**:
  - `SystemHealthMonitor` checks `NotificationManager.canUseFullScreenIntent()` on Android 14+ (API 34+).
  - While tracking is active with permission revoked, `TrackingHealthEvaluator` raises `HealthIssueType.FULL_SCREEN_INTENT_MISSING` with a **Fix** action deep-linking directly to `Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`.
  - If still revoked at arrival time, `AlarmPlaybackService.buildAlarmNotification` skips `setFullScreenIntent(...)` cleanly, keeps loud `USAGE_ALARM` audio + vibration running, and posts a `PRIORITY_MAX` lock-screen notification titled `"<distance> away • Tap to open Stop & Snooze"` with direct action buttons.

---

## 4. Exact Alarms (`SCHEDULE_EXACT_ALARM` Audit)

- **`USE_EXACT_ALARM` is NOT declared** in `AndroidManifest.xml` (nor merged by dependencies), avoiding Play Store's strict clock/calendar-only policy block.
- **`TrackingWatchdogScheduler`** uses `AlarmManager.setAndAllowWhileIdle(...)` + 15-minute `WorkManager` (does **not** require `SCHEDULE_EXACT_ALARM`).
- **`SnoozeScheduler`** checks `AlarmManager.canScheduleExactAlarms()`: if user-granted in *Alarms & reminders*, it calls `setAlarmClock(...)` for 60-second Doze-accurate snooze; if denied by default on Android 14+, it falls back gracefully to `setAndAllowWhileIdle(RTC_WAKEUP, ...)` without prompting forced failure.
- **Note**: Under Android 15 (`targetSdk = 35`), `SCHEDULE_EXACT_ALARM` is denied by default and generally requires no special Play Console declaration form unlike `USE_EXACT_ALARM` (`[VERIFY IN CONSOLE]`). If Play Console still flags `SCHEDULE_EXACT_ALARM` during review, you can safely delete `<uses-permission android:name="android.permission.SCHEDULE_EXACT_ALARM" />` and rely solely on `setAndAllowWhileIdle` for snooze.

---

## 5. Complete Manifest Permission Audit (`AndroidManifest.xml` + Merged Dependencies)

Inspected from `app/src/main/AndroidManifest.xml` and `manifest-merger-debug-report.txt`:

| Permission | Origin | Reason Required | Kept? |
| :--- | :--- | :--- | :---: |
| `INTERNET` | App manifest | Load OpenStreetMap tiles, Nominatim search, optional Supabase stop sync | Yes |
| `ACCESS_NETWORK_STATE` | App manifest | WorkManager `UNMETERED`/`CONNECTED` constraints before optional sync | Yes |
| `ACCESS_WIFI_STATE` | Merged (OSMDroid) | OSMDroid network tile availability helper | Merged |
| `ACCESS_COARSE_LOCATION` | App manifest | Required alongside `ACCESS_FINE_LOCATION` on Android 12+ | Yes |
| `ACCESS_FINE_LOCATION` | App manifest | Meter-level GPS accuracy for `10 m–500 m` stop radii | Yes |
| `ACCESS_BACKGROUND_LOCATION` | App manifest | Backup Play Services Geofence + recovery while screen locked | Yes |
| `ACTIVITY_RECOGNITION` | App manifest | Optional `IN_VEHICLE`/`STILL` battery optimization in `LocationPolicy` (app works fully if denied) | Yes |
| `FOREGROUND_SERVICE` | App manifest | Base permission for foreground tracking and alarm services | Yes |
| `FOREGROUND_SERVICE_LOCATION` | App manifest | Required on Android 14+ for `TrackingForegroundService` | Yes |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | App manifest | Required on Android 14+ for `AlarmPlaybackService` audio | Yes |
| `POST_NOTIFICATIONS` | App manifest | Persistent trip status notification & wake-up alarm alerts (Android 13+) | Yes |
| `WAKE_LOCK` | App manifest | Bounded 10 s trigger wake lock & ringing wake lock in `AlarmPlaybackService` | Yes |
| `VIBRATE` | App manifest | Strong repeating arrival vibration pattern (`VibrationAttributes.USAGE_ALARM`) | Yes |
| `USE_FULL_SCREEN_INTENT` | App manifest | Lock-screen `AlarmActivity` wake-up UI (`CATEGORY_ALARM`) | Yes |
| `SCHEDULE_EXACT_ALARM` | App manifest | Optional precise 1-min Snooze `setAlarmClock` with `setAndAllowWhileIdle` fallback | Yes |
| `RECEIVE_BOOT_COMPLETED` | App manifest | `BootCompletedReceiver` to restore active trip or notify after reboot | Yes |
| `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` | Merged (AndroidX Core) | Standard AndroidX internal dynamic broadcast protection | Merged |
| `AD_ID` / `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` / `USE_EXACT_ALARM` | **Absent** | Intentionally omitted (no ads; opens system battery list instead of silent bypass; no clock-only exact alarm permission) | **Removed / Omitted** |

---

## 6. Store Metadata, Safety Disclaimer, Target API & 16 KB Page-Size Notes

- **Content Rating (IARC)**: Category **Reference, News, or Educational / Utility — Maps & Navigation** (`[VERIFY IN CONSOLE]`).
  - Violence, Sexuality, Profanity, Controlled Substances, Gambling: **No**.
  - Shares User Location with Other Users: **No** (live GPS never shared).
  - User-Generated Content (UGC): If optional Community Dhaka Bus Stops is enabled (`SUPABASE_URL` present), users can submit stop text names & pin coordinates (`status = 'pending'`, promoted via moderation triggers, reportable via 5 reasons). **Note**: Declare mild UGC text/pin moderation if enabled; **No** for offline-only builds without Supabase keys. `[VERIFY IN CONSOLE]`
- **Target Audience & Ads**: Target ages **13+** (or **18+ / Not aimed at children** so Families Policy is not triggered). **Ads**: `No, this app does not contain ads.`
- **Safety-Critical Disclaimer**: The app explicitly avoids claiming navigation or safety-critical guarantees and surfaces `"Do not rely on this app as your only way to reach your stop."` on Home, Onboarding, and Active Tracking screens.
- **Target API Level**: Currently `compileSdk = 35`, `targetSdk = 35` (Android 15). **Note**: Google Play enforces **`targetSdk = 36` (Android 16) starting August 31, 2026** (extension available to November 1, 2026). Upgrade `targetSdk` to `36` before that Play Console enforcement cutoff. `[VERIFY IN CONSOLE]`
- **16 KB Memory Page-Size Requirement (`Android 15+` Google Play Check)**:
  - Inspected `app/build/outputs/apk/debug/app-debug.apk`: the project contains **zero custom C/C++ NDK `.so` libraries**. The only `.so` files present are Jetpack's `libandroidx.graphics.path.so` and `libdatastore_shared_counter.so` (8 entries across `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`).
  - Verify Play Console's **App bundle explorer → 16 KB ELF alignment status** passes automatically (upgrade Jetpack DataStore/Compose BOM if Console flags either bundled `.so`). `[VERIFY IN CONSOLE]`
