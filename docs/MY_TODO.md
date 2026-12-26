# Human Verification & Launch Checklist (`MY_TODO.md`)

Everything automated (code, unit tests, R8 build checks, documentation honesty sync, website hosting, and placeholder separation) is done. Only items requiring physical Android hardware, your personal credentials, visual media, or Google Play Console browser access remain below.

---

## 1. Authorize GitHub Actions CI & Tag Release Workflow (2 Minutes)
Because GitHub OAuth requires the `workflow` scope to push `.github/workflows/*.yml` (`.github/workflows/ci.yml` and `.github/workflows/release.yml` are already committed locally on `release-candidate`):
1. In your terminal:
   ```powershell
   gh auth refresh -h github.com -s workflow
   git push origin release-candidate
   ```
2. Wait for **Android CI** to go green on Pull Request **#9** (`release-candidate` -> `main`), then merge to `main`.

---

## 2. Create & Wire Your Permanent Release Upload Keystore
*(Follow full details, backup rules, and Play App Signing notes in [`docs/SIGNING.md`](SIGNING.md) — never commit `.jks` or `keystore.properties`.)*
1. Create your real upload `.jks` **outside** this repo folder (interactive prompt keeps passwords out of shell history):
   ```powershell
   New-Item -ItemType Directory -Force -Path "$env:USERPROFILE\.android-keys" | Out-Null
   keytool -genkeypair -v -keystore "$env:USERPROFILE\.android-keys\nearby-alert-upload.jks" -storetype PKCS12 -alias nearby_alert_upload -keyalg RSA -keysize 4096 -validity 10000
   ```
2. Export public fingerprints to `%USERPROFILE%\.android-keys\nearby-alert-fingerprints.txt`, copy `keystore.properties.example` -> `keystore.properties`, and fill in your external `.jks` path + credentials. (Also remove any old temporary test `.jks` file from your working directory if unused.)
3. Build signed AAB & APK locally and verify signatures with `scripts/verify-signing.ps1`:
   ```powershell
   .\gradlew.bat bundleRelease assembleRelease -PREQUIRE_RELEASE_SIGNING=true --no-daemon
   .\scripts\verify-signing.ps1 app\build\outputs\apk\release\app-release.apk
   .\scripts\verify-signing.ps1 app\build\outputs\bundle\release\app-release.aab
   ```
4. For automated GitHub tag releases (`v*`), add secrets `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` under **GitHub -> Settings -> Secrets and variables -> Actions** (and optionally `MAPS_API_KEY`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`). See [`docs/SIGNING.md`](SIGNING.md#6-github-actions-secrets-v-tag-releases) to copy base64 directly to clipboard.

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

## 5. Capture Real Screenshots, Demo GIF & Play Store Graphics
*(No mockups — use real screenshots & recordings only. See [`docs/CAPTURE_GUIDE.md`](CAPTURE_GUIDE.md) and [`docs/DEMO_SHOTLIST.md`](DEMO_SHOTLIST.md).)*
1. Connect a phone (`adb devices`) and enable clean SystemUI Demo Mode (clock `09:00`, battery `100%`, hidden notifications):
   ```powershell
   .\scripts\adb-demo-mode.ps1 on
   .\scripts\capture-screenshots.ps1
   .\scripts\adb-demo-mode.ps1 off
   ```
   Saves `01-home.png` through `08-dark-mode.png` directly into `docs/images/`.
2. Stage a **simulated route** (zero changes to production builds) & record the 60–90s video WITH sound using your phone's built-in screen recorder (*Media + Mic*) or a 2nd phone filming the speaker, then pull and convert:
   ```powershell
   .\scripts\stage-demo-route.ps1 phone-lockito   # follow Lockito prompts; run reset-mock afterward!
   .\scripts\record-screen.ps1 -SecondsLimit 85 -OutMp4 raw-capture.mp4   # video-only adb alternative (<= 180s)
   .\scripts\convert-media.ps1 raw-capture.mp4 docs/images
   ```
   Remember: label any mock-GPS recording as **"Simulated route"**, convert editable [`docs/play-assets/app-icon-512x512.svg`](play-assets/app-icon-512x512.svg) & [`docs/play-assets/feature-graphic-1024x500.svg`](play-assets/feature-graphic-1024x500.svg) to PNG per [`docs/release/SCREENSHOT_PLAN.md`](release/SCREENSHOT_PLAN.md), and record Play review permission videos per [`docs/release/VIDEO_SCRIPTS.md`](release/VIDEO_SCRIPTS.md).

---

## 6. Google Play Console & Final GitHub Checks
1. Update `[INSERT_SUPPORT_EMAIL]` inside [`docs/release/PRIVACY_POLICY.md`](release/PRIVACY_POLICY.md) and [`docs/release/privacy-policy.html`](release/privacy-policy.html), and paste [`https://rahat4528.github.io/NearBy-Alert/privacy.html`](https://rahat4528.github.io/NearBy-Alert/privacy.html) into Play Console -> Privacy Policy URL.
2. Complete Play Console forms using [`docs/release/PLAY_SUBMISSION.md`](release/PLAY_SUBMISSION.md) *(single copy-paste pack covering Store Listing EN+BN, App Content, Data Safety, Permission Disclosures, Closed Tester Invite & Feedback Form, Staged Rollout, Reviewer Notes, and Release Day Checklist)* — verify every `[VERIFY IN CONSOLE]` item including `targetSdk` timeline, 16 KB ELF status, and 12-tester / 14-day closed testing track.
3. Before tagging any GitHub Release (`v1.0.0-rc1`, `v1.0.0`, or `v1.0.1`), run the mandatory pre-release gate (refuses tagging if anything fails):
   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\pre-release-gate.ps1 -Tag v1.0.0-rc1
   ```
4. Update GitHub repository **Topics**, **Social Preview (`1280x640`)**, and pin **`NearBy-Alert`** on your GitHub profile.
