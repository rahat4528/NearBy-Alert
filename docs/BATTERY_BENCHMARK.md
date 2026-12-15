# Battery Benchmark Protocol: Fixed-Interval vs. Adaptive Activity-Aware Tracking

This document defines a repeatable procedure to measure whether `LocationPolicy` (activity-aware, speed-aware duty cycling) reduces battery drain compared to fixed-interval high-accuracy polling **without delaying or missing wake-up alarms**.

> All observed benchmark values are marked `[MEASURE ME]` until measured on real hardware following the steps below.

---

## 1. Test Variants

Run **at least 3 complete trials** for each mode on the **same physical Android device**, along the **exact same route** (or identical scripted GPS replay), with the **screen off**:

| Variant | Location Strategy | Geofencing Backup | Screen State | Minimum Runs |
| :--- | :--- | :--- | :--- | :--- |
| **Control (Fixed Interval)** | Fixed `1,500 ms` `PRIORITY_HIGH_ACCURACY` polling throughout the entire trip | Enabled | Off (`KEYCODE_POWER` / pocket) | 3 |
| **Treatment (Adaptive Policy)** | `LocationPolicy` (`INITIAL_ACQUISITION`, `HIGH_PRECISION_APPROACH`, `BALANCED_MOVING`, `RELAXED_FAR_STILL`, `STALE_RECOVERY`) + Activity Recognition transitions | Enabled | Off (`KEYCODE_POWER` / pocket) | 3 |

*(Note: To isolate the control baseline temporarily in a debug build for A/B benchmarking, pin `intervalMs = 1_500L` and `useHighAccuracy = true` in `TrackingForegroundService`, or compare tag/commit before `feat/activity-aware-location-policy` against `feat/activity-aware-location-policy` using the exact same APK build type.)*

---

## 2. Device & Pre-Run Standardization

1. **Same phone & OS build**: Record OEM, model, Android version, and kernel/play-services version once and keep constant across all 6+ runs.
2. **Charge & starting state**:
   - Start every run between **80% and 100%** battery (avoid thermal throttling during charging; wait 10 minutes after unplugging).
   - Enable Airplane-safe / Wi-Fi consistent state (e.g., mobile data off for pure offline GPS test, or LTE enabled consistently across all runs).
   - Close all background apps and disable adaptive battery OEM killers using the in-app **Keep It Working** steps so the OS does not kill either variant mid-run.
   - Revoke/grant permissions identically across runs (`ACCESS_FINE_LOCATION`, `ACCESS_BACKGROUND_LOCATION`, `POST_NOTIFICATIONS`, and for the adaptive runs test both `ACTIVITY_RECOGNITION` granted and optionally denied in an extra ablation run).
3. **Debug Trip Recorder enabled**: Turn **Trip Recorder** ON inside debug Settings so every fix, interval gap, battery %, lead time, and lead distance is recorded locally for `tools/report.py`.

---

## 3. Scripted Route Option (Repeatable Desk / Lab Bench) vs. Live Bus Route

To remove traffic variance on a desk before field confirmation, replay a **recorded GPX/CSV bus trip** (such as an Uttara -> Farmgate or Gazipur -> Motijheel run, >= 45–60 minutes) via Mock Location Provider / Android Studio Extended Controls / `adb` mock-location feeder while the phone is **on battery power** (wireless `adb` over TCP/IP so USB charging does not mask drain):

```powershell
# Connect over Wi-Fi ADB while phone is unplugged from USB charger:
adb tcpip 5555
adb connect <DEVICE_IP>:5555
# Verify battery is discharging (AC/USB powered = false):
adb shell dumpsys battery | Select-String "USB powered|AC powered|level|temperature"
```

---

## 4. Exact Measurement Commands (`batterystats` + Perfetto)

### Step A — Reset Battery Stats Before Starting the Trip

```powershell
# Clear previous batterystats history so only this trip is measured:
adb shell dumpsys batterystats --reset
```

### Step B — Start Trip & Lock Screen

1. Pick the identical destination and radius (`500 m`).
2. Tap **Start Tracking** in NearBy Alert.
3. Wait for the first GPS fix, record the exact start timestamp and battery `%`.
4. Immediately turn the **screen OFF** (press power key) and leave the phone untouched/in-pocket until arrival.

*(Optional — Perfetto CPU/GPS wakeup trace for a 5–10 minute sub-window of a run):*

```powershell
# Record a Perfetto trace covering power, sched, freq, idle, and location wakelocks:
adb shell perfetto -o /data/misc/perfetto-traces/nearby_adaptive.pftrace --time 300s `
  power sched freq idle workq
```

Then pull the trace to analyze GPS wakeups and CPU active time in <https://ui.perfetto.dev>:

```powershell
adb pull /data/misc/perfetto-traces/nearby_adaptive.pftrace docs/field-tests/
```

### Step C — Collect Data Immediately After Arrival / Alarm Stop

```powershell
# 1. Dump full batterystats (human-readable + per-app power estimate):
adb shell dumpsys batterystats com.destinationalarm.app > docs/field-tests/batterystats_run.txt

# 2. Check GPS active time, sensor wakeups, wakelock time, and estimated mAh:
adb shell dumpsys batterystats --charged com.destinationalarm.app | Select-String -Pattern "GPS|Wakelock|Sensor|Estimated power|Foreground service|Computed drain" -Context 1,2

# 3. Reset USB/battery state check (verify no cable plugged during test):
adb shell dumpsys battery
```

Export the recorded trip CSV from NearBy Alert's **Trip Log** screen and generate the trip charts:

```powershell
python tools/report.py path/to/exported_trip.csv --out-dir docs/field-tests/run_output
```

---

## 5. Metrics to Extract per Run

For each run, compute:
- **Battery Drain Rate (`%/hr`)**: `(Battery_start_% - Battery_end_%) / Duration_hours`
- **Computed Power (`mAh` & `mAh/hr`)**: App UID line under `Estimated power use (mAh)` in `dumpsys batterystats --charged`
- **GPS Active Ratio (`%`)**: `GPS active time / Total trip duration` from `dumpsys batterystats`
- **Wakeups / min**: `AlarmManager` / `WorkManager` / location callback wakeups divided by duration minutes
- **Alarm Safety**:
  - **Lead Distance (`m`)**: Distance to stop when the Final Alarm fired (target: `<= radius` and `>= 0 m` before passing stop)
  - **Lead Time (`s`)**: Time from Final Alarm until passing closest point to stop
  - **Missed Alarm?**: Yes / No (must be **No** across all runs)

---

## 6. Benchmark Results Table

Record **device details** once here before filling the rows:
- Device Model & Brand: `[MEASURE ME]`
- Android Version / Security Patch: `[MEASURE ME]`
- Battery Health / Design Capacity (`mAh`): `[MEASURE ME]`
- Route / Script Length (`km` & duration): `[MEASURE ME]`

### Per-Run Log

| Mode | Run # | Date | Duration (min) | Activity Perm | Battery Start -> End (%) | Drain Rate (%/hr) | Batterystats App Drain (mAh) | GPS Active Time (min) | Avg Fix Interval (s) | Alarm Lead Distance (m) | Alarm Lead Time (s) | Missed Alarm? | Notes |
| :--- | :---: | :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :---: | :--- |
| Fixed Interval (1.5s) | 1 | `[MEASURE ME]` | `[MEASURE ME]` | N/A | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| Fixed Interval (1.5s) | 2 | `[MEASURE ME]` | `[MEASURE ME]` | N/A | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| Fixed Interval (1.5s) | 3 | `[MEASURE ME]` | `[MEASURE ME]` | N/A | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| Adaptive Policy | 1 | `[MEASURE ME]` | `[MEASURE ME]` | Granted | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| Adaptive Policy | 2 | `[MEASURE ME]` | `[MEASURE ME]` | Granted | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| Adaptive Policy | 3 | `[MEASURE ME]` | `[MEASURE ME]` | Granted | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | |
| Adaptive (Fallback) | 4 | `[MEASURE ME]` | `[MEASURE ME]` | **Denied** | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | Optional ablation verifying speed/distance-only fallback |

### Summary Comparison

| Metric | Fixed Interval (Mean ± SD, n>=3) | Adaptive Policy (Mean ± SD, n>=3) | Delta (%) |
| :--- | :---: | :---: | :---: |
| Battery Drain (`%/hr`) | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |
| App Computed Drain (`mAh`) | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |
| GPS Active Time (`min`) | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |
| Mean Alarm Lead Distance (`m`) | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |
| Missed Alarms (`count`) | `[MEASURE ME]` | `[MEASURE ME]` | `0 target` |

> **Current Benchmark Status (`N = 0` runs completed)**: No hardware battery logs or CSVs have been supplied yet. Once completed, cite results strictly in the form `"Measured on <phone>, Android <x>, <N> runs (<Mode>), <date>"`, archive raw `dumpsys batterystats` logs and Perfetto traces under `docs/field-tests/`, and verify trip metrics with `python tools/report.py docs/field-tests/*.csv --out docs/field-tests`.
