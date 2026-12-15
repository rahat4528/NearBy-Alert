# Google Play Listing Graphics & Screenshot Plan

Do **not** fabricate mock screenshots for Play Store. Capture all 8 screenshots from real debug/release builds on an Android phone (Android 14/15 recommended) at clean resolution matching the exact specs below. Verify current Play Console file limits (`[VERIFY IN CONSOLE]`).

---

## 1. Graphic Asset Specifications

| Asset | Exact Dimensions | Format / Requirements | Checklist |
| :--- | :--- | :--- | :---: |
| **App Icon** | **`512 x 512 px`** | 32-bit PNG (with alpha), max 1,024 KB; must align visually with `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` adaptive icon (`ic_launcher_foreground` + `ic_launcher_background`); verify circular, squircle, and rounded-square crops cleanly. | `[ ] Exported & checked` |
| **Feature Graphic** | **`1024 x 500 px`** | JPEG or 24-bit PNG (no alpha); keep core typography/logo inside centered safe margin (at least 64 px padding from edges); headline *"Never Miss Your Dhaka Bus Stop — Even Offline"*. | `[ ] Exported` |
| **Phone Screenshots (8 max)** | **`1080 x 2400 px`** or **`1080 x 1920 px`** (9:16 – 20:9, min side >= 320 px, max <= 3840 px) | JPEG or 24-bit PNG (no alpha); clear legibility at thumbnail scale; keep framing clean without cluttering system status bar warnings. | `[ ] Captured all 8` |

---

## 2. Ordered 8-Screenshot Storyboard (Real Builds Only)

| # | Screen / Topic | Exact Scene to Capture | English Overlay Caption | বাংলা ক্যাপশন | Captured? |
| :-: | :--- | :--- | :--- | :--- | :---: |
| **1** | **Hero Hook (Lock-Screen / Home Overview)** | **HomeScreen** or framed **Lock-Screen Wake-Up Alert** with active Farmgate alarm ready | **Wake up before your stop — on ANY bus route** | **যেকোনো বাস রুটেই স্টপ আসার আগে জেগে উঠুন** | `[ ]` |
| **2** | **3-Tap Map & Search Picker** | **DestinationPickerScreen** showing OpenStreetMap centered on Dhaka with search dropdown + Community / Offline stop badges | **Find stops or tap any pin on free maps** | **ম্যাপে খুঁজুন বা পিন বসিয়ে গন্তব্য ঠিক করুন** | `[ ]` |
| **3** | **Radius Circle Control** | Map bottom sheet showing `500 m` circle overlay, `1 km / 500 m / 300 m / 100 m / 10 m` presets & slider | **Set 10 m to 20 km radius on the map** | **১০ মিটার থেকে ২০ কিমি পর্যন্ত ব্যাসার্ধ ঠিক করুন** | `[ ]` |
| **4** | **Lock-Screen Wake-Up Alarm** | **AlarmActivity** pulsing over PIN/lock screen with oversized **I'm Awake / Stop Alarm** and **Snooze 1 min** buttons | **Rings loud & wakes lock screen — even in Silent Mode** | **সাইলেন্ট মোডেও লক স্ক্রিনে জোরালো অ্যালার্ম** | `[ ]` |
| **5** | **Offline Proof (Airplane Mode)** | **ActiveTrackingScreen** with Airplane Mode icon visible in status bar, Haversine straight-line distance & adaptive `LocationPolicy` pill | **Works 100% offline — detours never break tracking** | **ইন্টারনেট ছাড়াও চলে — রুট বদলালেও চিন্তা নেই** | `[ ]` |
| **6** | **Bangla Voice & Settings** | **SettingsScreen** switched to **বাংলা** showing Voice Announcements (`বাংলা bn-BD`, speech rate, threshold chips) | **Spoken Bangla distance & arrival cues** | **বাংলায় দূরত্ব ও পৌঁছানোর ভয়েস ঘোষণা** | `[ ]` |
| **7** | **OEM Battery Survival Guide** | **OemHelpScreen (Keep It Working)** showing Xiaomi / Oppo / Vivo / Realme / Samsung / Infinix checklist | **Built-in anti-kill guide for budget phones** | **Xiaomi/Oppo/Vivo ফোনে অ্যালার্ম সচল রাখার গাইড** | `[ ]` |
| **8** | **Privacy & Optional Community Stops** | **Onboarding Background Location Disclosure** + **Suggest this stop** / Privacy settings switch | **Your GPS stays on your device — zero ads** | **আপনার লোকেশন ফোনেই থাকে — কোনো বিজ্ঞাপন নেই** | `[ ]` |
