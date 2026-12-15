# Final Release Candidate Report — NearBy Alert (`v1.0.0-rc1`)

- **Branch:** `release-candidate` (`versionCode = 2`, `versionName = "1.0.0-rc1"`, `applicationId = "com.destinationalarm.app"`)
- **Report Date:** December 15, 2026
- **Verdict:** **Ready for public Play Store release? `YES WITH CONDITIONS` (NO until real-device checks, Play Console verification, and your production upload keystore are supplied)** — Ready now as an **internal / closed-testing Release Candidate (`v1.0.0-rc1`)**.

---

## 1. Audit Totals (`30` Requirements in `docs/AUDIT_MATRIX.md`)

| Status | Count | Summary |
|---|---:|---|
| **PASS** | **18** | Core pure-Kotlin math/safety/voice/dedup/use-case engines (`93.7%` Kover core-logic line coverage), offline-first Room/DataStore schema, `<= 5 s` optional alarm ramp, `< 100 m` geofence floor & UI notice, `0` placeholder `.wav` files in release APK, EN/BN parity (`272`/`272`), manifest audit, secret hygiene, `ktlint`, Android Lint, and R8 builds (`:app` + `:wear`) |
| **PARTIAL** | **10** | Implemented & statically/JVM-verified components awaiting real Android hardware execution (`TrackingForegroundService` screen-off pocket test, 6-OEM Doze/kill/reboot soak, `MockLocationTripTest` on device/emulator, voice BT/call/no-TTS hardware checks, Wear paired latency, live Supabase deploy, QS tile/Glance widget launcher verification, Play Console `[VERIFY IN CONSOLE]` assets, and GitHub Actions workflow push pending `workflow` OAuth scope) |
| **UNVERIFIED** | **2** | Python `tools/test_report.py` locally (`matplotlib` missing in host Python env) and hardware battery drain `%/hr` benchmarks (`[MEASURE ME]` / `Not yet measured`) |
| **FAIL** | **0** | All discovered build, lifecycle, R8, geofence-floor, ramp-duration, placeholder-audio, accessibility, and documentation honesty gaps resolved |

---

## 2. Verified Gate Outputs (Executed on `release-candidate`)

- **Gradle Verification (`.\gradlew.bat ktlintCheck lintDebug testDebugUnitTest :shared:testDebugUnitTest koverXmlReport koverCoreLogicReport :app:compileDebugAndroidTestKotlin assembleDebug assembleRelease :wear:assembleRelease --no-daemon`):** `BUILD SUCCESSFUL` (`342` tasks).
- **JVM Unit Tests:** **`81` tests passing** (`76` in `:app`, `5` in `:shared`; `0` skipped, `0` failures, `0` errors).
- **Kover Coverage (`:app`):**
  - **Overall `:app`** *(all non-generated classes)*: **`20.6%` line** (`1778/8638`), **`18.8%` branch** (`514/2727`).
  - **Core Logic Packages** (`domain/tracking`, `domain/util`, `domain/voice`, `domain/recorder`): **`93.7%` line** (`725/774`), **`85.4%` branch** (`276/323`).
- **Release Artifact (`app/build/outputs/apk/release/app-release.apk`):** `4,930,146` bytes (`4.7 MB`), **`0` `.wav` placeholder entries** in `res/raw/`, R8 minified (`isMinifyEnabled = true`, `isShrinkResources = true`), signed via gitignored `keystore.properties`.
- **Merged Release Manifest Permissions (`15` app-declared + `2` library-merged):** Every permission verified against active code; `AD_ID`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`, `USE_EXACT_ALARM`, and `ACCESS_MOCK_LOCATION` confirmed absent from release APK.

---

## 3. Remaining Risks Ranked by Likelihood of Causing a Missed Alarm

| Rank | Risk | Why It Matters | Existing Mitigation & Required Validation |
|---:|---|---|---|
| **1** | **Aggressive OEM Background Killers (Xiaomi MIUI/HyperOS, Oppo ColorOS, Vivo Funtouch, Infinix XOS)** | Stock ROMs can freeze or kill foreground services and block background lock-screen starts after 10–30 minutes if AutoStart / Unrestricted Battery / Pop-up-in-background remain off. | Multi-layer Watchdog (`5 min` Alarm + `15 min` WorkManager) + Play Services Geofence + 6-brand `OemHelpScreen` + honest `ALARM PAUSED` / `"Tap to resume"` alerts. **Must run physical OEM soak rides (`docs/MY_TODO.md`).** |
| **2** | **Indoor / Metal-Roof Bus / Tunnel GPS Loss (`accuracy > 100 m`)** | `AlarmTriggerEngine` drops fixes with `accuracy > 100 m` and requires 2 consecutive valid in-radius fixes; deep inside metal cabins or long flyovers/tunnels, valid fixes can stall. | `LocationPolicy` switches to `STALE_RECOVERY` (`2 s` high accuracy), `TrackingHealthEvaluator` warns after `2 min` without a fix, and `GeofenceManager` holds coarse backup (`>= 150 m`). Physics limitation documented in safety disclaimer. |
| **3** | **Full-Screen Intent Permission Revoked on Android 14+** | Users or OEM policies revoking `USE_FULL_SCREEN_INTENT` prevent `AlarmActivity` from auto-waking over the lock screen. | `AlarmPlaybackService` still rings on `USAGE_ALARM`, vibrates, and posts a `PRIORITY_MAX` lock-screen notification; health banner links straight to system FSI settings. |
| **4** | **Play Services Geofence Floor (`150 m`) on `100 m` Stops** | Radii `< 100 m` boost tracking without prematurely firing the alarm (`BackupGeofencePolicy`), whereas `100 m` stops keep `FINAL_ALARM_BACKUP` registered at `150 m` (can fire up to 50 m early if coarse geofence triggers before live GPS). | Intended extra safety margin (`>= 100 m` preserved unchanged per task scope); validate in field rides whether `100 m` geofence fires slightly early. |
| **5** | **Unverified Hardware Audio Routing (Bluetooth Headphones / GSM Calls / Missing Bangla TTS)** | In release builds without downloaded `bn-BD` voice data, `NoOpVoiceFallbackPlayer` skips spoken audio silently; Bluetooth SCO/A2DP vs speaker routing and active call interruptions remain untested on physical phones. | Primary `USAGE_ALARM` loop + strong vibration remain unaffected regardless of TTS state (`docs/VOICE_ASSETS.md`). |

---

## 4. Blocking Conditions Before Public Google Play Launch
1. Execute **`docs/MY_TODO.md`** physical-phone tests (offline locked-screen rides on at least 3 OEM devices including Xiaomi/Oppo/Vivo/Infinix, Doze/reboot tests, `MockLocationTripTest`, Quick Access widget/tile, Wear pairing if shipping `:wear`, and `dumpsys batterystats` measurements).
2. Replace temporary local keystore with your permanent **Google Play Upload Keystore** (`keystore.properties`), replace `[INSERT_SUPPORT_EMAIL]` in privacy docs, and deploy live privacy URL (`https://rahat4528.github.io/NearBy-Alert/privacy.html` already hosted via `gh-pages`).
3. Capture 8 real screenshots + demo GIF for `docs/images/` (`docs/CAPTURE_GUIDE.md`, `docs/DEMO_SHOTLIST.md`), export `docs/play-assets/*.svg` PNGs, and record Play Console justification videos (`ACCESS_BACKGROUND_LOCATION`, `FOREGROUND_SERVICE_LOCATION`).
4. Authorize `gh auth refresh -h github.com -s workflow` and push `.github/workflows/` so GitHub Actions CI runs green on PR #8 & `main`.
