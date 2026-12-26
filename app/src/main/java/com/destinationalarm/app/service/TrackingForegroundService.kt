package com.destinationalarm.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.Build
import android.os.HandlerThread
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.data.health.SystemHealthMonitor
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.health.HealthIssueType
import com.destinationalarm.app.domain.health.HealthSeverity
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.recorder.RecordedTripEntry
import com.destinationalarm.app.domain.recorder.TripEntryType
import com.destinationalarm.app.domain.recorder.TripEventType
import com.destinationalarm.app.domain.recorder.TripRecorder
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.AlarmDispatcher
import com.destinationalarm.app.domain.tracking.AlarmTriggerEngine
import com.destinationalarm.app.domain.tracking.DutyCycleMode
import com.destinationalarm.app.domain.tracking.EtaCalculator
import com.destinationalarm.app.domain.tracking.LocationFix
import com.destinationalarm.app.domain.tracking.LocationPolicy
import com.destinationalarm.app.domain.tracking.LocationPolicyDecision
import com.destinationalarm.app.domain.tracking.LocationPolicyInput
import com.destinationalarm.app.domain.tracking.LocationPolicyState
import com.destinationalarm.app.domain.tracking.LocationPriorityTier
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.destinationalarm.app.domain.tracking.TriggerConfig
import com.destinationalarm.app.domain.tracking.TriggerEvent
import com.destinationalarm.app.domain.tracking.TriggerState
import com.destinationalarm.app.domain.trip.QuickAccessSyncGateway
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler
import com.destinationalarm.app.domain.voice.VoicePromptKind
import com.destinationalarm.app.domain.wear.WearBridge
import com.destinationalarm.app.ui.health.titleRes
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.Priority
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class TrackingForegroundService : Service() {
    @Inject lateinit var fusedLocationClient: FusedLocationProviderClient

    @Inject lateinit var destinationRepository: DestinationRepository

    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var sessionManager: TrackingSessionManager

    @Inject lateinit var alarmDispatcher: AlarmDispatcher

    @Inject lateinit var geofenceManager: GeofenceManager

    @Inject lateinit var watchdogScheduler: TrackingWatchdogScheduler

    @Inject lateinit var systemHealthMonitor: SystemHealthMonitor

    @Inject lateinit var tripRecorder: TripRecorder

    @Inject lateinit var activityRecognitionManager: ActivityRecognitionManager

    @Inject lateinit var alarmVoicePlayer: AlarmVoicePlayer

    @Inject lateinit var wearBridge: WearBridge

    @Inject lateinit var quickAccessSyncGateway: QuickAccessSyncGateway

    @Inject lateinit var tripControlUseCase: TripControlUseCase

    @Inject lateinit var alarmStateHolder: AlarmStateHolder

    @Inject lateinit var strings: AppStrings

    // One thread at a time: fixes, policy re-evaluation and trip start/stop all share the state below.
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))

    // Kept hot so the alarm decision never waits on (or fails because of) a DataStore read.
    @Volatile private var settings = AppSettings()
    private val triggerEngine = AlarmTriggerEngine()
    private val etaCalculator = EtaCalculator()
    private val locationPolicy = LocationPolicy()
    private val voiceScheduler = VoiceAnnouncementScheduler()

    private var handlerThread: HandlerThread? = null
    private var locationCallback: LocationCallback? = null
    private var healthMonitorJob: Job? = null
    private var activeDestination: Destination? = null
    private var triggerState = TriggerState()
    private var voiceSchedulerState = VoiceAnnouncementScheduler.SchedulerState()
    private var policyState = LocationPolicyState.INITIAL
    private var currentAppliedIntervalMs: Long? = null
    private var currentAppliedUseHighAccuracy: Boolean? = null
    private var lastNotificationUpdateMs: Long = 0L
    private var lastWidgetUpdateMs: Long = 0L
    private var trackingStartedMs: Long? = null
    private var gpsLostLogged: Boolean = false
    private var forceHighAccuracyBoost: Boolean = false

    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private val powerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    // stopSelf(id) is ignored when a newer start is on its way; plain stopSelf() would crash the app then.
    @Volatile private var latestStartId = 0

    @Volatile private var latestTripStartId = 0

    /** Raised by every stop; a start that began loading before it is stale. */
    @Volatile private var startGeneration = 0

    override fun onCreate() {
        super.onCreate()
        ensureTrackingChannel()
        handlerThread = HandlerThread("TrackingLocationThread").apply { start() }
        serviceScope.launch {
            settingsRepository.settings
                .catch { Log.w(TAG, "Settings unavailable, keeping last known values", it) }
                .collect { settings = it }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        // Written before latestStartId, which stopTrackingAndSelf() reads first.
        if (intent?.action in TRIP_START_ACTIONS) latestTripStartId = startId
        latestStartId = startId
        when (intent?.action) {
            ACTION_STOP -> {
                // Drop starts still loading, and queue behind one already running, so none outlives the stop.
                startGeneration++
                serviceScope.launch { stopTrackingAndSelf(startId) }
                return START_NOT_STICKY
            }
            ACTION_USER_STOP -> {
                // Must also clear the saved active alarm, or the next reboot revives a cancelled trip.
                // NonCancellable: cancelling the trip destroys this service, and with it serviceScope.
                serviceScope.launch(NonCancellable) { guarded("cancel trip") { tripControlUseCase.cancelTrip() } }
                return START_NOT_STICKY
            }
            ACTION_RE_EVALUATE_POLICY -> {
                serviceScope.launch { reEvaluatePolicyFromLastState() }
            }
            // startForegroundService() requires startForeground() on every path that uses it
            in TRIP_START_ACTIONS -> {
                val destId = intent?.getLongExtra(EXTRA_DESTINATION_ID, -1L) ?: -1L
                val boostRequested =
                    intent?.action == ACTION_BOOST_HIGH_ACCURACY ||
                        intent?.getBooleanExtra(EXTRA_FORCE_HIGH_ACCURACY, false) == true
                // A null intent is Android restarting a killed service, never a new trip.
                val isRecovery = intent == null || intent.getBooleanExtra(EXTRA_IS_RECOVERY, false)
                // Immediately enter foreground to satisfy Android 8+ requirements
                val enteredForeground =
                    startInForeground(
                        strings.get(R.string.notif_tracking_starting),
                        strings.get(R.string.tracking_waiting_gps),
                    )
                if (!enteredForeground) {
                    promptToResumeAndStop(destId)
                    return START_NOT_STICKY
                }
                val generation = startGeneration
                serviceScope.launch {
                    val destination =
                        // Recovery may only resume a trip that is still active, never one cancelled meanwhile.
                        if (destId > 0L && !isRecovery) {
                            destinationRepository.getDestinationById(destId)
                        } else {
                            destinationRepository.observeActiveAlarm().first()
                        }
                    if (generation != startGeneration) return@launch
                    if (destination == null) {
                        if (startId == latestTripStartId) stopTrackingAndSelf(startId)
                    } else {
                        beginTracking(
                            destination,
                            initialForceHighAccuracy = boostRequested,
                            isRecovery = isRecovery,
                        )
                    }
                }
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        healthMonitorJob?.cancel()
        stopLocationUpdates()
        handlerThread?.quitSafely()
        handlerThread = null
        serviceScope.cancel()
        // Otherwise the UI shows "live" and the watchdog believes a destroyed service is still tracking.
        sessionManager.updateState { it.copy(isTracking = false) }
        isServiceRunning = false
        super.onDestroy()
    }

    private fun beginTracking(
        destination: Destination,
        initialForceHighAccuracy: Boolean = false,
        isRecovery: Boolean = false,
    ) {
        if (isAlreadyTracking(destination)) {
            // Re-opening the trip screen or a watchdog race must not reset progress or silence the alarm.
            if (initialForceHighAccuracy) forceHighAccuracyBoost = true
            refreshTrackingNotification(destination)
            reEvaluatePolicyFromLastState()
            return
        }
        isServiceRunning = true
        activeDestination = destination
        triggerState = TriggerState()
        policyState = LocationPolicyState.INITIAL
        etaCalculator.reset()
        currentAppliedIntervalMs = null
        currentAppliedUseHighAccuracy = null
        lastWidgetUpdateMs = 0L
        trackingStartedMs = System.currentTimeMillis()
        gpsLostLogged = false
        forceHighAccuracyBoost = initialForceHighAccuracy
        if (!isRecovery) alarmDispatcher.clearAlerts()

        launchGuarded("trip setup") {
            voiceSchedulerState = settingsRepository.getVoiceSchedulerState(destination.id)
            if (tripRecorder.currentActiveTripId() == null) {
                tripRecorder.startTrip(destination)
            }
        }

        sessionManager.updateState {
            TrackingState(
                isTracking = true,
                destination = destination,
                status = TrackingStatus.TRACKING,
                trackingStartedTimestampMs = trackingStartedMs,
            )
        }

        geofenceManager.registerBackupGeofence(destination)
        watchdogScheduler.startWatchdog()
        activityRecognitionManager.startMonitoring()
        wearBridge.notifyTripStarted(
            tripId = destination.id,
            destinationName = destination.name,
            radiusMeters = destination.radiusMeters,
        )
        launchGuarded("quick access") {
            quickAccessSyncGateway.refreshQuickAccessSurfaces()
        }
        startHealthMonitorLoop()

        val initialDecision =
            locationPolicy.evaluate(
                input =
                    LocationPolicyInput(
                        distanceToDestinationMeters = null,
                        selectedRadiusMeters = destination.radiusMeters,
                        currentSpeedMps = 0f,
                        detectedActivity = sessionManager.trackingState.value.detectedActivity,
                        accuracyMeters = 999f,
                        timeSinceLastFixMs = 0L,
                    ),
                state = policyState,
            )
        policyState = initialDecision.updatedState
        applyLocationDecision(initialDecision)
        sessionManager.updateState {
            it.copy(
                locationTier = mapModeToTier(initialDecision.mode),
                policyMode = initialDecision.mode,
                policyIntervalMs = initialDecision.intervalMs,
                policyReason = initialDecision.reason,
            )
        }
        refreshTrackingNotification(destination)
    }

    private fun isAlreadyTracking(destination: Destination): Boolean {
        val current = activeDestination ?: return false
        val alarm = alarmStateHolder.state.value
        val alarmDied = triggerState.hasFiredFinalAlarm && !alarm.isRinging && !alarm.isSnoozed
        return isServiceRunning &&
            !alarmDied &&
            current.id == destination.id &&
            current.geoPoint == destination.geoPoint &&
            current.radiusMeters == destination.radiusMeters
    }

    private fun refreshTrackingNotification(destination: Destination) {
        val unit = settings.distanceUnit
        val radius = DistanceCalculator.formatRadiusLabel(destination.radiusMeters, unit)
        val state = sessionManager.trackingState.value
        val distance = state.remainingDistanceMeters?.let { DistanceCalculator.formatDistance(it, unit) }
        when {
            triggerState.hasFiredFinalAlarm ->
                updatePersistentNotification(
                    title = strings.get(R.string.notif_arrived_title, destination.name),
                    content = strings.get(R.string.notif_arrived_body, distance.orEmpty()),
                )
            distance == null ->
                updatePersistentNotification(
                    title = strings.get(R.string.notif_tracking_title, destination.name),
                    content = strings.get(R.string.notif_tracking_waiting, radius),
                )
            else ->
                updatePersistentNotification(
                    title = strings.get(R.string.notif_tracking_distance, destination.name, distance),
                    content =
                        strings.get(
                            R.string.notif_tracking_eta,
                            EtaCalculator.formatEta(state.etaSeconds),
                            radius,
                        ),
                )
        }
    }

    /** Location foreground start was refused (permission revoked or background restriction). */
    private fun promptToResumeAndStop(destinationId: Long) {
        serviceScope.launch(NonCancellable) {
            guarded("resume prompt") {
                val destination =
                    destinationRepository.getDestinationById(destinationId)
                        ?: destinationRepository.observeActiveAlarm().first()
                destination?.let {
                    WatchdogRecoveryHelper.postRecoveryPromptNotification(this@TrackingForegroundService, it.name)
                }
            }
            stopSelf(latestStartId)
        }
    }

    /** Runs optional work whose failure must never crash tracking or delay the alarm. */
    private fun launchGuarded(
        label: String,
        block: suspend () -> Unit,
    ) {
        serviceScope.launch { guarded(label, block) }
    }

    private suspend fun guarded(
        label: String,
        block: suspend () -> Unit,
    ) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Optional step failed: $label", e)
        }
    }

    private fun startHealthMonitorLoop() {
        healthMonitorJob?.cancel()
        healthMonitorJob =
            serviceScope.launch {
                while (isActive) {
                    val currentState = sessionManager.trackingState.value
                    val warnings =
                        systemHealthMonitor.evaluateTrackingHealth(
                            trackingState = currentState,
                            trackingStartedTimestampMs = trackingStartedMs,
                        )
                    sessionManager.updateState { it.copy(healthWarnings = warnings) }

                    val critical = warnings.firstOrNull { it.severity == HealthSeverity.CRITICAL }
                    val destName = activeDestination?.name.orEmpty()
                    if (critical != null) {
                        updatePersistentNotification(
                            title = strings.get(R.string.notif_health_title, strings.get(critical.type.titleRes)),
                            content = strings.get(R.string.notif_health_body, destName),
                        )
                    }

                    val hasGpsLoss =
                        warnings.any {
                            it.type == HealthIssueType.NO_GPS_FIX_TOO_LONG ||
                                it.type == HealthIssueType.GPS_DISABLED
                        }
                    if (hasGpsLoss && !gpsLostLogged) {
                        gpsLostLogged = true
                        tripRecorder.logEvent(
                            eventType = TripEventType.GPS_LOST,
                            batteryPercent = systemHealthMonitor.readBatteryPercent(),
                            serviceState = currentState.status.name,
                            note =
                                warnings.firstOrNull {
                                    it.type == HealthIssueType.NO_GPS_FIX_TOO_LONG ||
                                        it.type == HealthIssueType.GPS_DISABLED
                                }?.type?.name.orEmpty(),
                        )
                    }
                    reEvaluatePolicyFromLastState()
                    delay(20_000L)
                }
            }
    }

    private fun reEvaluatePolicyFromLastState() {
        val destination = activeDestination ?: return
        if (triggerState.hasFiredFinalAlarm) return
        val snapshot = sessionManager.trackingState.value
        val timeSinceLastFixMs =
            snapshot.lastValidFixTimestampMs?.let { ts ->
                (System.currentTimeMillis() - ts).coerceAtLeast(0L)
            } ?: 0L
        val decision =
            boostDecisionIfNeeded(
                locationPolicy.evaluate(
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = snapshot.remainingDistanceMeters,
                            selectedRadiusMeters = destination.radiusMeters,
                            currentSpeedMps = snapshot.speedMps ?: 0f,
                            detectedActivity = snapshot.detectedActivity,
                            accuracyMeters = snapshot.accuracyMeters ?: 999f,
                            timeSinceLastFixMs = timeSinceLastFixMs,
                        ),
                    state = policyState,
                ),
            )
        policyState = decision.updatedState
        applyLocationDecision(decision)
        sessionManager.updateState {
            it.copy(
                locationTier = mapModeToTier(decision.mode),
                policyMode = decision.mode,
                policyIntervalMs = decision.intervalMs,
                policyReason = decision.reason,
            )
        }
    }

    private fun mapModeToTier(mode: DutyCycleMode): LocationPriorityTier {
        return when (mode) {
            DutyCycleMode.INITIAL_ACQUISITION,
            DutyCycleMode.HIGH_PRECISION_APPROACH,
            DutyCycleMode.STALE_RECOVERY,
            -> LocationPriorityTier.NEAR_HIGH_ACCURACY
            DutyCycleMode.BALANCED_MOVING -> LocationPriorityTier.MID_BALANCED
            DutyCycleMode.RELAXED_FAR_STILL -> LocationPriorityTier.FAR_RELAXED
        }
    }

    @SuppressLint("MissingPermission")
    private fun applyLocationDecision(decision: LocationPolicyDecision) {
        if (!hasLocationPermission()) {
            sessionManager.updateState { it.copy(status = TrackingStatus.SIGNAL_WEAK) }
            updatePersistentNotification(
                title = strings.get(R.string.notif_tracking_paused),
                content = strings.get(R.string.health_location_permission_message),
            )
            return
        }
        val unchanged =
            currentAppliedIntervalMs == decision.intervalMs &&
                currentAppliedUseHighAccuracy == decision.useHighAccuracy &&
                locationCallback != null
        if (unchanged) return

        currentAppliedIntervalMs = decision.intervalMs
        currentAppliedUseHighAccuracy = decision.useHighAccuracy
        stopLocationUpdates()

        val priority =
            if (decision.useHighAccuracy) {
                Priority.PRIORITY_HIGH_ACCURACY
            } else {
                Priority.PRIORITY_BALANCED_POWER_ACCURACY
            }

        val request =
            LocationRequest.Builder(priority, decision.intervalMs)
                .setMinUpdateIntervalMillis(decision.minUpdateIntervalMs)
                .setWaitForAccurateLocation(false)
                .build()

        val callback =
            object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val location = result.lastLocation ?: return
                    // Keep the CPU awake until this fix is evaluated; the phone may be in deep sleep.
                    val wakeLock = acquireBriefWakeLock()
                    serviceScope.launch {
                        try {
                            handleLocationUpdate(location)
                        } finally {
                            wakeLock?.let { runCatching { if (it.isHeld) it.release() } }
                        }
                    }
                }
            }
        locationCallback = callback
        val looper = handlerThread?.looper ?: mainLooper
        fusedLocationClient.requestLocationUpdates(request, callback, looper)
    }

    private fun stopLocationUpdates() {
        locationCallback?.let { cb ->
            fusedLocationClient.removeLocationUpdates(cb)
        }
        locationCallback = null
    }

    private suspend fun handleLocationUpdate(location: Location) {
        val destination = activeDestination ?: return
        val fix =
            LocationFix(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else 999f,
                speedMetersPerSecond = if (location.hasSpeed()) location.speed else 0f,
                timestampMs = location.time.takeIf { it > 0L } ?: System.currentTimeMillis(),
                elapsedRealtimeMs = location.elapsedRealtimeNanos / 1_000_000L,
            )

        val settings = settings
        val config =
            TriggerConfig(
                target = destination.geoPoint,
                radiusMeters = destination.radiusMeters,
                enableDoubleRadiusPreWarning = settings.preWarningEnabled,
            )
        val evaluation = triggerEngine.evaluate(fix, config, triggerState)
        triggerState = evaluation.updatedState

        // Ring first. Everything below is bookkeeping that can be slow or fail.
        (evaluation.event as? TriggerEvent.FinalAlarm)?.let { event ->
            acquireBriefWakeLock()
            alarmDispatcher.dispatchFinalAlarm(
                destination = destination,
                distanceMeters = event.distanceMeters,
            )
        }

        val rawDistance =
            evaluation.distanceMeters ?: DistanceCalculator.haversineDistanceMeters(
                fix.point,
                destination.geoPoint,
            )
        val batteryPercent = systemHealthMonitor.readBatteryPercent()
        val triggerSummary =
            buildString {
                append("consec=").append(triggerState.consecutiveInRadiusCount)
                append(";preWarn=").append(triggerState.hasFiredApproachingWarning)
                append(";fired=").append(triggerState.hasFiredFinalAlarm)
                evaluation.ignoredReason?.let { append(";ignored=").append(it.name) }
            }
        val logServiceState =
            when {
                triggerState.hasFiredFinalAlarm -> TrackingStatus.ALARM_TRIGGERED.name
                triggerState.hasFiredApproachingWarning -> TrackingStatus.APPROACHING.name
                else -> TrackingStatus.TRACKING.name
            }
        launchGuarded("record fix") {
            tripRecorder.logFix(
                RecordedTripEntry(
                    tripId = 0L,
                    timestampMs = fix.timestampMs,
                    entryType = TripEntryType.FIX,
                    latitude = fix.latitude,
                    longitude = fix.longitude,
                    accuracyMeters = fix.accuracyMeters,
                    speedMps = fix.speedMetersPerSecond,
                    distanceToDestMeters = rawDistance,
                    batteryPercent = batteryPercent,
                    serviceState = logServiceState,
                    triggerState = triggerSummary,
                    note = evaluation.ignoredReason?.name.orEmpty(),
                ),
            )
        }

        if (evaluation.ignoredReason != null || evaluation.distanceMeters == null) {
            return
        }

        if (gpsLostLogged) {
            gpsLostLogged = false
            launchGuarded("record GPS recovery") {
                tripRecorder.logEvent(
                    eventType = TripEventType.GPS_RECOVERED,
                    latitude = fix.latitude,
                    longitude = fix.longitude,
                    accuracyMeters = fix.accuracyMeters,
                    speedMps = fix.speedMetersPerSecond,
                    distanceToDestMeters = evaluation.distanceMeters,
                    batteryPercent = batteryPercent,
                    serviceState = logServiceState,
                    triggerState = triggerSummary,
                )
            }
        }

        if (fix.speedMetersPerSecond > 0f) {
            etaCalculator.recordSpeed(fix.speedMetersPerSecond)
        }
        val etaSeconds =
            etaCalculator.estimateEtaSeconds(
                remainingDistanceMeters = evaluation.distanceMeters,
                instantaneousSpeedMps = fix.speedMetersPerSecond,
            )

        val prevFixTs = sessionManager.trackingState.value.lastValidFixTimestampMs
        val timeSincePrevFixMs =
            prevFixTs?.let { prev -> (fix.timestampMs - prev).coerceAtLeast(0L) } ?: 0L
        val policyDecision =
            boostDecisionIfNeeded(
                locationPolicy.evaluate(
                    input =
                        LocationPolicyInput(
                            distanceToDestinationMeters = evaluation.distanceMeters,
                            selectedRadiusMeters = destination.radiusMeters,
                            currentSpeedMps = fix.speedMetersPerSecond,
                            detectedActivity = sessionManager.trackingState.value.detectedActivity,
                            accuracyMeters = fix.accuracyMeters,
                            timeSinceLastFixMs = timeSincePrevFixMs,
                        ),
                    state = policyState,
                ),
            )
        policyState = policyDecision.updatedState
        if (!triggerState.hasFiredFinalAlarm) applyLocationDecision(policyDecision)

        val nextStatus =
            when {
                triggerState.hasFiredFinalAlarm -> TrackingStatus.ALARM_TRIGGERED
                triggerState.hasFiredApproachingWarning -> TrackingStatus.APPROACHING
                else -> TrackingStatus.TRACKING
            }

        sessionManager.updateState {
            it.copy(
                isTracking = true,
                destination = destination,
                currentLocation = fix.point,
                remainingDistanceMeters = evaluation.distanceMeters,
                etaSeconds = etaSeconds,
                accuracyMeters = fix.accuracyMeters,
                speedMps = fix.speedMetersPerSecond,
                locationTier = mapModeToTier(policyDecision.mode),
                policyMode = policyDecision.mode,
                policyIntervalMs = policyDecision.intervalMs,
                policyReason = policyDecision.reason,
                status = nextStatus,
                lastValidFixTimestampMs = fix.timestampMs,
                consecutiveInRadiusCount = triggerState.consecutiveInRadiusCount,
                approachingWarningSent = triggerState.hasFiredApproachingWarning,
                alarmTriggered = triggerState.hasFiredFinalAlarm,
            )
        }

        val now = System.currentTimeMillis()
        wearBridge.notifyOngoingDistance(
            tripId = destination.id,
            destinationName = destination.name,
            remainingMeters = evaluation.distanceMeters,
            radiusMeters = destination.radiusMeters,
            etaSeconds = etaSeconds,
        )
        if (now - lastNotificationUpdateMs >= 1_500L || evaluation.event != TriggerEvent.None) {
            lastNotificationUpdateMs = now
            refreshTrackingNotification(destination)
        }
        // Refresh Glance widget & Quick Settings tile only on state changes or every ~30 s
        if (now - lastWidgetUpdateMs >= WIDGET_SYNC_INTERVAL_MS || evaluation.event != TriggerEvent.None) {
            lastWidgetUpdateMs = now
            launchGuarded("quick access") { quickAccessSyncGateway.refreshQuickAccessSurfaces() }
        }

        val voiceEval =
            voiceScheduler.evaluate(
                voiceEnabled = settings.voiceEnabled,
                destinationId = destination.id,
                distanceMeters = evaluation.distanceMeters,
                alarmRadiusMeters = destination.radiusMeters,
                configuredThresholdsMeters = settings.voiceThresholdsMeters,
                triggerEvent = evaluation.event,
                state = voiceSchedulerState,
            )
        if (voiceEval.updatedState != voiceSchedulerState) {
            voiceSchedulerState = voiceEval.updatedState
            val stateToSave = voiceSchedulerState
            launchGuarded("voice state") { settingsRepository.saveVoiceSchedulerState(stateToSave) }
        }
        voiceEval.command?.let { cmd ->
            if (cmd.kind == VoicePromptKind.THRESHOLD_APPROACHING) {
                acquireBriefWakeLock()
                alarmVoicePlayer.speakThreshold(
                    language = settings.voiceLanguage,
                    distanceMeters = cmd.distanceMeters,
                    speechRate = settings.voiceSpeechRate,
                )
            }
        }

        when (val event = evaluation.event) {
            is TriggerEvent.ApproachingWarning -> {
                acquireBriefWakeLock()
                launchGuarded("record warning") {
                    tripRecorder.logEvent(
                        eventType = TripEventType.EARLY_WARNING_FIRED,
                        latitude = fix.latitude,
                        longitude = fix.longitude,
                        accuracyMeters = fix.accuracyMeters,
                        speedMps = fix.speedMetersPerSecond,
                        distanceToDestMeters = event.distanceMeters,
                        batteryPercent = batteryPercent,
                        serviceState = nextStatus.name,
                        triggerState = triggerSummary,
                        note = event.reason.name,
                    )
                }
                alarmDispatcher.dispatchApproachingWarning(
                    destination = destination,
                    distanceMeters = event.distanceMeters,
                    etaSeconds = event.etaSeconds,
                )
                wearBridge.notifyApproaching(
                    tripId = destination.id,
                    destinationName = destination.name,
                    remainingMeters = event.distanceMeters,
                    radiusMeters = destination.radiusMeters,
                    etaSeconds = event.etaSeconds,
                )
            }
            is TriggerEvent.FinalAlarm -> {
                launchGuarded("record alarm") {
                    tripRecorder.logEvent(
                        eventType = TripEventType.ALARM_FIRED,
                        latitude = fix.latitude,
                        longitude = fix.longitude,
                        accuracyMeters = fix.accuracyMeters,
                        speedMps = fix.speedMetersPerSecond,
                        distanceToDestMeters = event.distanceMeters,
                        batteryPercent = batteryPercent,
                        serviceState = nextStatus.name,
                        triggerState = triggerSummary,
                    )
                }
                wearBridge.notifyArrived(
                    tripId = destination.id,
                    destinationName = destination.name,
                    remainingMeters = event.distanceMeters,
                    radiusMeters = destination.radiusMeters,
                )
                // Stop rapid GPS polling and backup layers once alarm has fired once for this trip
                healthMonitorJob?.cancel()
                stopLocationUpdates()
                activityRecognitionManager.stopMonitoring()
                geofenceManager.unregisterBackupGeofence()
                watchdogScheduler.cancelWatchdog()
            }
            TriggerEvent.None -> Unit
        }
    }

    private fun acquireBriefWakeLock(): PowerManager.WakeLock? =
        runCatching {
            powerManager.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "DestinationAlarm::TriggerWakeLock",
            ).apply { acquire(10_000L) }
        }.getOrNull()

    /** [commandId] is the start id of the command that asked to stop; trips started after it live on. */
    private fun stopTrackingAndSelf(commandId: Int) {
        isServiceRunning = false
        activeDestination?.let { dest ->
            if (!triggerState.hasFiredFinalAlarm) {
                wearBridge.notifyTripCancelled(dest.id, dest.name)
            }
        }
        activeDestination = null // a fix already queued must not revive this trip
        healthMonitorJob?.cancel()
        stopLocationUpdates()
        activityRecognitionManager.stopMonitoring()
        geofenceManager.unregisterBackupGeofence()
        watchdogScheduler.cancelWatchdog()
        alarmDispatcher.clearAlerts()
        sessionManager.reset()
        // NonCancellable: stopSelf below cancels serviceScope before this could finish.
        serviceScope.launch(NonCancellable) {
            guarded("end trip") {
                tripRecorder.endActiveTrip()
                quickAccessSyncGateway.refreshQuickAccessSurfaces()
            }
        }
        // Destroying the service removes its notification. Leaving the foreground here would strip it from
        // a newer trip that has already started.
        val newestId = latestStartId
        if (latestTripStartId <= commandId) stopSelf(newestId)
    }

    private fun startInForeground(
        title: String,
        content: String,
    ): Boolean {
        val notification = buildTrackingNotification(title, content)
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(
                    TRACKING_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
                )
            } else {
                startForeground(TRACKING_NOTIFICATION_ID, notification)
            }
        }.onFailure { Log.e(TAG, "Location foreground start refused", it) }.isSuccess
    }

    private fun updatePersistentNotification(
        title: String,
        content: String,
    ) {
        notificationManager.notify(
            TRACKING_NOTIFICATION_ID,
            buildTrackingNotification(title, content),
        )
    }

    private fun buildTrackingNotification(
        title: String,
        content: String,
    ): Notification {
        val openAppIntent =
            PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val cancelIntent =
            PendingIntent.getService(
                this,
                1,
                Intent(this, TrackingForegroundService::class.java).apply {
                    action = ACTION_USER_STOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        return NotificationCompat.Builder(this, TRACKING_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
            .setContentIntent(openAppIntent)
            .addAction(0, strings.get(R.string.notif_stop_tracking), cancelIntent)
            .build()
    }

    private fun ensureTrackingChannel() {
        val channel =
            NotificationChannel(
                TRACKING_CHANNEL_ID,
                strings.get(R.string.channel_tracking_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = strings.get(R.string.channel_tracking_desc)
                setShowBadge(false)
            }
        notificationManager.createNotificationChannel(channel)
    }

    private fun hasLocationPermission(): Boolean {
        val fine =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        val coarse =
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    companion object {
        /** Null is Android restarting a killed service. */
        private val TRIP_START_ACTIONS = setOf(ACTION_START, ACTION_BOOST_HIGH_ACCURACY, null)

        @Volatile
        var isServiceRunning: Boolean = false
            private set

        const val ACTION_START = "com.destinationalarm.app.action.START_TRACKING"
        const val ACTION_STOP = "com.destinationalarm.app.action.STOP_TRACKING"
        const val ACTION_USER_STOP = "com.destinationalarm.app.action.USER_STOP_TRACKING"
        const val ACTION_RE_EVALUATE_POLICY = "com.destinationalarm.app.action.RE_EVALUATE_POLICY"
        const val ACTION_BOOST_HIGH_ACCURACY = "com.destinationalarm.app.action.BOOST_HIGH_ACCURACY"
        const val EXTRA_DESTINATION_ID = "extra_destination_id"
        const val EXTRA_FORCE_HIGH_ACCURACY = "extra_force_high_accuracy"
        const val EXTRA_IS_RECOVERY = "extra_is_recovery"
        private const val TAG = "TrackingService"
        private const val TRACKING_CHANNEL_ID = "tracking_foreground_channel"
        private const val TRACKING_NOTIFICATION_ID = 2001
        private const val WIDGET_SYNC_INTERVAL_MS = 30_000L
    }

    private fun boostDecisionIfNeeded(decision: LocationPolicyDecision): LocationPolicyDecision {
        if (!forceHighAccuracyBoost) return decision
        return decision.copy(
            intervalMs = minOf(decision.intervalMs, 1_500L),
            minUpdateIntervalMs = minOf(decision.minUpdateIntervalMs, 1_000L),
            useHighAccuracy = true,
            mode = DutyCycleMode.HIGH_PRECISION_APPROACH,
            reason = "${decision.reason}; small-radius geofence high-accuracy boost",
        )
    }
}
