# Google Play Console Submission Pack — NearBy Alert (`v1.0.0` / `1.0.0-rc1`)

Complete, copy-paste-ready answers for **Google Play Console** grounded strictly in the implemented code on branch `release-candidate` (`applicationId = "com.destinationalarm.app"`, `minSdk = 26`, `targetSdk = 35`).

> Items marked **`[VERIFY IN CONSOLE]`** depend on live Google Play Console UI prompts, current policy deadlines, or automated Pre-launch checks and must be verified inside Play Console before clicking **Send changes for review**.

---

## 1. Store Listing (`Grow users -> Store presence -> Main store listing`)

### A. English (`en-US` / Default)

- **App Name (`<= 30 chars`, verified `28` chars):**
  ```text
  NearBy Alert: Bus Stop Alarm
  ```
  *(Shorter alternatives: `NearBy Alert — Stop Alarm` = 25 chars, `NearBy Alert` = 12 chars.)*

- **Short Description (`<= 80 chars`, verified `78` chars):**
  ```text
  Offline GPS bus-stop alarm that wakes you before your stop on any Dhaka route.
  ```

- **Full Description (`<= 4,000 chars`, verified `2,436` chars):**
  ```text
  Never miss your bus stop again—even if you fall asleep or your bus detours unexpectedly.

  NearBy Alert is built specifically for bus passengers in Dhaka and long-distance highway commuters across Bangladesh. On noisy local buses where supervisors announce a stop only once, or on 3-hour coach rides where traffic forces sudden route diversions, turn-by-turn navigation isn't enough. NearBy Alert tracks straight-line GPS distance to your destination circle—so detours and flyovers never break your wake-up alarm.

  KEY FEATURES
  • Set an alarm in 3 taps: Pick your stop on free OpenStreetMap, search saved places, or tap/long-press anywhere to drop a pin.
  • Flexible wake-up radius: Quick presets (1 km, 500 m, 300 m, 100 m, 10 m) or custom range from 10 m to 20 km drawn directly on the map.
  • Route-independent offline tracking: Once your stop is set, GPS distance calculation, backup geofencing, and the wake-up alarm work completely without internet access (spoken cues work offline once your phone's TTS voice pack is downloaded).
  • Smart wake-up protection: Ignores noisy urban GPS jumps (double-confirmation inside radius), sends an early approaching warning for fast highway buses, and plays loud audio over the alarm stream—even when your phone is in Silent or Do Not Disturb mode—paired with repeating vibration and oversized Stop / Snooze 1 min controls over the lock screen.
  • Bangla & English spoken voice cues: Optional distance and arrival announcements (when Android bn-BD / English TTS voice data is installed on your device) play alongside the primary alarm siren.
  • Battery-smart adaptive polling: Automatically slows GPS checks far away and stays awake safely on buses with optional activity recognition plus clear warnings when GPS is off or battery drops under 15%.
  • Multi-layer OEM reliability setup: Built-in step-by-step guide for Xiaomi, Oppo, Vivo, Realme, Samsung, and Infinix/Tecno phones so Android doesn't kill your alarm while you sleep.
  • Optional crowd-sourced Dhaka stops: Browse cached stops offline or anonymously share Bangla & English stop names with fellow commuters—can be switched completely off in Settings.

  PRIVACY & SAFETY
  • Zero ads, zero analytics, and zero cloud tracking of your trips. Your live location stays strictly on your phone.
  • Do not rely on this app as your only way to reach your stop. GPS accuracy depends on satellite visibility, weather, tunnels, and phone power settings.
  ```

### B. বাংলা (`bn-BD`)

- **App Name (`<= 30 chars`, verified `27` Unicode chars `[VERIFY IN CONSOLE]`):**
  ```text
  NearBy Alert: বাস অ্যালার্ম
  ```
  *(Alternative: `NearBy Alert — বাস অ্যালার্ম` = 28 chars, `গন্তব্য অ্যালার্ম — বাস স্টপ` = 28 chars.)*

- **Short Description (`<= 80 chars`, verified `73` Unicode chars `[VERIFY IN CONSOLE]`):**
  ```text
  ইন্টারনেট ছাড়াই যেকোনো বাস রুটে স্টপ আসার আগেই জাগানোর জিপিএস অ্যালার্ম।
  ```

- **Full Description (`<= 4,000 chars`, verified `1,876` Unicode chars):**
  ```text
  বাসে ঘুমিয়ে পড়লে বা বাস হঠাৎ রুট বদলালেও আর কখনো স্টপ মিস হবে না।

  ঢাকা শহরের লোকাল বাস কিংবা দূরপাল্লার কোচের যাত্রীদের কথা ভেবে NearBy Alert তৈরি করা হয়েছে। সুপারভাইজার একবার নাম ডাকলে বা ট্রাফিক জ্যামে বাস অন্য রাস্তা ধরলেও ম্যাপের নির্দিষ্ট রুট অনুসরণ না করেই এটি আপনার গন্তব্যের সরলরৈখিক দূরত্ব মাপে—তাই রুট বদলালেও অ্যালার্ম ঠিকই বাজবে।

  মূল সুবিধাসমূহ
  • মাত্র ৩ ট্যাপে অ্যালার্ম সেট করুন: ফ্রি ওপেনস্ট্রিটম্যাপে সার্চ করুন অথবা ম্যাপে ট্যাপ করে যেকোনো স্টপ বেছে নিন।
  • নিজের মতো ব্যাসার্ধ ঠিক করুন: ১ কিমি, ৫০০ মিটার, ৩০০ মিটার, ১০০ মিটার, ১০ মিটার প্রিসেট অথবা ১০ মিটার থেকে ২০ কিমি পর্যন্ত স্লাইডার।
  • সম্পূর্ণ অফলাইনে কাজ করে: স্টপ সেট করার পর মোবাইল ডেটা ছাড়াই জিপিএস ট্র্যাকিং ও মূল অ্যালার্ম চলবে (ফোনে অফলাইন TTS ভয়েস প্যাক ডাউনলোড করা থাকলে ভয়েস ঘোষণাও অফলাইনে কাজ করবে)।
  • নির্ভরযোগ্য লক-স্ক্রিন অ্যালার্ম: ভুয়া জিপিএস জাম্প এড়াতে ডাবল-কনফার্মেশন, দ্রুত বাসের জন্য আগাম সতর্কতা, সাইলেন্ট/DND মোডেও জোরালো অ্যালার্ম ও ভাইব্রেশন এবং লক স্ক্রিনে বড় Stop ও Snooze (১ মিনিট) বাটন।
  • বাংলা ও ইংরেজিতে ভয়েস ঘোষণা: ফোনে বাংলা (bn-BD) বা ইংরেজি TTS ভয়েস ডেটা ইনস্টল থাকলে মূল অ্যালার্মের পাশাপাশি দূরত্ব ও পৌঁছানোর ঘোষণা শোনায়।
  • ব্যাটারি-সাশ্রয়ী স্মার্ট ট্র্যাকিং: দূরে থাকলে ধীরে এবং স্টপের কাছে এলে দ্রুত জিপিএস আপডেট নেয়; জিপিএস বন্ধ থাকলে বা ব্যাটারি ১৫%-এর নিচে নামলে সতর্ক করে।
  • জনপ্রিয় ফোন ব্র্যান্ডের জন্য গাইড: Xiaomi, Oppo, Vivo, Realme, Samsung ও Infinix/Tecno ফোনে ব্যাকগ্রাউন্ড ট্র্যাকিং চালু রাখার ধাপসমূহ।
  • ঐচ্ছিক কমিউনিটি ঢাকা বাস স্টপ: অফলাইনে সংরক্ষিত স্টপ খুঁজুন অথবা বেনামে নতুন বাংলা/ইংরেজি স্টপ যোগ ও যাচাই করুন (সেটিংস থেকে যেকোনো সময় সম্পূর্ণ বন্ধ রাখা যায়)।

  গোপনীয়তা ও সতর্কতা
  • কোনো বিজ্ঞাপন নেই, কোনো অ্যানালিটিক্স নেই এবং আপনার যাত্রার কোনো তথ্য সার্ভারে পাঠানো হয় না।
  • শুধুমাত্র এই অ্যাপের ওপর নির্ভর করে আপনার স্টপে পৌঁছানোর চেষ্টা করবেন না। জিপিএস নির্ভুলতা টানেল, আবহাওয়া ও ফোনের পাওয়ার সেটিংসের ওপর নির্ভর করে।
  ```

- **Store Category & Assets**:
  - **Category**: `Maps & Navigation` (fallback: `Travel & Local`) `[VERIFY IN CONSOLE]`
  - **Tags**: `Bus`, `Navigation`, `Alarm` *(max 5 tags, avoid unrelated tags)*
  - **Graphics Checklist**: [`docs/release/SCREENSHOT_PLAN.md`](SCREENSHOT_PLAN.md) (`512x512` icon SVG + `1024x500` feature graphic SVG under [`docs/play-assets/`](../play-assets/) + 8 real device captures under `docs/images/` via [`docs/CAPTURE_GUIDE.md`](../CAPTURE_GUIDE.md)).

---

## 2. App Content Declarations (`Monitor and improve -> Policy and programs -> App content`)

### A. Privacy Policy URL (Live HTTPS on GitHub Pages)
```text
https://rahat4528.github.io/NearBy-Alert/privacy.html
```
*(Backed by `website/privacy.html` deployed via `gh-pages` with `https_enforced = true`. Replace `[INSERT_SUPPORT_EMAIL]` in [`docs/release/PRIVACY_POLICY.md`](PRIVACY_POLICY.md) / [`docs/release/privacy-policy.html`](privacy-policy.html) and add a support email on `website/privacy.html` if desired.)*

### B. Data Safety Form Answers (`App content -> Data safety`)
Choose **Mode A** when your Play release AAB leaves `SUPABASE_URL` / `SUPABASE_ANON_KEY` blank in CI/local secrets (default open-source build); choose **Mode B** only if you configure Supabase credentials into the release AAB. Full field breakdown is in [`docs/release/DATA_SAFETY.md`](DATA_SAFETY.md).

- **Mode A (Default Build Without Supabase Secrets — Zero Developer Backend)**:
  - *Does your app collect or share any of the required user data types?* -> **`No`**
  - *Why code matches*: `OkHttpSupabaseStopService.isConfigured()` returns `false` (`0` Supabase calls); `RoomTripRecorder` is swapped for `NoOpTripRecorder` in release builds; zero analytics, crash, or ad SDKs exist.
  - *OSM / Geocoder transparency note `[VERIFY IN CONSOLE]`*: `OsmMapProvider` fetches tiles from `tile.openstreetmap.org` when maps are shown online; `CompositeGeocodingProvider` sends typed search queries or user-tapped destination pins to device `Geocoder` and `nominatim.openstreetmap.org` (cached 30 days locally) with zero account/device identifiers. Continuous trip GPS tracks never leave the device. Confirm in Console whether Play treats user-initiated map tile/search calls as uncollected/ephemeral (`[VERIFY IN CONSOLE]`).

- **Mode B (If `SUPABASE_URL` & `SUPABASE_ANON_KEY` Are Compiled Into the Release AAB)**:
  - *Collect or share data?* -> **`Yes`** (Optional community stop features only; live trips are never sent)
  - *Encrypted in transit?* -> **`Yes`** (`https://<project>.supabase.co` TLS)
  - *Account creation method?* -> **None / Anonymous Auth UUID only** (`[VERIFY IN CONSOLE]` whether Play wants "Other" or "Users cannot create accounts" checked since `SupabaseAuthManager` creates a passwordless anonymous UUID with zero email/phone/name)
  - *Data deletion mechanism?* -> Settings toggle **Show Community Bus Stops = OFF** stops all uploads/syncs immediately; privacy policy explains in-app **Report** + clear storage + email/GitHub Issue removal requests (`[VERIFY IN CONSOLE]` if a dedicated deletion web form URL is prompted when User ID is checked)
  - *Declared Data Types (Optional only)*:
    1. **Precise / Approximate Location**: `Collected = Yes` *(only pinned bus stop coordinates on "Suggest this stop" or coarse ~6 km region bbox query when `Show Community Bus Stops` is ON)*, `Shared = Yes` *(only public approved stop pins shown to other riders)*
    2. **App Activity -> Other user-generated content**: Voluntary stop names (`name_en`, `name_bn`), confirmation votes, report reasons (`Collected = Yes`, `Shared = Yes` for approved stops)
    3. **Personal Info / App Info -> User IDs**: Random anonymous Supabase UUID (`Collected = Yes`, `Shared = No`, used for 1-vote RLS moderation & hourly rate limiting)

### C. Ads, Content Rating, Audience & Specialized Content Declarations
| Play Console Page | Copy-Paste Answer | Code & Manifest Verification |
| :--- | :--- | :--- |
| **Ads** | **`No, my app does not contain ads`** | Zero ad SDKs in `gradle/libs.versions.toml` / `app/build.gradle.kts`; `AD_ID` absent from merged release manifest |
| **Target Audience & Content** | **`13+` or `18+` (Not aimed at children)** | Transit commuter safety/utility app; no child-directed artwork/copy (`[VERIFY IN CONSOLE]`) |
| **Content Rating (IARC)** | Category: **`Utility, Productivity, Communication, or Other`** / **`Maps & Navigation`** `[VERIFY IN CONSOLE]`<br>Violence / Sexuality / Language / Controlled Substances / Gambling: **`No`**<br>Shares live user location with other users: **`No`**<br>User-Generated Content (UGC): **`No`** in Mode A (offline-only AAB); **`Yes (text stop names + map pin with server moderation & in-app Report)`** in Mode B | Live trips never leave device; Mode B has 5-reason `reportStop` dialog + SQL moderation triggers (`[VERIFY IN CONSOLE]`) |
| **News App** | **`No`** | Not a news publication or aggregator |
| **COVID-19 Contact Tracing / Status** | **`No`** *(if still prompted `[VERIFY IN CONSOLE]`)* | Transit alarm only |
| **Health Features** | **`No`** *(does not measure fitness, steps, vitals, sleep, or medical health; `ACTIVITY_RECOGNITION` is used strictly for on-device vehicle-vs-traffic polling intervals)* `[VERIFY IN CONSOLE]` | Check if Console flags `ACTIVITY_RECOGNITION` under Health apps; clarify non-health transit utility if prompted |
| **Financial Features** | **`No`** | Zero payments, wallets, lending, or crypto |
| **Government Apps** | **`No`** | Independent open-source transit utility |
| **16 KB Page-Size & Target API** | `targetSdk = 35`, zero custom C/C++ NDK `.so`s (`8` Jetpack AAR `.so` files from `graphics-path` & `datastore`) | Check Play Console App Bundle Explorer **16 KB alignment** pass & upcoming `targetSdk = 36` deadline `[VERIFY IN CONSOLE]` |

---

## 3. Sensitive Permission Declarations (`App content -> Sensitive permissions`)

### A. Background Location (`ACCESS_BACKGROUND_LOCATION`)

#### Exact In-App Prominent Disclosure Shown Before System Prompt (`OnboardingScreen.kt`)
Shown inside a modal dialog (`AlertDialog`) with **Continue** and **Not Now** buttons strictly before `backgroundLocationLauncher.launch(ACCESS_BACKGROUND_LOCATION)`:

- **English — Default / Community Stops OFF or Unconfigured (`R.string.onboarding_bg_disclosure_body`)**:
  > NearBy Alert collects precise and background location data ONLY while a bus trip alarm is active, so it can monitor distance to your chosen stop and trigger your wake-up alarm even when the screen is off, the phone is in your pocket, or the app is not open on screen.
  >
  > All location tracking data stays strictly on your device and is never shared or uploaded.

- **English — Community Stops Enabled & Configured (`R.string.onboarding_bg_disclosure_body_with_community`)**:
  > NearBy Alert checks your location ONLY while a bus trip alarm is active, so it can measure distance to your stop and wake you even with the screen off or in your pocket.
  >
  > Your trip path stays strictly private on your device and is never uploaded. Only if you keep the optional Community Bus Stops feature enabled are general map areas and bus stops you choose to suggest shared anonymously (turn off anytime in Settings).

- **বাংলা — ডিফল্ট (`R.string.onboarding_bg_disclosure_body`)**:
  > স্ক্রিন বন্ধ থাকা অবস্থায় বা ফোন পকেটে থাকলেও আপনার নির্বাচিত বাস স্টপের দূরত্ব পর্যবেক্ষণ করে অ্যালার্ম বাজানোর জন্য NearBy Alert শুধুমাত্র যাত্রা চালু থাকা অবস্থায় ব্যাকগ্রাউন্ডে লোকেশন ব্যবহার করে।
  >
  > আপনার সব লোকেশন তথ্য শুধুমাত্র আপনার ফোনেই থাকে এবং কোথাও আপলোড বা শেয়ার করা হয় না।

#### Play Console Declaration Answers `[VERIFY IN CONSOLE]`
1. **App functionality requiring background location**:
   > NearBy Alert is a GPS destination wake-up alarm for bus commuters in Bangladesh. A passenger selects their destination bus stop and alert radius (10 m to 20 km), arms the alarm, locks their screen, and puts the phone in a pocket or sleeps during the ride. While a trip is armed, the app continuously checks distance to the chosen stop so a loud alarm, vibration, spoken cue, and lock-screen alert wake the passenger before they miss their stop—even when the bus changes route or mobile data is off. Background location is never accessed when no trip alarm is active.
2. **Why foreground-only location ("While in use") cannot deliver this feature**:
   > Real city and highway bus journeys last 1 to 8 hours with the screen turned off inside a pocket or while using other apps. If the OS or OEM battery saver kills or pauses the foreground location service—or if the phone restarts mid-trip—foreground-only location cannot evaluate Android Play Services backup geofences (`GeofenceManager`) or seamlessly recover distance monitoring in the background after Doze/reboot (`BootCompletedReceiver`).
3. **User-visible benefit**:
   > Prevents sleeping or distracted bus passengers from missing their stop by keeping arrival detection and backup geofencing alive over the lock screen until they tap Stop Alarm or Cancel.
4. **Demo Video URL**: `[INSERT_UNLISTED_YOUTUBE_URL]` (Record per [`docs/release/VIDEO_SCRIPTS.md`](VIDEO_SCRIPTS.md) Video 1 showing the disclosure dialog before the OS prompt, granting *Allow all the time*, locking the screen, and the alarm firing.)

---

### B. Foreground Services (`FOREGROUND_SERVICE_LOCATION` & `FOREGROUND_SERVICE_MEDIA_PLAYBACK`) `[VERIFY IN CONSOLE]`

1. **`FOREGROUND_SERVICE_LOCATION` (`TrackingForegroundService`)**:
   - **Play Console FGS Type**: **Location** (`location`)
   - **Copy-Paste Justification**:
     > Started strictly by user action when tapping "Set Destination Alarm" (or tapping a favorite via widget/shortcut/Quick Settings tile) and stopped immediately when the user taps "Cancel Tracking", "Stop Tracking" in the notification, or "I'm Awake / Stop Alarm". Displays an ongoing persistent notification showing the destination name, remaining straight-line distance, ETA, and an instant "Stop Tracking" action button while monitoring GPS updates for arrival.
   - **Demo Video**: `[INSERT_UNLISTED_YOUTUBE_URL]` (Shows persistent ongoing notification updating live distance and user cancelling via notification action per [`docs/release/VIDEO_SCRIPTS.md`](VIDEO_SCRIPTS.md) Video 2.)

2. **`FOREGROUND_SERVICE_MEDIA_PLAYBACK` (`AlarmPlaybackService`)**:
   - **Play Console FGS Type**: **Media Playback** (`mediaPlayback` — AndroidManifest service type for alarm playback loop) `[VERIFY IN CONSOLE]` whether Console requires a video declaration for `mediaPlayback` or waives it when paired with `CATEGORY_ALARM`.
   - **Copy-Paste Justification**:
     > Runs only while an arrival or Test alarm is actively ringing so `MediaPlayer` (`AudioAttributes.USAGE_ALARM`) and optional arrival Text-to-Speech remain uninterrupted while waking the user, and terminates immediately on tapping "I'm Awake / Stop Alarm" or "Snooze 1 min". Shows an urgent high-priority ongoing notification with instant Stop and Snooze buttons.

---

### C. Full-Screen Intent (`USE_FULL_SCREEN_INTENT`) `[VERIFY IN CONSOLE]`

- **Play Console Category**: **Alarm** (`NotificationCompat.CATEGORY_ALARM`, user-requested wake-up clock alarm)
- **Copy-Paste Justification**:
  > NearBy Alert's sole purpose is waking sleeping or inattentive bus passengers before they overshoot their destination stop. On a locked phone in a pocket or noisy dark bus, a passive banner notification cannot wake a sleeping commuter. When arrival is detected, `AlarmPlaybackService` fires an alarm-category notification with `setFullScreenIntent` to display `AlarmActivity` (`showWhenLocked="true"`, `turnScreenOn="true"`) over the lock screen with oversized "I'm Awake / Stop Alarm" and "Snooze 1 min" buttons.
- **Permission-Denied Graceful Fallback (Implemented in `AlarmPlaybackService.kt` & `TrackingHealthEvaluator.kt`)**:
  > On Android 14+, if the user disables `USE_FULL_SCREEN_INTENT`, active tracking shows a non-blocking warning card deep-linking to `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`; at arrival, `AlarmPlaybackService` still rings over `USAGE_ALARM`, vibrates continuously, and posts a `PRIORITY_MAX` lock-screen notification with direct Stop and Snooze buttons without crashing.

---

### D. Other Sensitive / Merged Permissions Audit (`AndroidManifest.xml`)

Inspected directly from `app/src/main/AndroidManifest.xml`, `wear/src/main/AndroidManifest.xml`, and `app/build/intermediates/merged_manifest/release/processReleaseMainManifest/AndroidManifest.xml`:

| Permission | Declared Where | Actual Code Consumer | Needed? & Play Action |
| :--- | :--- | :--- | :--- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | `:app` | `OsmMapProvider`, `CompositeGeocodingProvider`, `OkHttpSupabaseStopService`, `CommunityStopSyncWorker` | **Yes** (Standard; no special Play declaration) |
| `ACCESS_WIFI_STATE` | Merged (`osmdroid-android`) | OSMDroid tile availability checks | **Library-merged** (`[VERIFY IN CONSOLE]` — normal non-dangerous permission) |
| `ACCESS_COARSE_LOCATION`, `ACCESS_FINE_LOCATION` | `:app` | Map picker + `FusedLocationProviderClient` GPS fixes | **Yes** (`[PLAY: runtime + covered by BG Location declaration]`) |
| `ACCESS_BACKGROUND_LOCATION` | `:app` | `GeofenceManager` + background/reboot recovery | **Yes** (`[PLAY: Background Location declaration + video]`) |
| `ACTIVITY_RECOGNITION` | `:app` | Optional `ActivityRecognitionManager` (`IN_VEHICLE` / `STILL` intervals in `LocationPolicy`; falls back to GPS speed/distance if declined) | **Yes** (Optional permission with in-app rationale `onboarding_activity_disclosure_body`) |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_LOCATION`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | `:app` | `TrackingForegroundService` (`location`), `AlarmPlaybackService` (`mediaPlayback`) | **Yes** (`[PLAY: Foreground Service declarations]`) |
| `POST_NOTIFICATIONS`, `VIBRATE`, `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED` | `:app` (`WAKE_LOCK`/`VIBRATE`/`POST_NOTIFICATIONS` also in `:wear`) | Ongoing trip status, wake-up vibration waveforms, bounded wake locks (`10 min` alarm / `10 s` trigger), `BootCompletedReceiver` trip recovery | **Yes** (Core alarm reliability) |
| `USE_FULL_SCREEN_INTENT` | `:app` & `:wear` | `AlarmPlaybackService` (`AlarmActivity`), `WearOngoingNotificationHelper` (`WearMainActivity` on `ARRIVED`) | **Yes** (`[PLAY: Full-Screen Intent Alarm declaration]`) |
| `SCHEDULE_EXACT_ALARM` | `:app` | **Optional** exact 1-minute Snooze via `SnoozeScheduler` (`setAlarmClock`) with `setAndAllowWhileIdle` fallback when denied on Android 14+ | **Optional/Removable**: `USE_EXACT_ALARM` is already omitted. If Play Console flags `SCHEDULE_EXACT_ALARM` under transit/utility category (`[VERIFY IN CONSOLE]`), remove line 22 in `app/src/main/AndroidManifest.xml` — `SnoozeScheduler` cleanly falls back to `setAndAllowWhileIdle` without crashing |
| `USE_EXACT_ALARM`, `AD_ID`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `ACCESS_MOCK_LOCATION` | **Absent** | Intentionally omitted from release manifest | **Already removed / never added** |

*(Note: Wear manifest `wear/src/main/AndroidManifest.xml` declares only `VIBRATE`, `WAKE_LOCK`, `POST_NOTIFICATIONS`, and `USE_FULL_SCREEN_INTENT`, all 4 actively used.)*

---

## 4. Testing Track Plan, Tester Message & Feedback Form

### A. Promotion Pipeline (`Internal -> Closed -> Production`)
1. **Internal Testing (`1–2 days`)**:
   - Upload signed `NearBy-Alert-v1.0.0.aab` + `mapping.txt` to **Internal testing**.
   - Check Google Play Console **Pre-launch report** (no crashes/ANRs on test farm devices) and **App bundle explorer -> 16 KB alignment** (`[VERIFY IN CONSOLE]`).
   - Verify clean Play Store install link on your primary test phone.
2. **Closed Testing (`14+ days` `[VERIFY IN CONSOLE]`)**:
   - **Personal Account Rule (`[VERIFY IN CONSOLE]`)**: Personal Google Play Console accounts created on/after Nov 13, 2023 must run a Closed Test with **at least `12` opted-in testers continuously for at least `14` consecutive days** after the track is reviewed and published before **Apply for Production** unlocks (Internal testing does not count toward the 14 days).
   - Invite **15–20 testers** across Samsung, Xiaomi/Redmi, Oppo/Realme, Vivo, and Infinix/Tecno phones so even if 2–3 opt out early you stay above 12 continuously.
3. **Production Access Application (`[VERIFY IN CONSOLE]` questions after 14 days)**:
   - Explain tester recruitment (Dhaka commuters & Android peers across 5+ OEM brands), issues discovered/verified (e.g., Xiaomi/ColorOS battery toggles, small-radius GPS jitter advisories, TTS fallback messaging), and confirm closed-test vitals remained clean before applying for Production.

### B. Copy-Paste Message to Send Closed Testers

> **Subject:** Help test NearBy Alert (Bus Stop Alarm for Bangladesh) — 5 min setup + 1 ride check
>
> Hi [Name],
> I'm launching **NearBy Alert**, a free, offline Android app that wakes bus passengers before they miss their stop (even in Silent Mode or when routes detour in Dhaka). Before Google Play approves public release, I need **12+ testers** opted in on Google Play Closed Testing for **14 days**.
>
> **How to join (takes 2 minutes):**
> 1. Click this Google Play test link and tap **Become a tester**: `[INSERT_PLAY_CLOSED_TEST_OPT_IN_URL]`
> 2. Tap the **Download on Google Play** link right below it to install **NearBy Alert** and **keep it installed for at least 14 days** (Google counts continuous days).
> 3. **Do 1 quick test** (real bus ride OR at your desk using **Test Alarm** / Lockito mock GPS):
>    - Open **Quick Phone Setup** -> allow **Location ("All the time")**, **Notifications**, and **Full-Screen Alarm**.
>    - If you use **Xiaomi / Oppo / Vivo / Realme / Samsung / Infinix**, tap **Keep It Working** inside Settings and follow the 3 toggles for your phone.
>    - Pick any destination with **500 m** radius, press **Confirm**, lock your phone screen, and reply with the short feedback form below!
>
> বাংলা ভার্সন:
> অ্যাপটি বাসে ঘুমালেও গন্তব্য আসার আগে লক স্ক্রিনে অ্যালার্ম বাজিয়ে জাগিয়ে দেবে (ইন্টারনেট ছাড়াই)। অনুগ্রহ করে উপরের লিংক থেকে Play Store-এ **Become a tester** চাপুন, অ্যাপটি ইনস্টল করে অন্তত **১৪ দিন** ফোনে রাখুন এবং সেটিংসের **Test Alarm** বা একটি বাস রাইড চেক করে মতামত জানান। ধন্যবাদ!

### C. Tester Feedback Form Fields (Google Form / Issue Checklist)
1. **Phone Model & Brand** *(e.g. Redmi Note 12, Samsung A54, Oppo A78, Infinix Hot 30)* & **Android Version** (`8–15`)
2. **Test Type**: `[ ] Real bus ride  [ ] Mock GPS (Lockito/Fake GPS)  [ ] Settings "Test Alarm" only`
3. **Onboarding & Permissions**: Was *"All the time"* background location clear? Any confusing screen or skipped permission?
4. **Did you complete the in-app "Keep It Working" battery toggles for your phone brand?** `[ ] Yes  [ ] No`
5. **Screen & Sound State During Ride**: `[ ] Screen locked in pocket  [ ] Screen on  [ ] Silent / DND mode`
6. **Chosen Radius**: `[ ] 1 km  [ ] 500 m  [ ] 300 m  [ ] 100 m  [ ] Custom` — Did the alarm wake you in time (`Yes / Early / Late / Missed`)?
7. **Bangla Voice & Lock Screen**: Did Stop + Snooze appear over lock screen? Did Bangla voice play or prompt TTS install cleanly?
8. **Any crash, battery spike, or UI suggestion?** *(Open text)*

---

## 5. Staged Production Rollout & Metrics to Watch

| Stage | Rollout % | Minimum Soak Window | Promotion Criteria (`Android Vitals` & User Feedback) |
| :-: | :---: | :---: | :--- |
| **1** | **`5%`** | `48 hours` | **0** new foreground/background service crashes, ANR rate `< 0.2%`, clean FGS/alarm traces |
| **2** | **`20%`** | `72 hours` | Crash rate `< 0.5%`, no Xiaomi/Oppo/Vivo/Infinix background-kill spike in Play reviews, 7-day uninstall rate stable |
| **3** | **`50%`** | `48 hours` | Check Play Console **Android Vitals** -> *Excessive wakeups* & *Stuck partial wake locks* stay below Console bad-behavior thresholds (`[VERIFY IN CONSOLE]`) |
| **4** | **`100%`** | Ongoing | Full release live; monitor reviews & crash-free users weekly |

**Core Metrics to Watch Daily in Play Console (`Android Vitals`)**:
- **User-perceived Crash Rate** *(alert if `> 0.5%` or well below Google's `1.09%` bad-behavior threshold `[VERIFY IN CONSOLE]`)*
- **User-perceived ANR Rate** *(watch `TrackingForegroundService`, `MapProvider`, or Room calls — keep `< 0.2%`, well under Console's `0.47%` threshold `[VERIFY IN CONSOLE]`)*
- **Excessive Wakeups / Stuck Partial Wake Locks / Background Battery Drain** (`[VERIFY IN CONSOLE]`)
- **Daily Installs vs. 1-Day / 7-Day Uninstalls** & Play Store reviews mentioning missed stops or OEM battery kills

---

## 6. Google Play Reviewer Notes (`App content -> App access -> Instructions for reviewers`)

Paste directly into **App access**:

> **No login or credentials required**: Select **"All functionality is available without special access"** in App access. NearBy Alert requires zero accounts, passwords, or backend login; the entire destination-picking, GPS distance alarm, lock-screen alert, and offline map workflow works immediately out of the box (even with Wi-Fi and Mobile Data turned off once a destination is selected).
>
> **How a reviewer can verify Background Location, Foreground Service, and Full-Screen Alarm in 2 minutes inside an office (without riding a bus):**
> 1. Launch **NearBy Alert** -> verify **Quick Phone Setup** -> tap **2. Location While Screen Is Off** -> read the **Background Location Disclosure** dialog -> tap **Continue** -> grant **While using** followed by **Allow all the time**. Also grant **Notifications** and enable **Full-Screen Lock Screen Alarm** (on Android 14+).
> 2. **Quick Audio/Lock-Screen UI Verification**: Tap **Test Alarm** on Home (or Settings) and press the Power button immediately to lock the screen — `AlarmActivity` displays over the lock screen and rings via the Alarm stream with **I'm Awake / Stop Alarm** and **Snooze 1 min** buttons.
> 3. **Full Simulated-Route GPS Arrival Test (Emulator or Mock Location App)**:
>    - On Android Emulator Extended Controls (`... -> Location`) or physical device Developer Options (*Select mock location app -> Lockito / Fake GPS*):
>    - Inside NearBy Alert, tap **Set Destination**, pick or pin **Shahbagh, Dhaka** (`23.7389, 90.3958`), select **`500 m`** radius, and tap **Set Destination Alarm**.
>    - Press Android **Home**, verify the persistent notification `"Tracking to Shahbagh... • ... left"`, and **lock the screen**.
>    - Inject start coordinate `23.7561, 90.3872` (Farmgate, ~2.1 km away), then step inside the `500 m` circle with **2 consecutive fixes** (`23.7395, 90.3955`, wait 2 s, then `23.7390, 90.3958`).
>    - Confirm the full-screen alarm wakes the locked screen and tap **I'm Awake / Stop Alarm** to end tracking cleanly.
>
> **Permission Demo Videos (`[VERIFY IN CONSOLE]`)**:
> - Video 1 (`ACCESS_BACKGROUND_LOCATION`): `[INSERT_UNLISTED_YOUTUBE_URL]` *(Simulated route via Android Studio / Lockito)*
> - Video 2 (`FOREGROUND_SERVICE_LOCATION`): `[INSERT_UNLISTED_YOUTUBE_URL]`

---

## 7. Code-vs-Docs Consistency Audit Report (Verified Against Repo)

Every user-facing privacy doc, Play declaration, manifest permission, and outbound network call was cross-checked directly against Kotlin source:

| Area Checked | Previous Mismatch Found | Fix Applied |
| :--- | :--- | :--- |
| **`communityStopsEnabled` Default Toggle** | `website/privacy.html` (and live `gh-pages:privacy.html`) stated *"Off by default unless turned on"*, whereas `SettingsDataStore.kt:98` & `AppSettings.kt:50` initialize `communityStopsEnabled = true` (`OkHttpSupabaseStopService.isConfigured()` stays `false` when Supabase keys are blank). | Updated `website/privacy.html`, `docs/release/privacy-policy.html`, `docs/release/PRIVACY_POLICY.md`, `docs/PRIVACY_POLICY.md`, `docs/PRIVACY.md`, `docs/release/DATA_SAFETY.md`, and `README.md` to match real code (`true` toggle when keys are present, `0` bytes when keys blank OR toggle OFF). Also updated live `gh-pages` branch. |
| **Settings Toggle Label Name** | Several privacy docs referred to *"Enable Crowd-Sourced Bus Stops"*, whereas `strings.xml:129` displays **`Show Community Bus Stops`**. | Standardized all docs (`PRIVACY_POLICY.md`, `PRIVACY.md`, `DATA_SAFETY.md`, `website/privacy.html`, `README.md`) to **`Show Community Bus Stops`**. |
| **Disclosure Condition Check (`OnboardingScreen.kt:304`)** | Checked only `BuildConfig.SUPABASE_URL.isNotBlank()`, while `SupabaseAuthManager.isConfigured()` requires both `SUPABASE_URL` **and** `SUPABASE_ANON_KEY`. | Updated `OnboardingScreen.kt` to require both `SUPABASE_URL.isNotBlank() && SUPABASE_ANON_KEY.isNotBlank()`. |
| **OSM Map Tiles, Reverse Geocode & Optional Google Maps** | `docs/release/privacy-policy.html` omitted optional Google Maps mode, showed an older `December 11, 2026` date and legacy `(DestinationAlarm)` title; `DATA_SAFETY.md` Mode A omitted tapped-pin Nominatim `/reverse` & `Android Geocoder` details; tracking-screen map tile fetches online weren't explicitly noted. | Synced `docs/release/privacy-policy.html`, `website/privacy.html`, `PRIVACY_POLICY.md`, `PRIVACY.md`, `DATA_SAFETY.md`, and `README.md` to document exact domains (`tile.openstreetmap.org`, `nominatim.openstreetmap.org` 30-day cache, optional `GoogleMapProvider`), confirming zero continuous trip upload. |
| **Bangla Play Listing Character Caps** | `docs/release/LISTING_BN.md` title (`NearBy Alert: বাস স্টপ অ্যালার্ম`) measured **32** Unicode chars (`> 30` limit) and short description measured **85** chars (`> 80` limit). `LISTING_EN.md` title length misstated `29` instead of `28`. | Fixed in [`LISTING_BN.md`](LISTING_BN.md) (`27` chars / `73` chars) and [`LISTING_EN.md`](LISTING_EN.md) (`28` chars) and verified with Python length check. |
| **GitHub Release Notes & Checksums** | `.github/workflows/release.yml` generated per-file `.sha256` instead of `SHA256SUMS.txt` and did not parse `CHANGELOG.md` or include sideload / OEM links. | Updated `.github/workflows/release.yml` to output `NearBy-Alert-<tag>.apk/.aab`, Wear APK/AAB, `mapping.txt`, unified `SHA256SUMS.txt`, and `CHANGELOG.md` + Install Guide + `#keep-it-working` link (`website/index.html` anchor added). |

---

## 8. Release Day Checklist (Click-by-Click Execution Order)

- [ ] **Step 1 — Hardware & Captures Complete**: Real screenshots (`docs/images/01`..`08`) and demo GIF/MP4 captured; `docs/play-assets/*.svg` exported to PNG (`512x512` & `1024x500`); Play permission demo videos uploaded as **Unlisted** on YouTube.
- [ ] **Step 2 — Final Keystore Ready**: Real permanent Upload Keystore created outside the repo per [`docs/SIGNING.md`](../SIGNING.md), referenced in gitignored `keystore.properties`, and uploaded as GitHub Secrets (`ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD`).
- [ ] **Step 3 — Privacy Policy Contact Updated**: `[INSERT_SUPPORT_EMAIL]` replaced in `docs/release/PRIVACY_POLICY.md` / `privacy-policy.html` (and added to `website/privacy.html` -> `gh-pages` if sharing email publicly). Confirm `https://rahat4528.github.io/NearBy-Alert/privacy.html` loads cleanly with HTTPS.
- [ ] **Step 4 — Version Promoted to `1.0.0` & Merged to `main`**:
  - Update `versionName = "1.0.0"` (`versionCode = 2` or bump to `3` if RC AAB was already uploaded to Play) in `app/build.gradle.kts` & `wear/build.gradle.kts` and ensure `[1.0.0]` in `CHANGELOG.md` is complete.
  - Push `.github/workflows/*.yml` (`gh auth refresh -h github.com -s workflow`) so **Android CI** runs green on PR #9, then merge PR #9 -> `main`.
- [ ] **Step 5 — Run Pre-Release Gate & Push Tag `v1.0.0`**:
  - Run `./scripts/pre-release-gate.ps1 -Tag v1.0.0` (or `.sh`); proceed only on exit `0` (`READY TO TAG`).
  - Tag & push `v1.0.0` so `.github/workflows/release.yml` builds and publishes signed APK, AAB, Wear binaries, `mapping.txt`, and `SHA256SUMS.txt`.
- [ ] **Step 6 — Verify Public GitHub Release**:
  - Download `NearBy-Alert-v1.0.0.apk` and `SHA256SUMS.txt` from Releases; verify checksum (`sha256sum -c SHA256SUMS.txt --ignore-missing`), sideload onto a real phone, and update the APK SHA-256 display on `gh-pages` (`website/app.js`) if changed.
- [ ] **Step 7 — Submit Play Console Internal -> Closed Test**:
  - Upload `NearBy-Alert-v1.0.0.aab` + `mapping.txt` to **Internal testing** -> confirm Pre-launch Report & 16 KB check (`[VERIFY IN CONSOLE]`).
  - Paste Store Listing (`Section 1`), App Content (`Section 2`), Sensitive Permissions + Videos (`Section 3`), and App Access Reviewer Notes (`Section 6`).
  - Roll out **Closed Testing** with `15–20` testers for `14+ consecutive days` (`[VERIFY IN CONSOLE]`), collect Feedback Forms (`Section 4`), then apply for **Production** (`5% -> 20% -> 50% -> 100%`).

---

## 9. MY TODO (Exact Commands for You to Run)

> **PowerShell tip on Windows**: Run `.ps1` scripts via `powershell -ExecutionPolicy Bypass -File ...` if your shell reports `ExecutionPolicy = Restricted`.

1. **Authorize GitHub Actions workflow pushes & sync branch**:
   ```powershell
   gh auth refresh -h github.com -s workflow
   git push origin release-candidate
   ```
2. **Test the pre-release gate locally right now on `1.0.0-rc1`** *(requires `keystore.properties` in repo root)*:
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\pre-release-gate.ps1 -Tag v1.0.0-rc1
   ```
3. **When ready to cut the final public `v1.0.0` release** *(after merging PR #9 to `main`, completing device tests, and promoting `versionName = "1.0.0"` in `app/build.gradle.kts`, `wear/build.gradle.kts`, & `CHANGELOG.md`)*:
   ```powershell
   git checkout main
   git pull origin main

   # If an earlier draft v1.0.0 tag exists on origin from initial APK upload, remove/repoint it (or bump to v1.0.1 instead):
   git tag -d v1.0.0 2>$null
   git push origin :refs/tags/v1.0.0

   # Gate refuses to pass if clean tree / lint / tests / signed AAB+APK / signature / version mismatch fail:
   powershell -ExecutionPolicy Bypass -File .\scripts\pre-release-gate.ps1 -Tag v1.0.0

   # Only after READY TO TAG prints cleanly:
   git tag -a v1.0.0 -m "NearBy Alert v1.0.0"
   git push origin v1.0.0
   ```
   *(If you keep `v1.0.0` untouched as historical, simply bump `versionCode = 3`, `versionName = "1.0.1"` instead and run with `-Tag v1.0.1`.)*
