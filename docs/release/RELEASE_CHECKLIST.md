# Google Play & GitHub Releases Deployment Checklist — v1.0.0-rc1

---

## 1. Release Versioning & Signing (`app/build.gradle.kts` & Play App Signing)

- **Version Scheme**:
  - `versionCode`: monotonically increasing integer (`2` for `1.0.0-rc1`; increment for every internal/closed/production AAB upload).
  - `versionName`: Semantic Versioning (`1.0.0-rc1` currently).
- **R8 / Minify Verification**:
  - `release` build sets `isMinifyEnabled = true` and `isShrinkResources = true`.
  - Keep rules in `app/proguard-rules.pro` explicitly retain domain models, Room entities/DAOs, Hilt ViewModels/Dagger classes, Services/Receivers/Workers, OSMDroid, Google Maps/Places, Glance widgets, and `:shared` Wear contracts. Placeholder voice `.wav` clips live only in `app/src/debug/res/raw/` and are absent from release builds (`NoOpVoiceFallbackPlayer`).
  - Verify signed R8 output (`./gradlew assembleRelease bundleRelease --no-daemon`) produces:
    - `app/build/outputs/bundle/release/app-release.aab`
    - `app/build/outputs/apk/release/app-release.apk`
    - `app/build/outputs/mapping/release/mapping.txt` *(always upload `mapping.txt` alongside AAB to Play Console for deobfuscated ANR/crash traces)*.
- **Google Play App Signing**:
  - Let Play manage the **App Signing Key** (Play App Signing enabled) and treat your `release-keystore.jks` exclusively as the **Upload Key** stored outside Git (`keystore.properties`).
  - If building Google Maps/Supabase flavors in CI, keep `MAPS_API_KEY`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`, and upload keystore secrets strictly inside GitHub Actions Secrets (`release.yml`).

---

## 2. Pre-Launch Physical Device Checklist

Verify on **at least 3 real devices**, including **at least 1 Xiaomi / Oppo / Vivo / Realme / Infinix** ROM before moving beyond Closed Testing:

| Test Scenario | Pass Criteria | Device 1 (Stock/Samsung) | Device 2 (Xiaomi/Redmi) | Device 3 (Oppo/Vivo/Infinix) |
| :--- | :--- | :---: | :---: | :---: |
| **R8 Release Install & Smoke** | Clean install of signed R8 APK/AAB (`mapping.txt` generated); 0 crashes across Home, Map Search, Tracking, Alarm, Settings | `[ ]` | `[ ]` | `[ ]` |
| **Lock-Screen + Silent Mode** | Alarm rings loud (`USAGE_ALARM`), vibrates, speaks Bangla cue, and shows `AlarmActivity` over locked PIN/pattern screen | `[ ]` | `[ ]` | `[ ]` |
| **Doze Deep-Idle Simulation** | `adb shell dumpsys deviceidle force-idle` on active trip -> `LocationPolicy` / `GeofenceManager` / Watchdog still fire wake-up on arrival | `[ ]` | `[ ]` | `[ ]` |
| **Long Trip Endurance (2–3+ hr)** | Battery drain `%/hr` logged per `docs/BATTERY_BENCHMARK.md`; zero OS kill when OEM steps followed | `[ ]` | `[ ]` | `[ ]` |
| **Clean Uninstall -> Reinstall** | Uninstalling removes all local Room/DataStore state cleanly; fresh onboarding shows prominent Background Location disclosure BEFORE system prompt | `[ ]` | `[ ]` | `[ ]` |
| **Permission-Denied Flows** | Denying Fine Location, Background Location, Notification, Exact Alarm, `USE_FULL_SCREEN_INTENT`, or `ACTIVITY_RECOGNITION` never crashes; shows actionable fallback banner + Settings deep link | `[ ]` | `[ ]` | `[ ]` |
| **Upgrade Install (`versionCode 1 -> 2`)** | Installing higher `versionCode` over existing v1 preserves Favorites, Settings, and triggers `Room` migration cleanly without losing data | `[ ]` | `[ ]` | `[ ]` |
| **Airplane Mode Offline Proof** | Search cached stops/Dhaka hubs, arm alarm, track GPS, verify primary siren + vibration (plus offline TTS if installed, or clean skip in release if TTS missing) with Airplane Mode ON | `[ ]` | `[ ]` | `[ ]` |

---

## 3. Google Play Testing Track Plan

1. **Internal Testing Track** *(1–2 days, developer + QA phones)*:
   - Verify Play App Signing AAB upload, automated Pre-Launch Report screenshots/ANRs, 16 KB ELF page-size status (`[VERIFY IN CONSOLE]`), and clean install from Play Store URL.
2. **Closed Testing Track** *(Mandatory for personal developer accounts created on or after Nov 13, 2023)*:
   - **Rule `[VERIFY IN CONSOLE]`**: Personal accounts must invite **at least 12 opted-in testers** who remain opted in continuously for **14 consecutive days** after Closed Test approval before **Production** unlocks (Internal testing does not count).
   - **Plan to Meet Requirement**:
     - Recruit 15+ trusted commuters, friends, and Android peers (buffer > 12 in case 2–3 drop off).
     - Distribute a clear 2-step opt-in email + Test Alarm / mock-GPS guide (`docs/TESTING_CHECKLIST.md`) and track daily feedback in GitHub Issues (`field_test_report.md` template).
     - Answer Play Console Production Access questionnaire accurately describing Dhaka bus field testing, bug fixes verified in closed track, and OEM feedback incorporated.
3. **Staged Production Rollout**:
   - **Stage 1 (`5%`) — 48 hours**: Watch Android Vitals closely before expanding.
   - **Stage 2 (`20%`) — 72 hours**: Monitor across multiple OEM brands in Bangladesh.
   - **Stage 3 (`50%` → `100%`)**: Complete rollout once vitals hold cleanly.
   - **Metrics to Watch Daily**:
     - User-perceived **Crash Rate** (`< 0.5%`, ideally `0%`) & **ANR Rate** (`< 0.2%`, monitor `TrackingForegroundService` / `MapProvider` / Room main-thread hygiene).
     - **Bad behaviors / Wakeup & Excessive background battery drain** thresholds (`[VERIFY IN CONSOLE]`).
     - **1-day / 7-day Uninstall Rate** & Play reviews mentioning Xiaomi/Oppo/Vivo background kills or missed stops.

---

## 4. GitHub Releases Fallback (Signed APK + Sideload Instructions + SHA-256 Checksum)

If Google Play review is delayed—or for technical users in Bangladesh preferring direct APKs—publish a signed release via `.github/workflows/release.yml` (push tag `v1.0.0`) or manually upload `app-release.apk` + checksum:

### Generate Checksum File Before Uploading
In PowerShell:
```powershell
Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256 |
  ForEach-Object { "$($_.Hash.ToLower())  app-release.apk" } |
  Out-File -Encoding ascii app-release.apk.sha256
```
In Linux / macOS / CI:
```bash
sha256sum app/build/outputs/apk/release/app-release.apk > app-release.apk.sha256
```
Attach **`app-release.apk`**, **`app-release.apk.sha256`**, **`app-release.aab`**, and **`mapping.txt`** to the GitHub Release.

### End-User Sideload Install Instructions (Include in GitHub Release Notes)
1. Download **`app-release.apk`** and **`app-release.apk.sha256`** from the official GitHub Releases page.
2. *(Optional integrity check)* Verify the SHA-256 hash matches `app-release.apk.sha256` before installing.
3. On your Android phone, tap the downloaded `.apk`, allow **"Install unknown apps"** for your browser/Files app when prompted, and complete installation.
4. Open **NearBy Alert → Reliability Setup**, grant permissions (including **Allow all the time** for lock-screen reliability), and follow **Keep It Working** for Xiaomi / Oppo / Vivo / Realme / Samsung / Infinix devices.
5. **Security warning**: Never install APKs shared from unofficial Telegram/third-party sites whose SHA-256 hash does not match the official GitHub Release checksum.
