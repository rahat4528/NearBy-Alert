# Testing Guide & Battery Estimation (`TESTING.md`)

> See also [docs/TESTING_CHECKLIST.md](docs/TESTING_CHECKLIST.md) for the condensed QA sign-off table.

---

## 1. Automated Tests

### Unit Tests (JVM — no emulator required)
```bash
./gradlew testDebugUnitTest
```
Covers:
- `DistanceCalculatorTest`: Haversine accuracy on Dhaka corridors, radius clamping (`10 m–20 km`), metric formatting.
- `AlarmTriggerEngineTest`: accuracy filtering (`> 100 m`), 2-consecutive-fix confirmation, streak reset on exit, speed-aware early warning (`speed * 60s > radius`), once-per-trip firing, invalid coordinate rejection.
- `AdaptiveLocationPolicyTest`: `30 s` far / `10 s` mid / `1.5 s` near (`<= 2 km`).
- `EtaCalculatorTest`: rolling speed smoothing, stationary noise filtering.
- `AlarmEscalationPolicyTest`: 15 s gradual ramp, 60 s escalation to 100% volume + continuous vibration.
- `TrackingHealthEvaluatorTest`: GPS off, revoked permissions, `< 15%` battery (not charging), `2+ min` stale fix.
- `SimulatedBusTripIntegrationTest`: full simulated Uttara → Mohakhali detour → Farmgate trip verifying adaptive tiers, jump rejection, fast-bus lookahead, once-only trigger, and escalation.
- `OemReliabilityGuideTest` & `DestinationPickerViewModelTest`.

### Instrumented Mock-Location Test (Emulator / Physical Device)
1. Enable Developer Options → **Select mock location app** (or grant `ACCESS_MOCK_LOCATION` via ADB).
2. Run:
   ```bash
   ./gradlew connectedDebugAndroidTest
   ```
   Executes `MockLocationTripTest`, which registers a mock GPS provider, steps a simulated passenger from Farmgate toward Shahbagh, and asserts single-fire arrival triggering.

---

## 2. Manual Mock-GPS Simulation (Stage / Venue Fallback)

1. Install **Lockito** or **Fake GPS Route** and select it in **Developer Options → Select mock location app**.
2. Create a route across Dhaka (e.g., *Uttara House Building → Mohakhali → detour via Gulshan 1 → Farmgate*).
3. Open **NearBy Alert**, pick **Farmgate** with `300 m` radius, tap **Set Destination Alarm**, and lock the phone screen.
4. Start the mock route. Verify:
   - Persistent notification updates distance live.
   - Early approaching alert appears when entering `radius + speed * 60 s`.
   - Full-screen lock-screen alarm wakes the screen over lock on the 2nd consecutive in-radius fix.

---

## 3. Locked-Screen, Silent Mode & 60 s Escalation Test

1. Set device to **Silent / DND** and turn Media volume to `0`.
2. Tap **Test Alarm** in Settings (or Home), or lock the screen immediately after starting a short mock route.
3. Verify `AlarmActivity` opens over the lock screen, plays loudly via `USAGE_ALARM`, and vibrates strongly.
4. Leave untouched for **60 seconds** → verify badge changes to `ESCALATED ALARM (60s)`, volume reaches `100%`, and vibration intensifies.
5. Tap **Snooze 1 min**, lock screen, wait 60 s → verify `SnoozeReceiver` re-triggers the alarm.
6. Tap **I'm Awake / Stop Alarm** → verify all playback, vibration, and tracking stop cleanly.

---

## 4. Doze Mode & Killed-App Recovery Test

```bash
# Force Doze on a connected test device
adb shell dumpsys battery unplug
adb shell dumpsys deviceidle force-idle

# Verify TrackingForegroundService stays alive
adb shell dumpsys activity services com.destinationalarm.app

# Test battery < 15% warning banner
adb shell dumpsys battery set level 12

# Restore normal battery reporting when finished
adb shell dumpsys battery reset
adb shell dumpsys deviceidle unforce
```
- **Swipe from Recents**: Start a trip, swipe NearBy Alert from Recents, wait for `TrackingWatchdogReceiver` / `TrackingWatchdogWorker` (or reboot the phone to test `BootCompletedReceiver`). Verify tracking resumes automatically or posts `"Tap to resume your trip"`, and `HomeScreen` reflects true status (`TRACKING STOPPED` vs `LIVE TRACKING`).

---

## 5. Per-OEM Manual Verification (Bangladesh Devices)

Follow **Keep It Working** inside the app for each ROM:
- **Xiaomi / Redmi / POCO (MIUI / HyperOS)**: Autostart ON, Battery saver → *No restrictions*, *Show on Lock screen* + *Display pop-up windows while running in background* ON, Padlock in Recents.
- **Oppo (ColorOS) & Realme (Realme UI)**: *Allow background activity* + *Allow auto-launch* ON, Battery optimization → *Don't optimize*, *Sleep Standby Optimization* OFF, locked in Recents.
- **Vivo / iQOO (Funtouch OS)**: *High background power consumption* ON, iManager *Autostart* ON, locked in Recents.
- **Samsung (One UI)**: App Battery → *Unrestricted*, added to *Never sleeping apps*, Power Saving OFF.
- **Infinix / Tecno / itel (XOS / HiOS)**: Phone Master *Auto-start Management* ON, Battery → *Unrestricted*, Power Marathon OFF, locked in Recents.

---

## 6. Battery Usage Estimate (`< 5% / hour`) & Measurement Method

### Estimated Consumption Profile (Typical 4,500–5,000 mAh Phone, Screen Off)
| Trip Phase | Polling Spec | Estimated Drain |
| :--- | :--- | :--- |
| `> 10 km` from stop (~85% of a 3-hr highway trip) | `30 s` `BALANCED_POWER_ACCURACY`, CPU asleep between fused batches, no WakeLock held | **~1.5% – 2.5% / hr** |
| `2 km – 10 km` from stop | `10 s` `BALANCED_POWER_ACCURACY` | **~3.0% – 4.0% / hr** |
| `<= 2 km` final approach (~5–10 min) | `1.5 s` `HIGH_ACCURACY` GPS | **~6% – 8% / hr** (amortized `< 0.8%` per trip) |
| **Blended 3-hour Dhaka–Highway Trip** | Adaptive | **~2.5% – 4.2% / hr average (under 5%/hr)** |

*Note: These figures are engineering estimates based on adaptive fused-location duty cycling (`30 s` balanced vs continuous `1 s` GPS). Before Play Store launch, verify on target hardware using:*
```bash
adb shell dumpsys batterystats --reset
# Run 1-hour real or mock trip with screen off, then:
adb shell dumpsys batterystats com.destinationalarm.app
```

---

## Voice Announcements & Audio Routing Checklist

See the dedicated checklist and raw audio replacement guide in [`docs/VOICE_ASSETS.md`](docs/VOICE_ASSETS.md) covering missing Bangla TTS fallback, muted volume/DND, Bluetooth headphones, incoming call interruption, and locked-screen/process-death recovery.
