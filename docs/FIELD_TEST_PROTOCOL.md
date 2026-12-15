# Dhaka Bus Field-Test Protocol (`FIELD_TEST_PROTOCOL.md`)

Use this protocol to collect real-world GPS, battery, and alarm reliability telemetry on buses in Bangladesh using the **debug build** (without modifying any app code).

---

## 1. Before Boarding (Preparation)

1. Install a **debug** APK (`./gradlew assembleDebug` or download the CI debug artifact from GitHub Actions).
2. Open **Settings → Debug: Trip Recorder & Log** and switch **Record Field Trips (Debug Only)** **ON** *(off by default)*.
3. Confirm device settings match real passenger usage:
   - Complete **Reliability Setup** permissions.
   - Follow **Keep It Working** steps for the test phone's brand (or intentionally test default OEM behavior and note it in the table below).
4. Record the starting state before starting tracking:
   - Phone brand & model (e.g., *Redmi Note 12*, *Samsung A15*, *Infinix Hot 30*)
   - Android & ROM version (e.g., *Android 14 / HyperOS 1.0*)
   - Starting battery percentage (e.g., `84%`)
   - Screen state plan (*Screen off in pocket*, *Screen off on lap*, or *Screen on*)
   - Sound mode (*Silent / Vibrate / Ringing*)

---

## 2. During the Bus Ride

1. Tap **Set Destination**, pick the target stop (e.g., *Farmgate*, *Shahbagh*, *Uttara House Building*, or highway stop), choose a radius (`500 m` or `300 m`), and tap **Set Destination Alarm**.
2. Lock the screen and place the phone in your pocket (avoid waking the screen repeatedly so battery measurements stay realistic).
3. Observe:
   - Did the **Approaching** notification fire early?
   - Did the **full-screen wake-up alarm** turn on the screen and play/vibrate over the lock screen?
   - What was your physical landmark when the alarm rang?
4. Tap **I'm Awake / Stop Alarm** (or test **Snooze 1 min** first) once satisfied.

---

## 3. After Alighting (Export & Generate Charts)

1. Open **Settings → Debug: Trip Recorder & Log**.
2. Tap the completed trip and press **Export CSV** (and optionally **Export GPX**), sharing to Drive/Email/ADB/laptop.
3. Record the ending battery percentage immediately after stopping the trip.
4. Generate charts & Markdown summary locally:
   ```bash
   pip install -r tools/requirements.txt
   python tools/report.py path/to/trip_*.csv --out docs/field-tests
   ```
5. Review `docs/field-tests/SUMMARY.md` and the generated PNG plots, then record a row in the Results Log below.

---

## 4. Field-Test Results Log (`N = 0` Trips Recorded Yet)

> **Strict Rule**: Never invent numbers. Replace `[MEASURE ME]` only with telemetry produced from your real/simulated trip CSVs via `python tools/report.py docs/field-tests/*.csv --out docs/field-tests` and `adb shell dumpsys batterystats`. Always distinguish **Real Ride** vs. **Simulated (Mock GPS)** and format prose summaries as `"Measured on <phone>, Android <x>, <N> trips, <date>"`. If `N` is small (e.g., `N = 3`), label it explicitly (*"3 trips, early results"*).

| Ride # | Device & Brand | Android / ROM | Date | Route & Type (`Real Ride` / `Simulated`) | Duration | Target Radius | Alarm Lead Distance | Alarm Lead Time | GPS Fixes Missed / Rejected | Battery Used (`%/hr`) | Notes (OEM Behavior / Failures) |
| :---: | :--- | :--- | :--- | :--- | ---: | ---: | ---: | ---: | ---: | ---: | :--- |
| 1 | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |
| 2 | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |
| 3 | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` | `[MEASURE ME]` |

---

## 5. Known Issues & Verification Links

- **Known issues reported / guarded before field rides**:
  1. Play Services Geofencing minimum (`150 m`) previously risked premature final alarms on `< 100 m` stops -> guarded by `BackupGeofencePolicy` (`BOOST_TRACKING_AND_APPROACHING`) + `< 100 m` accuracy notice.
  2. Late alarms, GPS gaps (`> 45 s`), or OEM kills observed during physical rides will be logged here with exact root cause and code/guide changes.
- **How to verify**: Save exported trip CSVs inside `docs/field-tests/` and run `python tools/report.py docs/field-tests/*.csv --out docs/field-tests`.
