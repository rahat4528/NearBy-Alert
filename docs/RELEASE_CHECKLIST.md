# Release Checklist — v1.0.0-rc1 (NearBy Alert)

Complete every check before tagging a public Play production release (`git tag v1.0.0`).

---

## 1. Automated Code & Build Gates
- [ ] `./gradlew ktlintCheck --no-daemon` passes cleanly with zero formatting violations.
- [ ] `./gradlew lintDebug --no-daemon` passes with zero errors (`DefaultLocale`, missing translations, manifest issues).
- [ ] `./gradlew testDebugUnitTest :shared:testDebugUnitTest koverXmlReport koverCoreLogicReport --no-daemon` passes all `81` unit tests (`76` in `:app`, `5` in `:shared`; `0 skipped`, `0 failures`, `0 errors`).
- [ ] `python -m unittest discover -s tools -p "test_*.py" -v` passes for `tools/report.py`.
- [ ] `./gradlew bundleRelease assembleRelease --no-daemon` succeeds with ProGuard/R8 enabled (`isMinifyEnabled = true`, `isShrinkResources = true`).

## 2. Secrets & Release Security Audit
- [ ] `git status --short` shows clean working tree and `git ls-files` contains **zero** `.jks`, `.keystore`, `keystore.properties`, `local.properties`, or committed keys (`MAPS_API_KEY`, `SUPABASE_ANON_KEY`).
- [ ] `app/src/release/` uses `NoOpTripRecorder` (no debug database, Trip Log screen, or `FileProvider` exposed in production artifacts).
- [ ] GitHub Repository Secrets configured if using tag release workflow (`release.yml`): `ANDROID_KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (and optional `MAPS_API_KEY`).
- [ ] `app/build.gradle.kts` keeps `bundle.language.enableSplit = false` so English + Bangla resources remain inside AAB installs.

## 3. Spoken Voice & Localization QA
- [ ] Native Bangla speaker reviewed spoken resources in `app/src/main/res/values-bn/strings.xml` (`voice_spoken_threshold_bn`, `voice_spoken_arrival_bn`, `voice_spoken_preview_bn`).
- [ ] Native studio recordings supplied into `app/src/main/res/raw/` if offline raw audio fallback is desired in release (placeholder clips remain isolated in `app/src/debug/res/raw/` and are absent from release builds; see `docs/VOICE_ASSETS.md`).
- [ ] All 5 voice/audio checks in `docs/VOICE_ASSETS.md` completed on device (missing `bn-BD` TTS fallback, Silent/DND `USAGE_ALARM`, Bluetooth headset routing, phone call interruption, locked-screen process survival).

## 4. Physical Device Reliability, Battery & Offline QA
- [ ] Completed `docs/TESTING_CHECKLIST.md` on target OEM devices (Xiaomi/Redmi, Samsung, Oppo/Realme, Vivo, Infinix/Tecno).
- [ ] Verified airplane-mode end-to-end test: cached stops search + offline tracking + alarm ringing over lock screen.
- [ ] Battery benchmark completed per `docs/BATTERY_BENCHMARK.md` (`[MEASURE ME]` slots populated in `docs/BATTERY_BENCHMARK.md` and `docs/FIELD_TEST_PROTOCOL.md`).
- [ ] Verified Play Store release build installs cleanly and `mapping.txt` is archived for Play Console deobfuscation.

## 5. Store Policy & Legal Readiness
- [ ] Play Console **Location Permissions** declaration pasted from `docs/PLAY_STORE_BACKGROUND_LOCATION.md` (with in-app prominent disclosure video capture attached).
- [ ] Play Console **Full-Screen Intent** (`USE_FULL_SCREEN_INTENT`) alarm justification verified.
- [ ] `docs/PRIVACY_POLICY.md` and `docs/PRIVACY.md` updated to reflect exact shipped configuration (zero backend vs. optional Supabase community stops).
- [ ] `CHANGELOG.md` updated from `[Unreleased]` to `[1.0.0]` release date and notes.
