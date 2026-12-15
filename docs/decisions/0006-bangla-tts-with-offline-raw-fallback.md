# ADR 0006: Complementary Spoken Bangla (`bn-BD`) TTS with Bundled Offline WAV Fallback

- **Status**: Accepted
- **Date**: 2026-12-11
- **Context**: Hearing `"আপনার গন্তব্য ৫০০ মিটার দূরে"` or `"আপনার গন্তব্য এসে গেছে। নামার জন্য প্রস্তুত হোন।"` helps drowsy commuters react faster than reading a lock screen—especially with earbuds or in dark bus cabins. However, budget Android phones in Bangladesh often omit offline Bangla (`bn-BD`) TextToSpeech data, and TTS engines can fail, stall, or collide with phone calls.
- **Options Considered**:
  1. **Replace alarm siren with TTS speech**: Unsafe—muted media channels, TTS crashes, or missing voice packs could cause missed stops.
  2. **Android TTS only without raw fallback**: Silent failure when offline without pre-installed `bn-BD` voice data.
  3. **Pure Kotlin `NumberToBanglaFormatter` + `VoiceAnnouncementScheduler` + `AlarmVoicePlayer` (`USAGE_ALARM` + loop ducking + debug-only `res/raw/*.wav` placeholder harness)**: Speaks configurable distance thresholds and arrival prompts alongside (never replacing) the loud alarm and vibration when device TTS (`bn-BD` / `en-US`) is available, temporarily ducks loop gain to `0.25x` with an 8 s safety timeout, stops cleanly on transient call audio-focus loss, persists spoken thresholds across process death in DataStore, offers `ACTION_INSTALL_TTS_DATA`, and restricts `res/raw/voice_*.wav` placeholder playback strictly to `BuildConfig.DEBUG` builds until native recordings replace them.
- **Decision**: Choose Option 3, keeping all spoken templates inside XML string resources (`values/strings.xml`, `values-bn/strings.xml`) for native-speaker review.
- **Consequences**: Spoken voice cannot silence the safety-critical alarm siren; `res/raw` currently holds synthesized tone placeholders disabled in release (`!BuildConfig.DEBUG`) until native studio recordings listed in `docs/VOICE_ASSETS.md` are supplied.
