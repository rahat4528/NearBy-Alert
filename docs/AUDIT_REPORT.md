# Independent Audit Report — NearBy Alert (`DestinationAlarm`)

**Audit Date:** December 11, 2026  
**Audited Branch:** `hardening-2` (commits `bb6e5b6` through `42efa86` on top of `audit-fixes`)  
**Verdict:** **READY TO RELEASE? `YES WITH CONDITIONS`** (codebase, `79` unit tests, dual Kover coverage reports, lint, ktlint, androidTest compilation, and R8 release compilation pass; physical OEM soak tests, release signing/Play Console checks, and `[MEASURE ME]` benchmarks remain open before public Play rollout).

---

## 1. Executive Summary & Audit Counts

Evaluated **30** consolidated requirements spanning core alarm mechanics, field telemetry, CI/CD, battery policy, Supabase community stops, spoken Bangla announcements, Wear OS companion, quick-access surfaces (Glance widget, QS tile, shortcuts), privacy/compliance, and portfolio documentation (`docs/AUDIT_MATRIX.md`):

| Status | Count | Scope Summary |
|---|---:|---|
| **PASS** | **18** | Pure Kotlin math (`AlarmTriggerEngine`, `BackupGeofencePolicy`, `LocationPolicy`, `StopDeduplicator`, `NumberToBanglaFormatter`, `TripControlUseCase`), offline-first Room/DataStore architecture, EN/BN string parity (`244`/`244`), privacy/secret hygiene, and post-fix UI/service hardening |
| **PARTIAL** | **10** | Features built & verified via unit tests/lint/builds, with pending runtime/hardware verification (real locked-screen OEM tracking, hardware Doze/reboot soak, `MockLocationTripTest` live emulator/device run, placeholder `res/raw` voices awaiting studio recording, Wear emulator/hardware tests, live Supabase SQL deploy, QS tile / widget real-device verification, Play Console `[VERIFY IN CONSOLE]` assets) |
| **UNVERIFIED** | **2** | Python `tools/test_report.py` (`matplotlib` missing in local Windows Python env; configured in CI) and `docs/BATTERY_BENCHMARK.md` hardware measurements (`[MEASURE ME]`) |
| **FAIL / NOT IMPLEMENTED** | **0** | All discovered FAIL/PARTIAL code, manifest, R8, small-radius geofence, placeholder voice release-gating, coverage, CI, accessibility, and documentation gaps resolved on `audit-fixes` and `hardening-2` |

---

## 2. Live Verification Results (Post-Fix Run on `hardening-2`)

Executed cleanly after all code and documentation edits (`3421747`):

```text
> .\gradlew.bat ktlintCheck lintDebug testDebugUnitTest koverLog koverXmlReport koverCoreLogicReport :app:compileDebugAndroidTestKotlin assembleDebug assembleRelease --no-daemon
BUILD SUCCESSFUL in 6m 58s
343 actionable tasks: 40 executed, 303 up-to-date
```

- **Code Formatting (`ktlintCheck`)**: **PASS** across `:app`, `:shared`, `:wear` (`0` violations).
- **Android Lint (`lintDebug` & `lintVitalRelease`)**: **PASS** (`0` errors across `:app`, `:shared`, `:wear`).
- **JVM Unit Tests (`testDebugUnitTest` & `testReleaseUnitTest`)**: **79 tests, 0 failures, 0 errors, 0 skipped**:
  - `:app` (**74 tests** across 21 test classes): `AlarmTriggerEngineTest` (`5`), `BackupGeofencePolicyTest` (`3`), `LocationPolicyTest` (`3`), `SimulatedPolicyCsvReplayTest` (`1`), `AdaptiveLocationPolicyTest` (`3`), `SimulatedBusTripIntegrationTest` (`1`), `DistanceCalculatorTest` (`8`), `EtaCalculatorTest` (`3`), `AlarmEscalationPolicyTest` (`4`), `TrackingHealthEvaluatorTest` (`5`), `OemReliabilityGuideTest` (`2`), `TripExportFormatterTest` (`4`), `StopDeduplicatorTest` (`4`), `StopSyncPlannerTest` (`4`), `StopRepositoryOfflineFallbackTest` (`3`), `NumberToBanglaFormatterTest` (`4`), `VoiceAnnouncementSchedulerTest` (`3`), `TripControlUseCaseTest` (`4`), `GlanceWidgetStateMapperTest` (`3`), `WearBridgeTest` (`4`), `DestinationPickerViewModelTest` (`3`).
  - `:shared` (**5 tests** across 2 classes): `WearProtocolCodecTest` (`3`), `WearEventDeduplicatorTest` (`2`).
  - `:wear`: `NO-SOURCE` (Wear UI/Service/Haptics have 0 JVM unit tests).
- **Kover Coverage (`:app`, `koverXmlReport` + `koverCoreLogicReport`)**:
  - **Overall `:app`** *(all non-generated classes)*: **`20.6%` line** (`1743/8475`), **`18.6%` branch** (`514/2757`)
  - **Core Logic Packages** *(trigger, policy, distance, formatters)*: **`93.7%` line** (`725/774`), **`85.4%` branch** (`276/323`) — `domain/tracking` `93.0%` (`397/427`), `domain/util` `95.7%` (`45/47`), `domain/voice` `96.3%` (`154/160`), `domain/recorder` `92.1%` (`129/140`).
- **Android Instrumented Test Compile (`:app:compileDebugAndroidTestKotlin`)**: **PASS** (`MockLocationTripTest.kt` + `androidTest/AndroidManifest.xml`); **not executed locally** (no device/emulator in sandbox).
- **Debug & Release Builds (`assembleDebug`, `assembleRelease`)**: **PASS** with R8 minification & resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`); note `app-release-unsigned.apk` is produced when local `keystore.properties` is absent.
- **EN/BN String Parity Check**: `EN=244, BN=244` (`0` missing, `0` extra).
- **Secret Scan (`git ls-files`, `git log --all -S`)**: Zero committed keystores, `.env`, `AIza...`, `MAPS_API_KEY`, or `SUPABASE_ANON_KEY`.
- **Python Report Suite (`python -m unittest tools.test_report -v`)**: **ERROR in sandbox** (`ModuleNotFoundError: No module named 'matplotlib'`).

---

## 3. Core Offline, Locked-Screen & Feature-Isolation Proof

Traced end-to-end from GPS callback to ringing wake-up alarm:

1. **Zero Network / Backend Dependency**: `TrackingForegroundService.handleLocationUpdate` (`TrackingForegroundService.kt:396-644`) receives Play Services `FusedLocationProviderClient` GPS updates on a dedicated `HandlerThread` (`L129,385-386`), computes distance via `AlarmTriggerEngine.evaluate` -> `DistanceCalculator.haversineDistanceMeters` (`AlarmTriggerEngine.kt:115`), updates local Room/Flow state, and invokes `ProductionAlarmDispatcher.dispatchFinalAlarm` (`L621`). Neither `TrackingForegroundService` nor `AlarmPlaybackService` injects or awaits `StopRepository`, `OkHttpSupabaseStopService`, or `CompositeGeocodingProvider`.
2. **Locked Screen & Silent/DND Audibility**: `AlarmPlaybackService` (`AlarmPlaybackService.kt:163-666`) starts with `FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK` (`L553-558`), acquires a bounded wake lock (`L502-512`), boosts `AudioManager.STREAM_ALARM` if below configured level (`L423-443`), plays tone loops with `AudioAttributes.USAGE_ALARM` (`L487-491`), vibrates with `VibrationAttributes.USAGE_ALARM` (`L388-393`), sets `setBypassDnd(true)` on the notification channel (`L661`), and launches `AlarmActivity` (`showWhenLocked="true"`, `turnScreenOn="true"`, `FLAG_KEEP_SCREEN_ON`, `AlarmActivity.kt:123-135`).
3. **Resilience With Optional Features Disabled / Absent**:
   - **Field Trip Recorder OFF / Release Build**: Release source set binds `NoOpTripRecorder` (`0` Room DB overhead, `0` logging).
   - **Activity Recognition Denied**: `ActivityRecognitionManager` leaves `detectedActivity = UNKNOWN`, and `LocationPolicy` (`LocationPolicy.kt:175-196`) operates using speed + distance + accuracy alone.
   - **Community Stop Database OFF / No Internet**: `StopRepositoryImpl` returns `emptyList()` / `Community stops disabled` immediately (`StopRepositoryImpl.kt:50,75`), `CommunityStopSyncWorker` is cancelled, and `0 bytes` leave the device.
   - **Bangla TTS Missing / Voice OFF**: If `voiceEnabled == false`, speech is skipped (`AlarmPlaybackService.kt:215`). When TTS is missing/errors in release (`!BuildConfig.DEBUG`), `AlarmVoicePlayer` finishes cleanly without playing placeholder `.wav` clips (`717fede`), keeping the looping siren + vibration completely uninterrupted.
   - **Watch Absent / Disabled / Disconnected**: `PlayServicesWearBridge` dispatches asynchronously with ~2.8s backoff on IO dispatcher and silently no-ops when `wearWatchAlertEnabled == false` or `CapabilityClient` finds no connected watch (`PlayServicesWearBridge.kt:153-155`).
   - **Widget / Quick Settings Tile / Shortcuts Unused**: `TrackingForegroundService` calls `quickAccessSyncGateway.refreshQuickAccessSurfaces()` asynchronously throttled at `30_000L` ms (`L550-553`) inside `runCatching`, never blocking alarm dispatch.

---

## 4. Top 5 Risks Ranked by Likelihood of Causing a Missed Alarm

| Rank | Risk | Impact & Root Cause | Current Mitigation & Residual Exposure |
|---:|---|---|---|
| **1** | **Aggressive OEM Background Killers (`MIUI/HyperOS`, `ColorOS`, `Funtouch`, `XOS`)** | Xiaomi/Oppo/Vivo/Infinix devices routinely kill foreground services or suppress alarm launches when AutoStart / Unrestricted Battery / Display pop-up in background are off, even with `START_STICKY`. | Onboarding guides users to battery settings + `OemHelpScreen` checklist + `TrackingWatchdogWorker` + `GeofenceManager` backup + honest `"TRACKING STOPPED"` notifications/home card. **Residual**: Hardware behavior cannot be tested in JVM; must verify on real phones. |
| **2** | **Weak Indoor / Concrete-Bus / Tunnel GPS Fix Loss** | `AlarmTriggerEngine` drops fixes with `accuracyMeters > 100f` (`L106,213`) to defeat false cell-tower jumps, and requires 2 consecutive valid in-radius fixes. Deep inside metal bus cabins or tunnels, 2 valid `<100 m` fixes may arrive late or never. | `TrackingHealthEvaluator` raises `NO_GPS_FIX_TOO_LONG` after `2 min`; `LocationPolicy` enters `STALE_RECOVERY` (`2 s` high accuracy); backup geofence acts as coarse safety net. **Residual**: Physics limitation documented in `TESTING.md` & safety disclaimer. |
| **3** | **Geofence Backup Floor (`150 m`) vs. `100 m` / Small (`<100 m`) Radii** | `GeofenceManager.kt` registers Play Services geofences at `max(selected, 150 m)`. Radii `< 100 m` (`BOOST_TRACKING_AND_APPROACHING`) never fire early final alarms via geofence (`bb6e5b6`); radii `>= 100 m` retain backup final-alarm firing (`FINAL_ALARM_BACKUP`), which for `100 m` could fire up to `150 m` if Play Services triggers early. | `< 100 m` relies cleanly on boosted `1.5 s` GPS polling + non-blocking picker notice (`bb6e5b6`); `>= 100 m` backup behavior preserved unchanged. |
| **4** | **Full-Screen Intent (`USE_FULL_SCREEN_INTENT`) Revoked on Android 14+** | If user/OEM disables Full-Screen Intent permission, Android shows a heads-up notification instead of auto-launching `AlarmActivity` over lock screen. | `AlarmPlaybackService` still plays loud `USAGE_ALARM` audio + vibration + `PRIORITY_MAX` public notification (`L576-633`); Onboarding checks and links to `ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT`. |
| **5** | **Placeholder `res/raw/voice_*.wav` Clips & Untested Physical Audio/Bluetooth Routing** | Missing `bn-BD` offline TTS now skips cleanly in release (`!BuildConfig.DEBUG`), so no fake audio chimes play; Bluetooth A2DP vs speaker routing and GSM call interruption remain unverified on physical OEM hardware. | Loud `USAGE_ALARM` siren + escalating vibration remain unaffected as primary wake layer (`docs/VOICE_ASSETS.md`). |

---

## 5. Fixes Applied on Branch `audit-fixes`

Each safe bug/gap uncovered during the audit was fixed in its own isolated commit:

1. `1c03933` — **`AlarmPlaybackService.kt`**: Eliminated race condition in `stopAlarmAndClearTrip()` where `serviceScope.launch { clearActiveAlarm() }` raced synchronous `stopSelf()` -> `onDestroy()` cancellation. Now delegates through `TripControlUseCase.cancelTrip()` under `withContext(NonCancellable)` before `stopSelf()`, guaranteeing Room cleanup, geofence removal, watchdog cancellation, and Glance/Tile sync completion.
2. `fc84254` — **`WearPhoneListenerService.kt`**: Routed non-ringing remote **Stop** commands from the Wear OS app through `TripControlUseCase.cancelTrip()` instead of only calling `TrackingSessionManager.stopTrackingService()`, preventing orphaned Room/geofence/watchdog/widget state.
3. `6a66cc1` — **`AndroidManifest.xml` & `BootCompletedReceiver.kt`**: Removed `LOCKED_BOOT_COMPLETED` (declared without `directBootAware`) because `WatchdogRecoveryHelper` opens Credential-Encrypted Room/DataStore, preventing pre-unlock `IllegalStateException` crashes.
4. `6d300e3` — **`app/proguard-rules.pro`**: Added explicit R8 keep rules for `androidx.glance.appwidget.action.ActionCallback`, `GlanceAppWidget`, `com.destinationalarm.app.quickaccess.**`, and `com.destinationalarm.shared.wear.**`.
5. `ae2755e` — **Accessibility & Localization (`HomeScreen.kt`, `DestinationPickerScreen.kt`, `OnboardingScreen.kt`, `TrackingForegroundService.kt`, `AlarmPlaybackService.kt`, `ProductionAlarmDispatcher.kt`, `TrackingWatchdogWorker.kt`, `strings.xml`, `values-bn/strings.xml`)**: Enlarged favorite card remove button from `28.dp` to `48.dp`, added TalkBack label `cd_permission_granted`, and moved hardcoded picker/notification literals to localized EN+BN strings (`243`/`243`).
6. `f546eec` — **CI/CD & Docs Honesty (`.github/workflows/ci.yml`, `README.md`, `docs/*.md`)**: Added `audit-fixes` & `docs/**` to CI `push.branches`, corrected `KEYSTORE_PASSWORD`/`KEY_ALIAS`/`KEY_PASSWORD` secret names in `docs/RELEASE_CHECKLIST.md`, corrected Gradle wrapper version `8.11.1` -> `9.7.1` in `docs/SETUP_AND_RELEASE.md`, updated module layout & stale counts, marked battery numbers `[MEASURE ME]` in `docs/TESTING_CHECKLIST.md`, and aligned `docs/PRIVACY_POLICY.md` with `docs/release/PRIVACY_POLICY.md`.

### Additional Hardening Applied on Branch `hardening-2`

1. `bb6e5b6` — **Small-Radius Geofence Safety (`< 100 m`)**: Added `BackupGeofencePolicy` (`max(selected, 150 m)`), boosted `TrackingForegroundService` (`ACTION_BOOST_HIGH_ACCURACY` / `EXTRA_FORCE_HIGH_ACCURACY`) + approaching warning without premature final alarm for `< 100 m`, preserved `>= 100 m` behavior unchanged, added 3 unit tests (`BackupGeofencePolicyTest`), and surfaced non-blocking `< 100 m` EN/BN accuracy notice in `DestinationPickerScreen`.
2. `f4786d1` — **End-to-End `MockLocationTripTest`**: Upgraded `app/src/androidTest/` (`AndroidManifest.xml` + `MockLocationTripTest.kt`) to drive real `TrackingForegroundService` via `FusedLocationProviderClient` mock locations and verify mid-trip service kill recovery via `WatchdogRecoveryHelper`, plus documented emulator and physical phone commands in `docs/TESTING_CHECKLIST.md`.
3. `f8007fe` & `3421747` — **Dual Kover Coverage & Core-Logic Tests**: Added `koverCoreLogicReport` in `app/build.gradle.kts` reporting both Overall `:app` (`20.6%` line) and Core Logic Packages (`93.7%` line) without inflating exclusions, plus expanded tests in `DistanceCalculatorTest`, `EtaCalculatorTest`, `NumberToBanglaFormatterTest`, and `TripExportFormatterTest`.
4. `717fede` — **Placeholder Voice Release Gate**: Disabled `res/raw/voice_*.wav` placeholder playback in release (`!BuildConfig.DEBUG`) in `AlarmVoicePlayer.kt`.
5. `42efa86` — **Documentation & Listing Honesty Sync**: Removed release offline-raw-audio claims from `LISTING_EN.md`/`LISTING_BN.md`/`RELEASE_CHECKLIST.md`/`README.md`/`CASE_STUDY.md`/`PORTFOLIO_COPY.md`/`INTERVIEW_PREP.md`, exposed dual coverage metrics in `README.md`, added `BackupGeofencePolicy` ADR #20 in `DECISIONS.md`, and updated CI workflows.

---

## 6. Remaining Manual Real-Phone Test Checklist

Before shipping to production or tagging `v1.0.0`, execute on at least **3 physical phones** (including a **Xiaomi MIUI/HyperOS** or **Oppo/Vivo/Infinix** device, an **Android 14/15** device, and optionally a paired **Wear OS** watch/emulator):

1. **Core Offline + Locked-Screen Ride (`Airplane Mode ON`, `GPS ON`, `Screen Off`)**:
   - Pick a stop (`500 m` and `100 m`), arm alarm, enable **Airplane Mode**, turn **Mobile Data & Wi-Fi OFF**, switch ringer to **Silent / DND**, lock screen, put in pocket.
   - Verify: `AlarmActivity` wakes lock screen over PIN, `USAGE_ALARM` sound ramps and escalates at `60 s`, vibration repeats strongly, **I'm Awake / Stop Alarm** clears tracking + widget/tile/notification cleanly, **Snooze 1 min** re-rings after `60 s`.
2. **Permissive & Denied Flows (`Settings -> App Permissions`)**:
   - Deny `ACCESS_FINE_LOCATION` -> verify onboarding/widget/tile never crash and route cleanly.
   - Revoke `USE_FULL_SCREEN_INTENT` (Android 14+) -> verify `FULL_SCREEN_INTENT_MISSING` banner deep-links to settings and `PRIORITY_MAX` notification still rings loudly.
   - Decline `ACTIVITY_RECOGNITION` -> verify GPS duty cycling still falls back smoothly.
3. **OEM Kill / Process Death / Reboot Survival**:
   - Swipe app from Recents while tracking (Xiaomi/Oppo/Samsung) -> verify Geofence (`GeofenceBroadcastReceiver`) or 5-min/15-min Watchdog recovers or posts `"Tap to resume your trip"` and Glance widget reconciles after crash (`adb shell am force-stop com.destinationalarm.app`).
   - Reboot mid-trip -> unlock phone -> verify `BOOT_COMPLETED` restores tracking or posts recovery prompt.
4. **Bangla Voice & Call Interruption (`docs/VOICE_ASSETS.md`)**:
   - Replace placeholder `app/src/main/res/raw/voice_*.wav` with native recordings; test on device with `bn-BD` voice missing, headphones connected, and active GSM/WhatsApp call interrupting ring.
5. **Quick Access Surfaces (`docs/QUICK_ACCESS_TESTING.md`) & Wear OS (`docs/WEAR_TESTING.md`)**:
   - Verify Medium & Small Glance widgets (light/dark, EN/বাংলা), QS tile add flow (`API 33+`), QS tile locked cancellation (`unlockAndRun`), and top-3 launcher shortcuts.
6. **Hardware Measurements (`[MEASURE ME]`) & Python Report Tool**:
   - Run 3+3 fixed vs. adaptive battery benchmarks via `adb shell dumpsys batterystats` (`docs/BATTERY_BENCHMARK.md`), export field CSV + run `python -m unittest tools.test_report -v` in a Python env with `tools/requirements.txt` installed, and fill all `[MEASURE ME]` tables.

---

## 7. Ready to Release? Verdict & Exact Conditions

**Verdict: `YES WITH CONDITIONS`**

The codebase builds cleanly in release mode (`assembleRelease` w/ R8), passes all `ktlint`, Android Lint, `79` JVM unit tests (`93.7%` Kover core-logic line coverage), and `compileDebugAndroidTestKotlin`, preserves strict privacy/offline guarantees, and fixes all unsafe lifecycle, small-radius geofence, placeholder voice, accessibility, and documentation gaps found during audit. **Do NOT tag a public Play Store `v1.0.0` release until all conditions below are satisfied:**

1. **Physical Device Sign-Off**: Complete the core offline locked-screen ride, Doze test, swipe-from-recents survival, and `[MEASURE ME]` battery & field-ride logs on physical Android 12–15 OEM phones.
2. **Release Signing & Secret Setup**: Generate your real upload `.jks` keystore (`keystore.properties` locally or `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` in GitHub Secrets).
3. **Voice Asset Replacement**: Replace synthesized placeholder tones in `app/src/main/res/raw/` with native Bangla recordings (or document if TTS-only).
4. **Play Console Pre-Launch Items (`[VERIFY IN CONSOLE]`)**:
   - Replace `[INSERT_SUPPORT_EMAIL]` in `docs/release/PRIVACY_POLICY.md` & `privacy-policy.html` and host privacy policy at a public HTTPS URL.
   - Capture all **8 real screenshots** (`SCREENSHOT_PLAN.md`) and record **Location / FGS / FSI demo videos** (`VIDEO_SCRIPTS.md`); replace placeholders in `README.md`.
   - Confirm Play Console Data Safety, Background Location declaration, FSI Alarm category, 16 KB ELF alignment check in App Bundle Explorer, and closed testing requirements (if personal developer account).
5. **Merge `audit-fixes` -> `main`**: Merge the verified `audit-fixes` branch cleanly (and deploy `supabase/migrations/` if shipping Community Bus Stops enabled).
