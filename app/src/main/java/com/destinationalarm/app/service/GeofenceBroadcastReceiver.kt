package com.destinationalarm.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.data.health.SystemHealthMonitor
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.recorder.TripEventType
import com.destinationalarm.app.domain.recorder.TripRecorder
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.tracking.AlarmDispatcher
import com.destinationalarm.app.domain.tracking.BackupGeofencePolicy
import com.destinationalarm.app.domain.tracking.GeofenceEntryAction
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.google.android.gms.location.Geofence
import com.google.android.gms.location.GeofencingEvent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Independent backup geofence receiver: if the foreground tracking service was killed
 * by an aggressive OEM task killer, Play Services Geofencing still wakes this receiver
 * to fire the wake-up alarm.
 */
class GeofenceBroadcastReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface GeofenceEntryPoint {
        fun destinationRepository(): DestinationRepository

        fun trackingSessionManager(): TrackingSessionManager

        fun alarmStateHolder(): AlarmStateHolder

        fun alarmDispatcher(): AlarmDispatcher

        fun tripRecorder(): TripRecorder

        fun systemHealthMonitor(): SystemHealthMonitor
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val geofencingEvent = GeofencingEvent.fromIntent(intent) ?: return
        if (geofencingEvent.hasError()) return
        if (geofencingEvent.geofenceTransition != Geofence.GEOFENCE_TRANSITION_ENTER) return

        val pendingResult = goAsync()
        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                GeofenceEntryPoint::class.java,
            )

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val activeDest =
                    entryPoint.destinationRepository().observeActiveAlarm().first()
                        ?: return@launch
                val tracking = entryPoint.trackingSessionManager().trackingState.value
                val alarmState = entryPoint.alarmStateHolder().state.value

                if (tracking.alarmTriggered || alarmState.isRinging || alarmState.isSnoozed) {
                    return@launch
                }

                val triggerLoc = geofencingEvent.triggeringLocation
                val distance =
                    if (triggerLoc != null) {
                        DistanceCalculator.haversineDistanceMeters(
                            triggerLoc.latitude,
                            triggerLoc.longitude,
                            activeDest.latitude,
                            activeDest.longitude,
                        )
                    } else {
                        activeDest.radiusMeters.toDouble()
                    }

                when (BackupGeofencePolicy.entryAction(activeDest.radiusMeters)) {
                    GeofenceEntryAction.BOOST_TRACKING_AND_APPROACHING -> {
                        if (!tracking.approachingWarningSent) {
                            entryPoint.alarmDispatcher().dispatchApproachingWarning(
                                destination = activeDest,
                                distanceMeters = distance,
                                etaSeconds = null,
                            )
                        }
                        entryPoint.trackingSessionManager().updateState {
                            it.copy(
                                approachingWarningSent = true,
                                status = TrackingStatus.APPROACHING,
                                remainingDistanceMeters = distance,
                            )
                        }
                        entryPoint.tripRecorder().logEvent(
                            eventType = TripEventType.GEOFENCE_FIRED,
                            latitude = triggerLoc?.latitude,
                            longitude = triggerLoc?.longitude,
                            accuracyMeters = triggerLoc?.accuracy,
                            distanceToDestMeters = distance,
                            batteryPercent = entryPoint.systemHealthMonitor().readBatteryPercent(),
                            serviceState = TrackingStatus.APPROACHING.name,
                            triggerState = "small_radius_geofence_boost",
                        )
                        val boostIntent =
                            Intent(context, TrackingForegroundService::class.java).apply {
                                action =
                                    if (TrackingForegroundService.isServiceRunning) {
                                        TrackingForegroundService.ACTION_BOOST_HIGH_ACCURACY
                                    } else {
                                        TrackingForegroundService.ACTION_START
                                    }
                                putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, activeDest.id)
                                putExtra(TrackingForegroundService.EXTRA_FORCE_HIGH_ACCURACY, true)
                                putExtra(TrackingForegroundService.EXTRA_IS_RECOVERY, true)
                            }
                        val launched =
                            runCatching {
                                ContextCompat.startForegroundService(context, boostIntent)
                                true
                            }.getOrDefault(false)
                        if (!launched) {
                            WatchdogRecoveryHelper.postRecoveryPromptNotification(context, activeDest.name)
                        }
                    }
                    GeofenceEntryAction.FINAL_ALARM_BACKUP -> {
                        entryPoint.alarmDispatcher().dispatchFinalAlarm(activeDest, distance)
                        entryPoint.trackingSessionManager().updateState {
                            it.copy(
                                alarmTriggered = true,
                                status = TrackingStatus.ALARM_TRIGGERED,
                                remainingDistanceMeters = distance,
                            )
                        }
                        entryPoint.tripRecorder().logEvent(
                            eventType = TripEventType.GEOFENCE_FIRED,
                            latitude = triggerLoc?.latitude,
                            longitude = triggerLoc?.longitude,
                            accuracyMeters = triggerLoc?.accuracy,
                            distanceToDestMeters = distance,
                            batteryPercent = entryPoint.systemHealthMonitor().readBatteryPercent(),
                            serviceState = TrackingStatus.ALARM_TRIGGERED.name,
                            triggerState = "backup_geofence",
                        )
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
