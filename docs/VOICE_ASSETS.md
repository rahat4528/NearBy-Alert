# Spoken Voice Assets, Native Review & Manual Test Checklist

NearBy Alert plays spoken Bangla (`bn-BD`) and English announcements **together with** the alarm tone and vibration (never replacing them).

---

## 1. String Resources for Native-Speaker Review

All dynamic TextToSpeech templates live in Android XML resources so phrasing can be tuned without changing Kotlin code:
- **English & Bangla TTS Templates**: [app/src/main/res/values/strings.xml](../app/src/main/res/values/strings.xml) and [app/src/main/res/values-bn/strings.xml](../app/src/main/res/values-bn/strings.xml)
  - `voice_spoken_threshold_bn`: `"আপনার গন্তব্য %1$s দূরে"`
  - `voice_spoken_arrival_bn`: `"আপনার গন্তব্য এসে গেছে। নামার জন্য প্রস্তুত হোন।"`
  - `voice_spoken_preview_bn`: `"আপনার গন্তব্য পাঁচশ মিটার দূরে। নামার জন্য প্রস্তুত থাকুন।"`
  - `voice_spoken_threshold_en`: `"Your destination is %1$s away"`
  - `voice_spoken_arrival_en`: `"You have arrived at your destination. Please get ready to get off."`
  - `voice_spoken_preview_en`: `"Voice preview: your destination is 500 meters away. Please get ready to get off."`

Distance numbers for Bangla (`%1$s`) are formatted by `NumberToBanglaFormatter` into spoken words (e.g., `১০০ মিটার` -> `"একশ মিটার"`, `৫০০ মিটার` -> `"পাঁচশ মিটার"`, `১৫০০ মিটার` -> `"দেড় কিলোমিটার"`, `২৫০০ মিটার` -> `"আড়াই কিলোমিটার"`).

---

## 2. Bundled Offline Audio Fallback Clips (`app/src/debug/res/raw/` only)

When the device has **no `bn-BD` voice pack installed** or `TextToSpeech` returns an error:
- In **release builds**, placeholder `.wav` clips are **physically excluded** (stored only in `app/src/debug/res/raw/`) and `AlarmVoicePlayer` delegates to `NoOpVoiceFallbackPlayer` so placeholder chimes are never packaged or mistaken for Bangla speech; the app offers `ACTION_INSTALL_TTS_DATA` and keeps the primary `USAGE_ALARM` siren + vibration unaffected.
- In **debug builds**, `DebugVoiceFallbackPlayer` exercises `src/debug/res/raw/voice_*.wav` playback so audio ducking/routing can be tested offline prior to studio recordings.

To enable true offline pre-recorded spoken Bangla fallback in release builds later, move native-speaker voice recordings into `app/src/main/res/raw/` (do **not** describe debug placeholder files as Bangla voice while placeholders remain):

| File in `app/src/debug/res/raw/` | Trigger Condition | Exact Phrase to Record | Recommended Format |
| :--- | :--- | :--- | :--- |
| `voice_bn_approaching_far.wav` | Bangla approaching threshold `>= 1000 m` | *"আপনার গন্তব্য এক কিলোমিটারের বেশি দূরে।"* | 16-bit PCM mono WAV (or OGG), 16–44.1 kHz, normalized `-3 dBFS`, `~2.5 s` |
| `voice_bn_approaching_near.wav` | Bangla approaching threshold `< 1000 m` | *"আপনার গন্তব্য পাঁচশ মিটারের কম দূরে। নামার প্রস্তুতি নিন।"* | 16-bit PCM mono WAV (or OGG), `~3.0 s` |
| `voice_bn_arrived.wav` | Final arrival alarm (Bangla) | *"আপনার গন্তব্য এসে গেছে। নামার জন্য প্রস্তুত হোন।"* | 16-bit PCM mono WAV (or OGG), `~3.0 s` |
| `voice_en_arrived.wav` | Final arrival alarm (English) | *"You have arrived at your destination. Please get ready to get off."* | 16-bit PCM mono WAV (or OGG), `~3.0 s` |

---

## 3. Manual Test Checklist (Voice, Fallback & Audio Routing)

Run these checks on a physical Android phone before release:

| # | Scenario | Setup / Steps | Expected Result | Pass? |
| :-: | :--- | :--- | :--- | :---: |
| 1 | **No Bangla voice installed (release skip vs. debug tone check)** | Remove/disable Bangla voice data under Android *Settings -> Accessibility -> Text-to-speech output* (or use a fresh emulator without `bn-BD` data) with Airplane Mode ON. Open **Settings -> Voice Announcements**, verify Bangla voice missing prompt + download button appears, then tap **Preview Voice** and trigger **Test Alarm**. | Settings detects missing `bn-BD` data and offers `ACTION_INSTALL_TTS_DATA`. Release builds skip spoken playback cleanly while the primary alarm siren + vibration still ring normally with zero crashes; debug builds exercise `src/debug/res/raw/*.wav` tone routing over `USAGE_ALARM`. | [ ] |
| 2 | **Phone ringer & media muted / DND ON** | Set phone Ringer and Media volumes to `0`, enable **Do Not Disturb**, and run a simulated trip crossing a threshold (e.g., `500 m`) into the radius. | Both `500 m` threshold announcement and final arrival alarm + announcement remain audible via `AudioAttributes.USAGE_ALARM`. | [ ] |
| 3 | **Bluetooth / wired headphones connected** | Pair Bluetooth earphones or plug in wired headset, lock screen, and cross the `500 m` threshold then enter stop radius. | Threshold & arrival cues route over `USAGE_ALARM` to headset/speaker clearly; looping alarm ducks smoothly (`~25%`) while arrival speech plays and restores afterward. | [ ] |
| 4 | **Active phone call interruption** | While **Test Alarm** or arrival ringing is active, place an incoming GSM/WhatsApp call to the phone and answer it. | Voice stops cleanly on `AUDIOFOCUS_LOSS_TRANSIENT`; alarm loop attenuates gently during the call with **no crash** while strong vibration + lock-screen `AlarmActivity` stay visible; volume recovers on `AUDIOFOCUS_GAIN` after hangup. | [ ] |
| 5 | **Locked screen & process-death recovery** | Start trip > `1.2 km` away, cross `1000 m` threshold (Bangla announcement plays), swipe/kill service process in Android Studio Device Explorer / `adb shell am kill com.destinationalarm.app` while Watchdog/mock-GPS moves inside `500 m` -> stop radius with screen locked. | Already-spoken `1000 m` announcement is **not** repeated (restored from DataStore), `500 m` plays once, and final arrival triggers full-screen lock-screen alarm + spoken arrival announcement. | [ ] |
