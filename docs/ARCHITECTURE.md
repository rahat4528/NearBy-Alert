# Architecture — NearBy Alert

NearBy Alert (`com.destinationalarm.app`) spans 3 Gradle modules (`:app`, `:shared`, `:wear`) built around strict unidirectional dependencies so **all mathematical, trigger, duty-cycling, deduplication, Wear protocol, and Bangla formatting logic lives in pure Kotlin** (`app/.../domain/` and `:shared`) with zero Android framework imports, enabling fast JVM verification alongside isolated hardware/OS reliability layers.

---

## 1. Layers, Packages & Build Isolation

```mermaid
flowchart TB
    subgraph UI["UI Layer (Jetpack Compose Material 3 + ViewModels)"]
        Home["HomeScreen & HomeViewModel"]
        Picker["DestinationPickerScreen & MapProvider"]
        TrackingUI["ActiveTrackingScreen"]
        AlarmUI["AlarmActivity (Lock Screen)"]
        Settings["Settings / Onboarding / Keep It Working"]
    end

    subgraph Service["Android Runtime & Reliability Layer"]
        TrackSvc["TrackingForegroundService"]
        AlarmSvc["AlarmPlaybackService"]
        VoicePlay["AlarmVoicePlayer (TTS + NoOp in release / debug res/raw)"]
        GeoMgr["GeofenceManager & GeofenceReceiver"]
        Watchdog["TrackingWatchdogWorker + BootReceiver"]
        ActRec["ActivityRecognitionManager & Receiver"]
        StopWorker["CommunityStopSyncWorker"]
    end

    subgraph Data["Offline-First Data Layer"]
        RoomDB["Room AppDatabase (destinations, cached_geocodes, community_stops, pending_stop_actions)"]
        DS["Preferences DataStore (AppSettings & Voice state)"]
        StopRepo["StopRepositoryImpl"]
        Supa["OkHttpSupabaseStopService + Anonymous Auth"]
        Geo["CompositeGeocodingProvider (Offline Hubs + Cache + Nominatim)"]
    end

    subgraph Domain["Pure Kotlin Domain Layer (Zero Android Deps)"]
        Trigger["AlarmTriggerEngine & DistanceCalculator"]
        Policy["LocationPolicy (Safety Ceiling & Hysteresis)"]
        Dedup["StopDeduplicator & StopSyncPlanner"]
        Bangla["NumberToBanglaFormatter & VoiceScheduler"]
        Health["TrackingHealthEvaluator & AlarmEscalationPolicy"]
    end

    subgraph Variants["Build-Type Source Sets"]
        DebugSrc["src/debug: RoomTripRecorder + DebugTripDatabase + CSV/GPX Exporter"]
        ReleaseSrc["src/release: NoOpTripRecorder"]
    end

    UI --> Service
    UI --> Data
    Service --> Domain
    Service --> Data
    Data --> Domain
    Service --> Variants
    StopRepo --> RoomDB
    StopRepo --> Supa
```

---

## 2. Tracking Service Runtime Sequence

```mermaid
sequenceDiagram
    participant U as Passenger / UI
    participant TFS as TrackingForegroundService
    participant ARM as ActivityRecognitionManager
    participant POL as LocationPolicy
    participant ENG as AlarmTriggerEngine
    participant VOICE as AlarmVoicePlayer
    participant APS as AlarmPlaybackService
    participant GEO as GeofenceManager

    U->>TFS: Start tracking destination (radius R)
    TFS->>GEO: Register independent Play Services Geofence
    TFS->>ARM: Start Transition API (IN_VEHICLE, STILL, WALKING, BICYCLE)
    TFS->>POL: Initial evaluate (distance = null)
    POL-->>TFS: INITIAL_ACQUISITION (3s, HIGH_ACCURACY)

    loop Each GPS fix or Activity transition
        TFS->>ENG: evaluate(fix, config, triggerState)
        alt accuracy <= 0 or accuracy > 100m
            ENG-->>TFS: Ignored (POOR_ACCURACY), streak kept
        else Valid fix
            TFS->>POL: evaluate(dist, R, speed, activity, acc, dt)
            POL-->>TFS: Updated interval, priority, mode
            TFS->>TFS: Re-register FusedLocation request if spec changed
            TFS->>VOICE: Evaluate threshold crossing (2km, 1km, 500m, 200m)
            opt Approaching threshold crossed
                VOICE-->>U: Speak Bangla/English cue via TTS over USAGE_ALARM (if voice data ready)
            end
            opt FinalAlarm (2nd consecutive fix in radius)
                TFS->>APS: Start foreground AlarmPlaybackService
                APS->>VOICE: Speak arrival cue while ducking siren (0.25x)
                APS-->>U: Full-screen lock-screen AlarmActivity + Siren + Vibration
                TFS->>TFS: Stop GPS polling, geofence & watchdog (fired once)
            end
        end
    end
```

---

## 3. Trigger Logic Flow (`AlarmTriggerEngine`)

```mermaid
flowchart TD
    Fix["New LocationFix (lat, lng, accuracy, speed, timestamp)"] --> ValidCoord{"Valid coordinates?"}
    ValidCoord -- "No" --> IgnoredCoord["Ignore fix (INVALID_COORDINATES)"]
    ValidCoord -- "Yes" --> AlreadyFired{"hasFiredFinalAlarm?"}
    AlreadyFired -- "Yes" --> IgnoreDone["Ignore fix (ALREADY_TRIGGERED, once-only lock)"]
    AlreadyFired -- "No" --> AccCheck{"0 < accuracy <= 100 m?"}
    AccCheck -- "No" --> IgnoreAcc["Ignore poor fix (streaks preserved)"]
    AccCheck -- "Yes" --> DistCalc["Compute Haversine straight-line distance d"]
    DistCalc --> InRadius{"d <= radiusMeters?"}

    InRadius -- "Yes" --> IncStreak["consecutiveInRadiusCount += 1"]
    IncStreak --> TwoFixes{"consecutiveInRadiusCount >= 2?"}
    TwoFixes -- "Yes" --> FireFinal["Emit FinalAlarm (once per trip)"]
    TwoFixes -- "No" --> WarnCheck

    InRadius -- "No" --> ResetStreak["Reset consecutiveInRadiusCount = 0"]
    ResetStreak --> WarnCheck{"Already warned?"}
    WarnCheck -- "Yes" --> EmitNone["Emit None"]
    WarnCheck -- "No" --> FastCheck{"speed * 60s > R and d <= R + speed * 60s?"}
    FastCheck -- "Yes" --> FireFast["Emit ApproachingWarning (FAST_BUS_SPEED_LOOKAHEAD)"]
    FastCheck -- "No" --> DoubleCheck{"Pre-warning on and d <= 2 * R?"}
    DoubleCheck -- "Yes" --> FireNear["Emit ApproachingWarning (DOUBLE_RADIUS_PROXIMITY)"]
    DoubleCheck -- "No" --> EmitNone
```

---

## 4. Offline-First & Sync Flow (`StopRepositoryImpl`)

```mermaid
flowchart LR
    Settings{"communityStopsEnabled == true?"}
    Search["Picker Search / Map View"] --> RoomCache["Room community_stops (Always Offline Ready)"]
    Settings -- "False" --> SkipNet["0 Bytes Sent / Cancel WorkManager"]
    Settings -- "True" --> SyncPlan{"Supabase keys present & region stale (>=15m)?"}

    SyncPlan -- "No / Offline" --> RoomCache
    SyncPlan -- "Yes" --> PostGIS["POST /rest/v1/rpc/stops_in_bbox (bbox + since_updated_at)"]
    PostGIS -- "Success" --> Reconcile["StopSyncPlanner.reconcileStops (remove HIDDEN, keep pending flags)"]
    PostGIS -- "Network Error" --> FailSafe["Return Offline Fallback (Never blocks tracking/alarm)"]
    Reconcile --> RoomCache

    Suggest["Passenger Suggest / Confirm / Report"] --> Dedup["StopDeduplicator (150m + >=0.55 similarity check)"]
    Dedup -- "Duplicate" --> Reject["Reject Locally Before Upload"]
    Dedup -- "Unique" --> TrySend{"Online?"}
    TrySend -- "Yes" --> RemoteWrite["Anonymous Auth JWT -> Supabase RPC / RLS Table"]
    TrySend -- "No / Transient Error" --> Queue["Insert pending_stop_actions + Schedule WorkManager (Exponential Backoff)"]
    Queue --> Worker["CommunityStopSyncWorker (CONNECTED + BatteryNotLow) -> ID Remap local-* to UUID"]
    Worker --> RoomCache
```

---

## 5. Multi-Layer Alarm Reliability Architecture

```mermaid
flowchart TB
    TripStart["Active Destination Persisted in Room"] --> Layer1
    TripStart --> Layer2
    TripStart --> Layer3
    TripStart --> Layer4

    Layer1["Layer 1: TrackingForegroundService (START_STICKY, type=location, LocationPolicy adaptive polling)"]
    Layer2["Layer 2: GeofenceManager (Play Services GeofencingClient ENTER backup)"]
    Layer3["Layer 3: Watchdog (WorkManager 15m + AlarmManager 5m heartbeat)"]
    Layer4["Layer 4: BootCompletedReceiver (Restore trip after reboot)"]

    Layer3 -->|"OS killed service"| Revive{"Android allows FGS restart?"}
    Layer4 --> Revive
    Revive -- "Yes" --> Layer1
    Revive -- "Blocked (Android 12+ BG limit)" --> HonestAlert["Post Tap-to-Resume Notification + Red Home Banner"]

    Layer1 -->|"2 consecutive in-radius fixes"| Wake["AlarmPlaybackService (USAGE_ALARM, optional <=5s ramp -> 60s escalation, Vibration, Voice, Lock-Screen Activity)"]
    Layer2 -->|"Backup trigger if FGS stalled"| Wake
```

---

## 6. Optional Wear OS Companion Sequence (`Phone -> Watch -> Stop -> Phone`)

```mermaid
sequenceDiagram
    participant TFS as Phone TrackingForegroundService
    participant WB as PlayServicesWearBridge
    participant DL as Wearable Data Layer (Capability / Message / DataClient)
    participant WLS as Watch WearAlertListenerService
    participant WUI as Watch UI + WearHapticController
    participant APS as Phone AlarmPlaybackService + WearPhoneListenerService

    TFS->>WB: notifyTripStarted(tripId, dest, R)
    WB->>DL: getCapability("nearby_alert_wear_companion")
    alt No capable watch connected or Alert My Watch OFF
        WB-->>TFS: No-op immediately (phone runs normally)
    else Watch connected
        DL->>WLS: MessageClient /nearby/v1/event/trip_started + Ongoing DataItem
        WLS->>WUI: Post OngoingActivity (TRACKING)

        loop Throttled ~5s GPS updates
            TFS->>WB: notifyOngoingDistance(remainingMeters)
            WB->>DL: DataClient /nearby/v1/data/trip_state
            DL->>WUI: Update distance left on watch
        end

        TFS->>WB: notifyApproaching(remainingMeters)
        WB->>DL: MessageClient /nearby/v1/event/approaching (with short backoff)
        DL->>WLS: WearEventDeduplicator -> APPROACHING
        WLS->>WUI: Double-tap haptic pulse + Approaching Ongoing status

        TFS->>APS: Trigger primary phone alarm (always independent)
        TFS->>WB: notifyArrived(remainingMeters)
        DL->>WLS: MessageClient /nearby/v1/event/arrived
        WLS->>WUI: Escalating USAGE_ALARM vibration + Wake WearMainActivity

        WUI->>DL: Passenger taps STOP -> /nearby/v1/cmd/stop
        WUI->>WUI: Stop wrist vibration & cancel notification immediately
        DL->>APS: WearPhoneListenerService -> ACTION_STOP_ALARM -> clear trip
    end
```
