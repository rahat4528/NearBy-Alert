# Wear OS Companion — Testing Guide, Manual Checklist & Latency Protocol

The Wear OS companion (`:wear` module) is an **optional enhancement** sharing protocol contracts with `:app` via `:shared`. If no watch is paired, the phone app executes identically with zero visual or behavioral degradation.

---

## 1. Paired Phone + Wear OS Emulator Setup (ADB Bridge)

1. Boot one **Android Phone Emulator** (API 33–35) and one **Wear OS 4/5 Emulator** (API 33+, Google Play / Wear OS system image).
2. Install both debug APKs sharing the matching `applicationId` (`com.destinationalarm.app`) and debug signing key:
   ```bash
   ./gradlew :app:installDebug :wear:installDebug
   ```
3. Pair the Wear OS emulator to the phone emulator in the **Wear OS Companion** app on the phone emulator, or forward ADB over the phone host:
   ```bash
   adb -d forward tcp:5601 tcp:5601
   ```
4. Verify capability discovery:
   - Phone **Settings → Background Reliability → Alert My Watch (Wear OS)** is ON.
   - Start a mock-GPS trip (`docs/TESTING_CHECKLIST.md`) on the phone: the watch launches/updates its Ongoing Activity (`TRACKING • <destination> • <distance>`).
5. **Testing Connection Loss Mid-Trip**:
   - Disable Bluetooth on the Wear OS emulator (Quick Settings → **Airplane Mode ON** or toggle Bluetooth off) while a trip is active.
   - Confirm:
     1. Watch displays `BT LOST • CHECK PHONE` without crashing or claiming an active connection.
     2. Phone alarm still triggers normally on approach and arrival.
     3. Re-enabling Bluetooth restores ongoing DataClient sync.

---

## 2. Manual Wrist Reliability Checklist

| # | Scenario | Setup & Steps | Expected Behavior | Pass? |
| :-: | :--- | :--- | :--- | :---: |
| **1** | **Locked phone + Watch on wrist** | Lock phone in pocket; simulate GPS across `APPROACHING` (`2x radius` / fast-bus) and `ARRIVED` (`2` consecutive in-radius fixes). | Wrist vibrates first with double-tap `APPROACHING` pulse, then escalating `ARRIVED` waveform; phone alarm rings simultaneously; tapping **STOP** on watch dismisses BOTH watch haptics and phone alarm. | `[ ]` |
| **2** | **Phone in bag out of Bluetooth range** | Walk/move watch outside BT range (`> 10–15 m` or toggle phone BT OFF) during trip, approach arrival on phone, then tap **STOP** on watch while disconnected. | Phone alarm still rings loudly on schedule (`PlayServicesWearBridge` retries briefly then gives up silently). Watch displays *"BT LOST"* / *"Phone out of Bluetooth range — stop alarm on phone too"* after tapping STOP locally. | `[ ]` |
| **3** | **Watch Do Not Disturb (DND) & Theater Mode ON** | Enable **DND** on Wear OS, trigger arrival; then test **Theater Mode** separately. | **DND (Alarms allowed)**: `USAGE_ALARM` vibration & alarm channel still vibrate wrist cleanly. **Theater Mode**: Watch OS hardware policy suppresses automatic screen-on (`WearMainActivity` still opens cleanly in background and Ongoing notification sits ready once wrist wakes screen). | `[ ]` |
| **4** | **No watch installed / Watch Alert OFF** | Leave watch unpaired or toggle **Alert My Watch (Wear OS)** OFF in phone Settings; run complete trip. | `CapabilityClient` returns 0 capable nodes (or toggle short-circuits immediately); zero crashes, zero missing-watch error dialogs, phone alarm unchanged. | `[ ]` |

### Platform DND / Theater Mode Notes (What Android Permits vs. Blocks)
- **Permitted**: `VibrationAttributes.USAGE_ALARM` (API 33+) and notification channel `setBypassDnd(true)` are respected by Wear OS when standard Do Not Disturb is set to *Alarms only* (the default DND policy).
- **Not Bypassable by Apps**: Wear OS **Theater Mode** and **Bedtime Mode** lock screen wake-up gestures at the OS/SystemUI level; apps cannot programmatically turn on the screen while Theater Mode is active, and Bedtime Mode may mute haptics depending on user system preferences.

---

## 3. Phone Trigger -> Watch Vibration Latency Benchmark (10 Trials)

Measure end-to-end Wearable Data Layer dispatch latency using ADB logcat timestamps on connected hardware (never invent values — mark `[MEASURE ME]` until executed):

1. Start filtered `logcat` on both devices (`adb -s <PHONE_SERIAL> logcat` and `adb -s <WEAR_SERIAL> logcat`).
2. Record `t_phone_trigger` (timestamp when `WearBridge.notifyArrived` encodes & dispatches `/nearby/v1/event/arrived`) and `t_watch_vibrate` (timestamp when `WearAlertListenerService.onMessageReceived` invokes `WearHapticController.startArrivedEscalatingVibration`).
3. Compute `Latency (ms) = t_watch_vibrate - t_phone_trigger` across **10 trials** (`5` screen-on, `5` screen-locked in pocket).

| Trial # | Screen State | `t_phone_trigger` (UTC ms) | `t_watch_vibrate` (UTC ms) | End-to-End Latency (ms) | Notes |
| :-: | :--- | :---: | :---: | :---: | :--- |
| 1 | Phone Screen On | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 2 | Phone Screen On | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 3 | Phone Screen On | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 4 | Phone Screen On | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 5 | Phone Screen On | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 6 | Phone Screen Locked | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 7 | Phone Screen Locked | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 8 | Phone Screen Locked | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 9 | Phone Screen Locked | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| 10 | Phone Screen Locked | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| **Summary** | **Median / Max (10 trials)** | — | — | **`[MEASURE ME] ms` / `[MEASURE ME] ms`** | |
