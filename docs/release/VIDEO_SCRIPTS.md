# Google Play Console Permission Demo Video Scripts

Play Console rejects `ACCESS_BACKGROUND_LOCATION` and `FOREGROUND_SERVICE_LOCATION` submissions unless an unlisted YouTube video demonstrates the **real in-app UI flow** on an Android device (emulator or physical phone) showing both the in-app disclosure and user-visible benefit. Record cleanly in **1080p MP4 (no copyrighted audio, <= 90 seconds per video)**. `[VERIFY IN CONSOLE]` for current duration guidance.

---

## Video 1: Background Location (`ACCESS_BACKGROUND_LOCATION`) Verification Demo (~55 seconds)

**Requirement**: Must prove (1) prominent in-app disclosure BEFORE the OS prompt, (2) user grants *Allow all the time*, (3) active trip runs with screen locked / app in background, and (4) wake-up alarm fires upon entering the stop radius.

| Time | Screen / Action to Record | Visual Proof Required by Play Reviewer |
| :--- | :--- | :--- |
| **0:00 – 0:08** | Fresh app launch (`MainActivity` → `OnboardingScreen` **Reliability Setup**). | Show app title **NearBy Alert** cleanly. |
| **0:08 – 0:20** | Tap **2. Background Location (All the time)** → pause **4 full seconds** on the **Background Location Disclosure** dialog so reviewer can read the entire disclosure (*"ONLY while a bus trip alarm is active... screen is off..."*). Tap **Continue**. | **Critical**: System prompt must NOT appear until AFTER this dialog is confirmed. |
| **0:20 – 0:28** | Grant **While using the app** (step 1) → Android App Settings opens → select **Allow all the time**. Navigate back to app showing the green checkmark on step 2. | Proves authentic runtime permission flow (`ACCESS_BACKGROUND_LOCATION`). |
| **0:28 – 0:38** | Tap **Set Destination** → pick stop (`Farmgate`), choose **`500 m`** radius → tap **Confirm Destination Alarm**. | Shows active user-initiated trip start. |
| **0:38 – 0:46** | Press Home button (push app to background), pull down notification shade showing `"Tracking to Farmgate • X km left"`, then **lock the screen** cleanly (`Power button`). | Demonstrates user-visible background indicator while locked. |
| **0:46 – 0:55** | Feed mock GPS coordinates into the `500 m` radius twice (2 consecutive fixes via Android Studio / mock GPS app). Screen turns on over lock screen (`AlarmActivity`), alarm rings & vibrates; tap **I'm Awake / Stop Alarm**. | Proves why background location directly powers the wake-up alarm while locked. |

---

## Video 2: Foreground Service (`FOREGROUND_SERVICE_LOCATION`) Verification Demo (~30 seconds)

*(Note: Play Console often accepts a single video or separate short clip for `FOREGROUND_SERVICE_LOCATION`. `[VERIFY IN CONSOLE]` whether separate URLs are requested.)*

| Time | Screen / Action to Record | Visual Proof Required by Play Reviewer |
| :--- | :--- | :--- |
| **0:00 – 0:08** | From **Home**, tap **Set Destination** → select stop and **`300 m`** radius → tap **Set Destination Alarm**. | User explicitly initiates the foreground tracking session. |
| **0:08 – 0:18** | Show **ActiveTrackingScreen** updating remaining distance in real time (`"Tracking to ... • 1.2 km left"`). Minimize app and expand notification shade to display the ongoing persistent notification with real-time distance + ETA + **Stop Tracking** action button. | Proves visible persistent foreground indicator throughout active use. |
| **0:18 – 0:30** | Tap **Stop Tracking** right in the notification (or **Cancel Tracking** in-app), showing notification disappears immediately and **HomeScreen** status returns to Idle / no tracking running. | Proves instant user termination of the foreground service. |
