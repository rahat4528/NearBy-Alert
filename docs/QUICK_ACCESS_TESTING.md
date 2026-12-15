# Quick-Access Surfaces Manual Testing Matrix

Use this checklist before tagging a release to verify the **Home-Screen Glance Widget**, **Quick Settings Tile**, **Launcher Shortcuts**, and **shared `TripControlUseCase`** across Android 12–15+ OEM devices.

> **Important**: Never invent battery or latency numbers. Record actual real-device measurements in the `[MEASURE ME]` slots below.

## 1. Prerequisites

- App installed from a clean debug or release build with at least **3 saved favorites** (e.g., *Home*, *Office*, *University*).
- Permissions tested in both **granted** (Fine + Background Location + Notifications) and **denied** states.
- Android Studio / `adb` connected for logcat and process-kill testing.

---

## 2. Home-Screen Widget (Jetpack Glance)

| # | Scenario | Steps | Expected Result | Pass / Fail |
|---|----------|-------|-----------------|-------------|
| W1 | Add & Resize (Small -> Medium) | Long-press launcher -> Widgets -> add **NearBy Alert**. Resize between smallest (`2x2`) and wider (`4x2`). | Small layout shows up to 2 favorite buttons + concise spacing; Medium shows up to 3 favorites cleanly without text truncation. | [ ] |
| W2 | Light & Dark Theme | Toggle system Dark Theme ON/OFF while viewing idle and active widget states. | Surface, text, and button contrast switch cleanly using M3 light/dark Glance schemes. | [ ] |
| W3 | English / Bangla Switching | Switch app language between **English** and **বাংলা**, then tap home button or refresh. | Favorite labels, distance units (`কিমি` / `মি`), button copy (`বাতিল`, `অবশিষ্ট`), and statuses render in the selected language. | [ ] |
| W4 | One-Tap Start (Idle) | Tap favorite button (e.g., *Home*) on idle widget with permissions + GPS ON. | Service starts with last-used radius; widget flips to Active UI showing destination name, status, remaining distance, and **Cancel** button. On Android 14+/OEM restrictions, fallback opens `MainActivity` -> starts tracking automatically. | [ ] |
| W5 | Tap Body -> Open App | During active trip, tap widget header/distance area (outside **Cancel** button). | Opens `ActiveTrackingScreen` inside app directly. | [ ] |
| W6 | One-Tap Cancel (Active) | Tap **Cancel** button on active widget. | `TrackingForegroundService` stops, backup geofence + watchdog cancel, persistent notification clears, widget immediately reverts to Idle favorites list. | [ ] |
| W7 | Permissions-Missing State | Revoke location permission in system Settings. Refresh or tap widget. | Widget shows clear **Permissions needed** prompt + action button that opens **Onboarding**. | [ ] |
| W8 | GPS Off Fallback | Turn device Location/GPS OFF, tap a favorite on idle widget. | Opens Home screen (`MainActivity`) instead of failing silently; GPS health banner guides user to enable GPS. | [ ] |
| W9 | Throttled `~30s` Updates | Observe logcat / mock-GPS updates moving every 1s during active trip. | Widget UI refreshes on state transitions (`TRACKING` -> `APPROACHING` -> `TRIGGERED`) and roughly every `30s` (not on every 1s fix), with no extra wake locks. | [ ] |
| W10 | Post-Crash / Force-Stop Reconciliation | Start trip, then run `adb shell am force-stop com.destinationalarm.app` or simulate process death; tap app icon or observe widget refresh. | Stale Room active destination does **not** show active "Tracking" on widget/tile once OS kills service; widget reconciles to Idle with resume/favorites state. | [ ] |

---

## 3. Quick Settings Tile (`TripQuickSettingsTileService`)

| # | Scenario | Steps | Expected Result | Pass / Fail |
|---|----------|-------|-----------------|-------------|
| T1 | Add Tile Prompt (`SettingsScreen`) | Open **Settings -> Add Quick Settings Tile** on Android 13+ (API 33+) and Android < 13. | API 33+ opens system `requestAddTileService` dialog and places tile cleanly; API < 13 shows manual Edit Quick Settings instructions. | [ ] |
| T2 | Unavailable State | Revoke location permission or disable GPS, pull down Quick Settings. | Tile shows `STATE_UNAVAILABLE` with clear missing-permission/GPS subtitle; tapping opens Onboarding/App. | [ ] |
| T3 | Inactive State -> One-Tap Start | Pull down Quick Settings with permissions + GPS ON and 1+ favorite saved. | Tile shows `STATE_INACTIVE` (`Set destination` / top favorite). Tapping starts trip to top favorite (or opens Picker/Home if no favorites exist) and updates tile to `STATE_ACTIVE`. | [ ] |
| T4 | Active State (Unlocked) -> Confirm Cancel | Pull down Quick Settings during active trip on **unlocked** phone, tap active tile. | Displays confirmation dialog before cancelling; tapping **Stop tracking** cancels trip, geofence, watchdog, and resets tile + widget. | [ ] |
| T5 | Active State (Locked) -> `unlockAndRun` | Lock phone (`Power`), pull down Quick Settings on lock screen, tap active tile. | Prompts device unlock (`unlockAndRun`); does NOT silently cancel while locked; after unlocking, shows confirmation dialog and cancels cleanly. | [ ] |

---

## 4. Dynamic Launcher Shortcuts

| # | Scenario | Steps | Expected Result | Pass / Fail |
|---|----------|-------|-----------------|-------------|
| S1 | Top 3 Sync | Save/remove favorites in Home or Picker, long-press **NearBy Alert** launcher icon. | Up to 3 top favorites appear as dynamic shortcuts with localized labels (`Start <Favorite>`). | [ ] |
| S2 | Shortcut Start | Tap one dynamic favorite shortcut on launcher menu. | Launches `MainActivity` -> invokes `TripControlUseCase.startTrip` with last-used radius -> opens `ActiveTrackingScreen` (or Onboarding/Home if permissions/GPS missing). | [ ] |
| S3 | Deleted Favorite Cleanup | Delete or un-favorite a destination shown in shortcuts, long-press launcher icon again. | Deleted destination disappears from launcher shortcuts immediately. | [ ] |

---

## 5. Battery Overhead Verification (`[MEASURE ME]`)

Measure whether throttled widget/tile syncing adds measurable drain during an active 60-minute trip (screen off, MIUI/OneUI/Pixel test):

1. Capture baseline `dumpsys batterystats` following [BATTERY_BENCHMARK.md](BATTERY_BENCHMARK.md) **without** a widget pinned on the home screen (3 runs).
2. Pin Medium **NearBy Alert** widget + Quick Settings tile and repeat the identical 60-minute scripted route (3 runs).
3. Record delta below:

| Condition | Avg Battery Drain / Hour | Wakeups / Hour (Glance/Tile) | Notes |
|-----------|--------------------------|-------------------------------|-------|
| Active trip, no widget/tile placed | `[MEASURE ME]` | `[MEASURE ME]` | |
| Active trip, Medium widget + QS tile active | `[MEASURE ME]` | `[MEASURE ME]` | Target: no measurable excess drain beyond baseline |
