# Google Play Store Asset Checklist & Storyboard (`docs/release/SCREENSHOT_PLAN.md`)

Capture every screenshot and video clip directly from real debug/release builds running on Android hardware or a clean emulator—never fabricate UI mockups. Confirm current Play Console format/size caps directly inside Google Play Console (`[VERIFY IN CONSOLE]`).

---

## 1. Play Console Store Graphic Checklist

| Asset | Required Size & Count | Format & Size Limit `[VERIFY IN CONSOLE]` | Editable Source / Where Stored | Done? |
| :--- | :--- | :--- | :--- | :---: |
| **App Icon** | **`512 x 512 px`** (`1` required) | **32-bit PNG** (with alpha), max **`1,024 KB`**; matches `ic_launcher` (`#0D47A1` bg + `#FFB300` pin) | Editable SVG: [`docs/play-assets/app-icon-512x512.svg`](../play-assets/app-icon-512x512.svg) (export PNG outside Git or alongside assets) | `[ ]` |
| **Feature Graphic** | **`1024 x 500 px`** (`1` required) | **JPEG or 24-bit PNG** (no alpha), max **`15 MB`**; keep logo/text >= `64 px` inside edges | Editable SVG: [`docs/play-assets/feature-graphic-1024x500.svg`](../play-assets/feature-graphic-1024x500.svg) | `[ ]` |
| **Phone Screenshots** | **At least `2`**, plan uses **`8`** (`1080x2400` or `1080x1920`, aspect ratio <= `2:1`) | **JPEG or 24-bit PNG** (no alpha), min dimension `320 px`, max dimension `3840 px`, max **`8 MB` each** | Captured via [`scripts/capture-screenshots.sh`](../../scripts/capture-screenshots.sh) / [`.ps1`](../../scripts/capture-screenshots.ps1) into [`docs/images/`](../images/README.md) | `[ ]` |
| **Promo Video *(Optional)*** | `1` **YouTube URL** (public or unlisted, ads disabled, non-monetized `[VERIFY IN CONSOLE]`) | `60–90 s` MP4 uploaded to YouTube (recorded w/ alarm audio using [`docs/DEMO_SHOTLIST.md`](../DEMO_SHOTLIST.md); note `"Simulated route"` if mock GPS used) | [`scripts/convert-media.sh`](../../scripts/convert-media.sh) / [`.ps1`](../../scripts/convert-media.ps1) -> `docs/images/demo-promo.mp4` | `[ ]` |

### Exporting the Editable SVG Templates (`512x512` & `1024x500`) to PNG
Open either `.svg` in **Inkscape**, **Figma**, or **Chrome/Edge** and export at exact canvas size, or run Inkscape CLI:
```bash
inkscape docs/play-assets/app-icon-512x512.svg --export-type=png --export-width=512 --export-height=512 --export-filename=app-icon-512x512.png
inkscape docs/play-assets/feature-graphic-1024x500.svg --export-type=png --export-width=1024 --export-height=500 --export-filename=feature-graphic-1024x500.png
```
*(If exporting `feature-graphic-1024x500.png` as 24-bit PNG with no alpha, verify your export tool strips alpha channel or exports JPEG `[VERIFY IN CONSOLE]`.)*

---

## 2. Ordered 8-Screenshot Mapping (`docs/images/*`, Real Captures Only)

| # | Target Filename (`docs/images/`) | Real Screen / State to Capture | English Overlay Caption | বাংলা ক্যাপশন | Captured? |
| :-: | :--- | :--- | :--- | :--- | :---: |
| **1** | `01-home.png` | `HomeScreen`: big **Set Destination**, saved Favorites (`Home`, `Office`), 3-step How It Works card | **Set a bus stop alarm in 3 taps** | **মাত্র ৩ ট্যাপে বাস স্টপ অ্যালার্ম** | `[ ]` |
| **2** | `02-pick-destination.png` | `DestinationPickerScreen`: OpenStreetMap centered on Dhaka with search dropdown + dropped pin | **Search stops or drop any pin on free maps** | **ম্যাপে খুঁজুন বা পিন বসিয়ে গন্তব্য ঠিক করুন** | `[ ]` |
| **3** | `03-radius.png` | Bottom sheet expanded showing `500 m` circle, preset chips (`1 km .. 10 m`), and Confirm button | **Pick a 10 m to 20 km wake-up circle** | **১০ মিটার থেকে ২০ কিমি অ্যালার্ম দূরত্ব** | `[ ]` |
| **4** | `04-tracking.png` | `ActiveTrackingScreen`: straight-line route overlay, distance remaining, status pill *(plus Airplane Mode icon if offline shot)* | **Works 100% offline — any bus route** | **ইন্টারনেট ছাড়াই চলে — রুট বদলালেও চিন্তা নেই** | `[ ]` |
| **5** | `05-lock-screen-alarm.png` | `AlarmActivity` ringing over lock screen with **I'm Awake / Stop Alarm** and **Snooze 1 min** | **Wakes you over lock screen — even on Silent** | **সাইলেন্ট মোডেও লক স্ক্রিনে জোরালো অ্যালার্ম** | `[ ]` |
| **6** | `06-ready-check.png` | `OnboardingScreen` or `OemHelpScreen` (*Keep It Working* Xiaomi/Oppo/Vivo/Samsung toggles) | **Quick Phone Setup & anti-kill guide** | **সহজ ফোন সেটআপ ও ব্যাটারি নিরাপত্তা গাইড** | `[ ]` |
| **7** | `07-settings-bangla.png` | `SettingsScreen` switched to **বাংলা (Bangla)** showing Voice & Alarm controls | **Bangla & English UI + spoken alerts** | **সম্পূর্ণ বাংলা ইন্টারফেস ও ভয়েস ঘোষণা** | `[ ]` |
| **8** | `08-dark-mode.png` | `HomeScreen` or `ActiveTrackingScreen` in Dark Mode for night rides | **High-contrast Dark Mode for night buses** | **রাতের যাত্রায় চোখের আরামদায়ক ডার্ক মোড** | `[ ]` |
