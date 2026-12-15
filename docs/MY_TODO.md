# Human Verification & Launch Checklist (`MY_TODO.md`)

Everything automated (code, unit tests, R8 build checks, documentation honesty sync, website hosting, and placeholder separation) is done. Only items requiring physical Android hardware, your personal credentials, visual media, or Google Play Console browser access remain below.

---

## 1. Authorize GitHub Actions CI (2 Minutes)
Because GitHub OAuth requires the `workflow` scope to push `.github/workflows/*.yml`:
1. In your terminal:
   ```powershell
   gh auth refresh -h github.com -s workflow
   git checkout release-candidate
   git checkout hardening-2 -- .github/workflows/ci.yml .github/workflows/release.yml
   git commit -m "ci: enable GitHub Actions CI and tag release workflows"
   git push origin release-candidate
   ```
2. Wait for **Android CI** to go green on Pull Request **#8** (`repo-polish` / `release-candidate` -> `main`), then merge to `main`.

---

## 2. Supply Your Permanent Release Upload Keystore
*(Never commit `.jks` or `keystore.properties` — both are gitignored.)*
1. Generate or copy your permanent upload `.jks` outside the repo backup directory (see [`docs/SETUP_AND_RELEASE.md`](SETUP_AND_RELEASE.md)):
   ```powershell
   keytool -genkeypair -v -keystore release-keystore.jks -storetype PKCS12 -alias nearby_alert_upload -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Update `keystore.properties` (from [`keystore.properties.example`](../keystore.properties.example)) with your real `storeFile`, `storePassword`, `keyAlias`, and `keyPassword`.
3. Build signed AAB & APK + SHA-256:
   ```powershell
   .\gradlew.bat bundleRelease assembleRelease --no-daemon
   Get-FileHash app\build\outputs\apk\release\app-release.apk -Algorithm SHA256
   ```
4. If using GitHub tag releases (`release.yml`), add secrets in **GitHub -> Settings -> Secrets and variables -> Actions**:
   `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (and optional `MAPS_API_KEY`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`).

---

## 3. Physical Android Device Testing (3+ Phones Recommended, Including Xiaomi / Oppo / Vivo / Infinix)
1. **Run Automated Instrumented E2E Tests (`MockLocationTripTest`):**
   ```powershell
   .\gradlew.bat installDebug installDebugAndroidTest --no-daemon
   adb shell appops set com.destinationalarm.app android:mock_location allow
   .\gradlew.bat connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.destinationalarm.app.MockLocationTripTest --no-daemon
   adb shell appops set com.destinationalarm.app android:mock_location default
   ```
2. **Offline Locked-Screen Bus Ride (Airplane Mode + Silent Mode):**
   - Pick a stop (`500 m` and `100 m`), turn Airplane Mode ON + Ringer on Silent/DND, lock screen with PIN, put phone in pocket.
   - Confirm: alarm breaks through lock screen, `<= 5 s` gradual ramp (if toggled ON) & instant start (if toggled OFF), `60 s` full escalation, `Snooze 1 min`, and clean cancellation via `I'm Awake / Stop Alarm`.
3. **OEM Kill, Doze & Reboot Checks (`docs/TESTING_CHECKLIST.md`):**
   - Swipe app from Recents and reboot mid-trip; verify Watchdog / Boot recovery notification `"Tap to resume your trip"` and Room favorite persistence across upgrade (`versionCode 1 -> 2`).
4. **Voice, Bluetooth & Call Checks (`docs/VOICE_ASSETS.md`):**
   - Test with `bn-BD` TTS installed vs missing, Bluetooth headphones connected, and an active phone call ringing the alarm. *(Optionally record native `.wav` files for the 4 phrases in `docs/VOICE_ASSETS.md` and move them into `app/src/main/res/raw/`.)*
5. **Quick Access & Optional Features:**
   - Test Small/Medium Home Widget (Light/Dark, EN/বাংলা), Quick Settings Tile (`unlockAndRun` when locked), Top-3 app shortcuts (`docs/QUICK_ACCESS_TESTING.md`), and Wear OS pairing + 10 latency trials if shipping `:wear` (`docs/WEAR_TESTING.md`).

---

## 4. Fill `[MEASURE ME]` Telemetry & Battery Benchmarks
1. Install Python dependencies once and verify the report test suite:
   ```powershell
   pip install -r tools\requirements.txt
   python -m unittest discover -s tools -p "test_*.py" -v
   ```
2. Run **3 fixed vs. 3 adaptive** screen-off runs (`>= 60 min` each) via `adb shell dumpsys batterystats --reset` & `adb shell dumpsys batterystats --charged com.destinationalarm.app` (`docs/BATTERY_BENCHMARK.md`).
3. Record real Dhaka rides with debug **Trip Recorder**, export CSV, run `python tools/report.py <trip.csv>`, and replace **Not yet measured** / `[MEASURE ME]` in `README.md`, `TESTING.md`, `docs/BATTERY_BENCHMARK.md`, and `docs/FIELD_TEST_PROTOCOL.md`.

---

## 5. Capture Real Screenshots, Demo GIF & Review Videos
1. Follow [`docs/release/SCREENSHOT_PLAN.md`](release/SCREENSHOT_PLAN.md) to replace all placeholder PNGs in [`images/`](../images/README.md), and [`docs/DEMO_SCRIPT.md`](DEMO_SCRIPT.md) to replace `images/demo.gif`.
2. Record Unlisted YouTube demo videos per [`docs/release/VIDEO_SCRIPTS.md`](release/VIDEO_SCRIPTS.md) for Google Play review (`ACCESS_BACKGROUND_LOCATION` disclosure + locked-screen ring + `FOREGROUND_SERVICE_LOCATION` ongoing notification).

---

## 6. Google Play Console & Final GitHub Checks
1. Update `[INSERT_SUPPORT_EMAIL]` inside [`docs/release/PRIVACY_POLICY.md`](release/PRIVACY_POLICY.md) and [`docs/release/privacy-policy.html`](release/privacy-policy.html), and paste [`https://rahat4528.github.io/NearBy-Alert/privacy.html`](https://rahat4528.github.io/NearBy-Alert/privacy.html) into Play Console -> Privacy Policy URL.
2. Complete Play Console forms using [`docs/release/POLICY_DECLARATIONS.md`](release/POLICY_DECLARATIONS.md), [`docs/release/DATA_SAFETY.md`](release/DATA_SAFETY.md) (Mode A offline vs. Mode B Supabase), [`docs/release/LISTING_EN.md`](release/LISTING_EN.md), and [`docs/release/LISTING_BN.md`](release/LISTING_BN.md) (verify all `[VERIFY IN CONSOLE]` items including `targetSdk` timeline, 16 KB ELF status, and 12-tester / 14-day closed testing track).
3. Update GitHub repository **Topics**, **Social Preview (`1280x640`)**, and pin **`NearBy-Alert`** on your GitHub profile.
