# ADR 0002: Foreground Location Service Paired with Backup Geofence & Watchdog Recovery

- **Status**: Accepted
- **Date**: 2026-12-11
- **Context**: Target devices in Bangladesh rely heavily on Xiaomi MIUI/HyperOS, Oppo ColorOS, Vivo Funtouch, Realme UI, Samsung One UI, and Infinix/Tecno XOS—many of which aggressively kill background services or throttle GPS when the screen is locked in a pocket. Relying on Geofencing alone suffers from Android latency under Doze, while relying on a foreground service alone cannot self-heal if an OEM ROM force-stops the process.
- **Options Considered**:
  1. **Geofencing API only**: Low overhead, but OS batching in Doze can delay `GEOFENCE_TRANSITION_ENTER` by several minutes—fatal when a bus passes a small `100 m–300 m` stop.
  2. **Foreground service only**: Responsive polling, but vulnerable to aggressive OEM task killers or swipe-from-recents termination.
  3. **Layered defense (`TrackingForegroundService` + `GeofenceManager` + `TrackingWatchdogWorker` + `BootCompletedReceiver`)**: Active adaptive tracking, independent OS geofence trigger, 15-min WorkManager + 5-min AlarmManager heartbeat, reboot restoration, and honest failure surfacing.
- **Decision**: Choose Option 3. When Android 12+ blocks background FGS restart after a reboot/kill, post a high-priority `"Tap to resume your trip"` notification and render a red `"TRACKING STOPPED"` warning card on `HomeScreen` so the passenger is never misled.
- **Consequences**: Slightly higher complexity across broadcast receivers and foreground notification state sync, in exchange for graceful survival against process death and full transparency if tracking stops.
