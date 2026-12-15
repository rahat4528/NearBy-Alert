# Setup, Signing & AAB / APK Release Guide

## 1. Local Environment Setup

- **JDK**: Java 17 (Temurin 17 recommended)
- **Android SDK**: `compileSdk = 35`, `minSdk = 26`, `targetSdk = 35`
- **Gradle**: Wrapper included (`9.7.1`)

### Step 1: Configure `local.properties`
Copy `local.properties.example` to `local.properties`:
```properties
sdk.dir=C\:\\Users\\YOUR_USER\\AppData\\Local\\Android\\Sdk
# Optional: leave blank to use free OpenStreetMap (OSMDroid + Nominatim)
MAPS_API_KEY=
```

### Step 2: Optional Google Maps & Places API Key
If you want Google Maps + Google Places Autocomplete as an optional provider:
1. Create a project in Google Cloud Console and enable **Maps SDK for Android** and **Places API (New)**.
2. Restrict the Android key to your package `com.destinationalarm.app` and your debug/release SHA-1 fingerprints.
3. Paste the key into `MAPS_API_KEY=` in `local.properties`.
4. Users can switch between **OpenStreetMap (Free)** and **Google Maps** inside **Settings**.

### Step 3: Rename App Title via Single Config Value
Edit `APP_TITLE` in `gradle.properties`:
```properties
APP_TITLE=NearBy Alert
```
This automatically updates `resValue("string", "app_name", ...)` and `BuildConfig.APP_TITLE`.

---

## 2. Generate a Release Upload Keystore

*(Full backup, Play App Signing, and fingerprint instructions live in [`docs/SIGNING.md`](SIGNING.md).)*  
Run once **outside the Git repo folder** (interactive prompt keeps passwords out of shell history):
```powershell
New-Item -ItemType Directory -Force -Path "$env:USERPROFILE\.android-keys" | Out-Null
keytool -genkeypair -v `
  -keystore "$env:USERPROFILE\.android-keys\nearby-alert-upload.jks" `
  -storetype PKCS12 `
  -alias nearby_alert_upload `
  -keyalg RSA `
  -keysize 4096 `
  -validity 10000
```

Create `keystore.properties` (gitignored) from `keystore.properties.example`:
```properties
storeFile=C:/Users/YOUR_USER/.android-keys/nearby-alert-upload.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=nearby_alert_upload
keyPassword=YOUR_KEY_PASSWORD
```

---

## 3. Build & Verify Commands

### Run Unit Tests
```bash
./gradlew testDebugUnitTest
```

### Build Debug APK
```bash
./gradlew assembleDebug
```
Output: `app/build/outputs/apk/debug/app-debug.apk`

### Build Signed Release AAB (Google Play Store)
```bash
./gradlew bundleRelease
```
Output: `app/build/outputs/bundle/release/app-release.aab`
R8 mapping file (upload to Play Console for deobfuscated crash reports):
`app/build/outputs/mapping/release/mapping.txt`

### Build Signed Release APK (Direct Sideload / Internal Testing)
```bash
./gradlew assembleRelease
```
Output: `app/build/outputs/apk/release/app-release.apk`

---

## 4. GitHub Actions CI/CD Secrets (Tag-Triggered Releases)

Pushing a tag matching `v*` (for example `git tag v1.0.1 && git push origin v1.0.1`) runs `.github/workflows/release.yml`, which builds a signed release APK + AAB and publishes a GitHub Release with auto-generated commit notes.

Configure these **Repository Secrets** under **Settings → Secrets and variables → Actions**:

| Secret Name | Required | Description |
| :--- | :---: | :--- |
| `ANDROID_KEYSTORE_BASE64` | Yes | Base64-encoded release `.jks` keystore (`base64 -w 0 release-keystore.jks` on Linux/macOS, or `[Convert]::ToBase64String([IO.File]::ReadAllBytes("release-keystore.jks"))` in PowerShell) |
| `KEYSTORE_PASSWORD` | Yes | Keystore password (`storePassword`) |
| `KEY_ALIAS` | Yes | Key alias inside the keystore (`keyAlias`) |
| `KEY_PASSWORD` | Yes | Private key password (`keyPassword`) |
| `MAPS_API_KEY` | No | Optional Google Maps/Places API key (leave unset to build with free OpenStreetMap mode only) |

