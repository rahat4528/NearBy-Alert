# Release Notes — NearBy Alert `v1.0.0-rc1`

- **Version:** `1.0.0-rc1` (`versionCode = 2`, `minSdk = 26`, `targetSdk = 35`)
- **Application ID:** `com.destinationalarm.app` (matches `:wear` companion)
- **Built Artifacts (R8 Minified & Signed):**
  - Phone APK: `app/build/outputs/apk/release/app-release.apk` (`4,930,146` bytes / `4.7 MB`, `SHA-256: 347532ab9c19d822c037cc2a874250f5cd304427aac6ad7f6db58b8a8ee45954`)
  - Note: Built locally using gitignored `keystore.properties` (`release-keystore.jks`). Supply your final Google Play upload `.jks` in `keystore.properties` before generating the `.aab` via `./gradlew bundleRelease`.

---

## What Changed in `1.0.0-rc1`

1. **Faster Wake-Up Alarm Ramp (`<= 5 s` Optional):**
   - Reduced gradual volume ramp in `AlarmEscalationPolicy` from `15 s` to **`5 s` max**, toggleable in Settings (disabling gradual ramp plays immediately at full configured volume; 60 s unacknowledged full escalation remains intact).
2. **Release Audio Purity (No Placeholder Clips in Release APK/AAB):**
   - Moved synthesized placeholder `voice_*.wav` files from `src/main/res/raw/` into `app/src/debug/res/raw/` via `VoiceFallbackPlayer` (`DebugVoiceFallbackPlayer` in debug vs. `NoOpVoiceFallbackPlayer` in release).
   - Verified `0` `.wav` files remain inside `app-release.apk`.
3. **Plain-Language Passenger UX & Built-In User Guide:**
   - Added `UserGuideScreen` (**How to Use**) + 3-step onboarding card on `HomeScreen` and Settings, simplified technical terms across both English (`values/strings.xml`) and বাংলা (`values-bn/strings.xml`, `272`/`272` keys), and published the bilingual static guide (`website/` on `gh-pages`).
4. **Consistency, Honesty & Quality Gates:**
   - Unified working/build fallback display titles to **`NearBy Alert`** while preserving `com.destinationalarm.app` upgrade compatibility (`DestinationEntityContractTest` verifies model/escalation guarantees alongside `81/81` passing JVM tests).
   - Replaced all unmeasured battery drain estimates in docs with **Not yet measured** and exact `dumpsys batterystats` measurement instructions.

---

## Known Unverified / Pending Hardware Items
- Physical device ride endurance, battery `%/hr` benchmarks (`[MEASURE ME]`), Wear latency trials (`[MEASURE ME]`), live `MockLocationTripTest` device execution, Play Console verification (`[VERIFY IN CONSOLE]`), real screenshots/demo videos, and live GitHub Actions workflow push (blocked on `workflow` token scope). See [`docs/FINAL_REPORT.md`](docs/FINAL_REPORT.md) and [`docs/MY_TODO.md`](docs/MY_TODO.md).
