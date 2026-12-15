# Release Signing & Key Management Guide (`docs/SIGNING.md`)

Keep every signing keystore and password **outside** the Git repository. Nothing in this repository ever stores, commits, or prints your private keys or passwords.

---

## 1. Security Status & Gradle Behavior
- **Gitignore Coverage (`.gitignore`)**: Ignores `/keystore.properties`, `keystore.properties`, `local.properties`, `*.jks`, `*.keystore`, `*.p12`, and `*.pfx`.
- **Gradle Signing (`app/build.gradle.kts` & `wear/build.gradle.kts`)**:
  - Reads `storeFile`, `storePassword`, `keyAlias`, and `keyPassword` from root `keystore.properties` (falling back cleanly to an **unsigned** local release build when `keystore.properties` is absent).
  - Passing `-PREQUIRE_RELEASE_SIGNING=true` (used by GitHub tag release workflows) **fails fast** if valid `keystore.properties` and the target keystore file are missing, so CI never ships an unsigned release build.

---

## 2. Create Your Upload Keystore (**Run Yourself Outside the Repo**)

Store the `.jks` file in a dedicated folder outside the Git workspace—for example:
- **Windows:** `%USERPROFILE%\.android-keys\nearby-alert-upload.jks`
- **macOS / Linux:** `$HOME/.android-keys/nearby-alert-upload.jks`

Do **not** pass `-storepass` or `-keypass` flags on the command line (typing interactively keeps passwords out of shell command history).

### Windows (PowerShell)
```powershell
New-Item -ItemType Directory -Force -Path "$env:USERPROFILE\.android-keys" | Out-Null
keytool -genkeypair -v `
  -keystore "$env:USERPROFILE\.android-keys\nearby-alert-upload.jks" `
  -storetype PKCS12 `
  -alias nearby_alert_upload `
  -keyalg RSA `
  -keysize 4096 `
  -validity 10000 `
  -dname "CN=NearBy Alert, O=Personal Developer, L=Dhaka, C=BD"
```

### macOS / Linux (Bash)
```bash
mkdir -p "$HOME/.android-keys"
chmod 700 "$HOME/.android-keys"
keytool -genkeypair -v \
  -keystore "$HOME/.android-keys/nearby-alert-upload.jks" \
  -storetype PKCS12 \
  -alias nearby_alert_upload \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -dname "CN=NearBy Alert, O=Personal Developer, L=Dhaka, C=BD"
```
*(Settings check: RSA `4096`-bit key (`>= 2048`), validity `10,000` days (`~27.4` years, `>= 25` years), unique alias `nearby_alert_upload`.)*

---

## 3. Record Public SHA-1 & SHA-256 Fingerprints Outside the Repo

Export your public certificate fingerprints (never secrets!) into a plain text note outside the repo so you can configure Google Maps / Play App Signing / Firebase / APK verification anytime:

### Windows (PowerShell)
```powershell
keytool -list -v `
  -keystore "$env:USERPROFILE\.android-keys\nearby-alert-upload.jks" `
  -alias nearby_alert_upload |
  Select-String -Pattern "Alias name:|Owner:|Valid from:|SHA1:|SHA256:" |
  Set-Content -Path "$env:USERPROFILE\.android-keys\nearby-alert-fingerprints.txt" -Encoding UTF8
```

### macOS / Linux (Bash)
```bash
keytool -list -v \
  -keystore "$HOME/.android-keys/nearby-alert-upload.jks" \
  -alias nearby_alert_upload \
  | grep -E "Alias name:|Owner:|Valid from:|SHA1:|SHA256:" \
  > "$HOME/.android-keys/nearby-alert-fingerprints.txt"
```

---

## 4. Create `keystore.properties` Locally

Copy [`keystore.properties.example`](../keystore.properties.example) to gitignored `keystore.properties` in the repo root and point `storeFile` to your external `.jks` path (forward slashes work cleanly on both Windows and Linux/macOS):

```powershell
Copy-Item keystore.properties.example keystore.properties
```
Edit `keystore.properties` in your local editor (never share or commit it):
```properties
storeFile=C:/Users/YOUR_USERNAME/.android-keys/nearby-alert-upload.jks
storePassword=YOUR_KEYSTORE_PASSWORD
keyAlias=nearby_alert_upload
keyPassword=YOUR_KEY_PASSWORD
```
*(Note: Keep forward slashes `/` or escaped backslashes `\\` on Windows inside `.properties` files.)*

Verify local builds & signatures without ever exposing passwords:
```powershell
.\gradlew.bat assembleRelease bundleRelease --no-daemon
.\scripts\verify-signing.ps1 app\build\outputs\apk\release\app-release.apk
.\scripts\verify-signing.ps1 app\build\outputs\bundle\release\app-release.aab
```
*(On macOS/Linux: use `./scripts/verify-signing.sh`.)*

---

## 5. Key Loss Risk, Play App Signing & Backup Plan

### What Happens If You Lose Your Key?
- **Without Play App Signing:** Losing your keystore makes publishing updates to your existing `com.destinationalarm.app` app permanently impossible on Google Play—you would have to republish under a brand-new package ID and lose every existing user upgrade.
- **With Google Play App Signing (Mandatory for New Apps — `[VERIFY IN CONSOLE]`):**
  - Google securely holds the **App Signing Key** in Play Console (`Setup -> App integrity -> App signing`).
  - Your local `.jks` is your **Upload Key**—still critical to protect, **but** if lost or compromised, Play Console offers an **Upload Key Reset** support flow using your Play Console owner account (`[VERIFY IN CONSOLE]` current 48-hour waiting window and enrollment UI steps when creating your app release).

### Required Two-Copy Independent Backup Plan
1. **Store the Keystore (`nearby-alert-upload.jks`) in at least 2 independent places:**
   - **Copy A (Offline):** Encrypted USB flash drive (BitLocker To Go / VeraCrypt / encrypted APFS/LUKS) kept in a safe physical location.
   - **Copy B (Password-Protected Vault / Encrypted Archive):** Dedicated password manager attachment (Bitwarden / 1Password) **or** an AES-256 encrypted archive inside cloud storage (Proton Drive / encrypted zip).
2. **Store the Passwords Separately from the `.jks` File:**
   - Never save `storePassword` / `keyPassword` in the same USB folder or text file next to `.jks`.
   - Keep `keystore password`, `key alias`, and `key password` exclusively inside a separate password manager vault entry labeled `NearBy Alert Play Upload Key`.

### Backup Restore Test & Yearly Calendar Reminder
After creating your backups, immediately prove your restore path works:
```powershell
# 1. Restore a temporary copy from your USB/vault backup to a scratch folder (do NOT overwrite your primary file):
keytool -list -v -keystore "X:\path\to\backup\nearby-alert-upload.jks" -alias nearby_alert_upload
# 2. Confirm the printed SHA-256 matches your saved nearby-alert-fingerprints.txt!
```
**Yearly Calendar Reminder:** Set an annual recurring calendar event (**"Verify NearBy Alert Keystore Backup"**) to mount your offline drive / vault backup and run `keytool -list -v` once a year so bit-rot or forgotten passwords never surprise you right before an urgent update.

---

## 6. GitHub Actions Secrets (`v*` Tag Releases)

When pushing a release tag (`git tag vX.Y.Z && git push origin vX.Y.Z`), `.github/workflows/release.yml` requires **all 4 secrets** under **GitHub -> Settings -> Secrets and variables -> Actions** (and **fails cleanly** if any are missing so an unsigned release is never built):

| Secret Name | Value | Notes |
| :--- | :--- | :--- |
| `ANDROID_KEYSTORE_BASE64` | Base64-encoded string of `nearby-alert-upload.jks` | Copy strictly to GitHub Actions secret UI; never paste into chat, issues, or Git files |
| `KEYSTORE_PASSWORD` | Your keystore password | Stored masked by GitHub Actions |
| `KEY_ALIAS` | `nearby_alert_upload` | Matches `-alias` used when creating the `.jks` |
| `KEY_PASSWORD` | Your key password | May match `KEYSTORE_PASSWORD` in PKCS12 stores |

*(Optional build secrets in `release.yml`: `MAPS_API_KEY`, `SUPABASE_URL`, `SUPABASE_ANON_KEY`.)*

### Generate Base64 String to Clipboard (Never Written to Repo Files)
- **Windows (PowerShell — copies straight to clipboard without printing to terminal):**
  ```powershell
  [Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android-keys\nearby-alert-upload.jks")) | Set-Clipboard
  ```
- **macOS:** `base64 -i "$HOME/.android-keys/nearby-alert-upload.jks" | pbcopy`
- **Linux:** `base64 -w 0 "$HOME/.android-keys/nearby-alert-upload.jks" | xclip -selection clipboard`
