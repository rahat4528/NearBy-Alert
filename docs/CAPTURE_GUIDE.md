# Repeatable Media Capture Guide (`docs/CAPTURE_GUIDE.md`)

Everything shown in README screenshots, the demo GIF, and Play Store listings **must be captured from real builds running on a real Android phone or emulator**—no fabricated UI mockups. Whenever mock GPS is used for a desk or studio capture, **label the video and README caption explicitly as `"Simulated route"`**.

---

## 1. Prerequisites
- Android SDK Platform-Tools (`adb` on `PATH`) with USB/Wi-Fi Debugging enabled on the test phone (`adb devices`).
- `ffmpeg` on `PATH` for GIF + compressed MP4 conversion (`scripts/convert-media.sh` / `.ps1`).

---

## 2. Clean Status Bar (Android SystemUI Demo Mode)

Set a distraction-free clock (`09:00`), `100%` battery, clean signal icons, and hide personal notifications before taking screenshots:

- **Bash:** `./scripts/adb-demo-mode.sh on`
- **PowerShell:** `.\scripts\adb-demo-mode.ps1 on`

When finished capturing, **always restore normal system UI**:
- **Bash:** `./scripts/adb-demo-mode.sh off`
- **PowerShell:** `.\scripts\adb-demo-mode.ps1 off`

*(ROM note: Stock Pixel/AOSP works directly via ADB. Some Xiaomi HyperOS/MIUI or ColorOS builds require enabling **Developer options -> System UI demo mode** manually.)*

---

## 3. Capture All 8 Real Screenshots (`docs/images/`)

Run the interactive capture script and navigate to each requested screen when prompted:

- **Bash:** `./scripts/capture-screenshots.sh`
- **PowerShell (binary-safe stream capture — avoids `>` UTF-16 corruption):** `.\scripts\capture-screenshots.ps1`

*(Or capture one screen at a time with `--single 05-lock-screen-alarm` / `-SingleName 05-lock-screen-alarm`.)*

Exact filenames saved into **`docs/images/`**:
1. `docs/images/01-home.png` — Home screen (Set Destination button, Favorites, 3-Step guide card)
2. `docs/images/02-pick-destination.png` — Map picker + search results / dropped pin
3. `docs/images/03-radius.png` — Radius presets + `10 m–20 km` slider & circle on map
4. `docs/images/04-tracking.png` — Active Tracking screen (live map, distance left, status pill, Airplane Mode optional proof)
5. `docs/images/05-lock-screen-alarm.png` — Full-screen lock-screen wake-up alarm (`AlarmActivity`)
6. `docs/images/06-ready-check.png` — Quick Phone Setup / Permissions & OEM "Keep It Working" check screen
7. `docs/images/07-settings-bangla.png` — Settings screen switched to **বাংলা (Bangla)** + Voice Announcements
8. `docs/images/08-dark-mode.png` — Dark Mode night-readability view (Home or Active Tracking in Dark theme)

---

## 4. Screen Recording (Silent ADB vs. Recording WITH Alarm Sound)

### Option A: `adb shell screenrecord` (Video Only — Zero Audio)
Run:
- **Bash:** `./scripts/record-screen.sh 90 raw-capture.mp4`
- **PowerShell:** `.\scripts\record-screen.ps1 -SecondsLimit 90 -OutMp4 raw-capture.mp4`

**Hard Limitations of `adb shell screenrecord`:**
1. **3-minute (180 second) maximum limit** enforced by Android's `screenrecord` binary.
2. **Records NO audio.** You will not hear the loud `USAGE_ALARM` ring or Bangla spoken announcements in an ADB recording. Use this mainly for short silent UI sequences that become the **README GIF**.

### Option B: Recording WITH Real Alarm Audio (Required for Demo Video)
To prove the alarm audio bypasses Silent Mode + plays Bangla voice:
1. **Phone Built-In Screen Recorder (Android 11+):** Pull down Quick Settings -> tap **Screen record** -> choose **Device audio and microphone** (or *Media sounds*) -> record the sequence -> copy the `.mp4` over USB/`adb pull`. *(Verify your ROM's recorder captures `USAGE_ALARM` on your device; some ROMs mute alarm streams in internal capture.)*
2. **Two-Phone Filming (Most Honest & Universal Proof):** Keep the test phone on a table or bus seat on **Silent/DND + Locked screen** while a second phone films the screen lighting up, speaker ringing, and your thumb tapping **"I'm awake / Stop alarm"**.

---

## 5. Staging a Simulated Route Without Touching Production Builds

Production (`release`) APK/AAB builds contain **zero** demo flags or mock-GPS permissions. Use external/debug-only staging when filming off-bus:
- **Physical Phone (Lockito / Fake GPS Route):**
  1. Install **Lockito** or **Fake GPS Route** and set it in **Developer Options -> Select mock location app**.
  2. Build a simulated Dhaka route (e.g., *Mohakhali -> detour -> Farmgate*).
  3. Run `./scripts/stage-demo-route.sh phone-lockito` (or `.ps1`), capture your video, then run `./scripts/stage-demo-route.sh reset-mock` before real rides.
- **Android Emulator (`adb emu geo fix`):**
  - Run `./scripts/stage-demo-route.sh emulator` (or `.ps1`) while Shahbagh (`23.7389, 90.3958`, `500 m`) is armed.
- **Required Disclosure:** Every demo video and README entry recorded via mock GPS **must clearly display `"Simulated route"`**.

---

## 6. Convert Clips to Optimized GIF & Compressed MP4 (`ffmpeg`)

- **Bash:** `./scripts/convert-media.sh raw-capture.mp4 docs/images`
- **PowerShell:** `.\scripts\convert-media.ps1 -InputVideo raw-capture.mp4 -OutDir docs/images`

Produces:
- **`docs/images/demo.gif`**: 2-pass `palettegen` / `paletteuse` at `480px` width, `12 fps` targeting **<= 10 MB** (safe GitHub README inline GIF limit; trim input clip with `ffmpeg -ss 00:00:05 -t 25` first if larger).
- **`docs/images/demo-promo.mp4`**: H.264 `yuv420p` (`-crf 24`, `-movflags +faststart`) + `128k` AAC audio, under typical GitHub `100 MB` file limit / ready to upload as a YouTube Unlisted URL for Google Play Promo Video.
