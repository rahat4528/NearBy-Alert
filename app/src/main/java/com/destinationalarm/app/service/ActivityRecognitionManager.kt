package com.destinationalarm.app.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.tracking.DetectedActivityType
import com.google.android.gms.location.ActivityRecognition
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionRequest
import com.google.android.gms.location.DetectedActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Registers Activity Recognition Transition updates (IN_VEHICLE, STILL, WALKING, ON_BICYCLE).
 * If ACTIVITY_RECOGNITION permission is declined, gracefully leaves detectedActivity as UNKNOWN
 * so [com.destinationalarm.app.domain.tracking.LocationPolicy] relies on speed + distance alone.
 */
@Singleton
class ActivityRecognitionManager
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val sessionManager: TrackingSessionManager,
    ) {
        private val client by lazy { ActivityRecognition.getClient(context) }

        fun hasActivityPermission(): Boolean =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION,
                ) == PackageManager.PERMISSION_GRANTED
            } else {
                true
            }

        @SuppressLint("MissingPermission")
        fun startMonitoring() {
            if (!hasActivityPermission()) {
                sessionManager.updateDetectedActivity(DetectedActivityType.UNKNOWN)
                return
            }

            val transitions =
                buildList {
                    val types =
                        listOf(
                            DetectedActivity.IN_VEHICLE,
                            DetectedActivity.STILL,
                            DetectedActivity.WALKING,
                            DetectedActivity.ON_BICYCLE,
                        )
                    types.forEach { activityType ->
                        add(
                            ActivityTransition.Builder()
                                .setActivityType(activityType)
                                .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_ENTER)
                                .build(),
                        )
                        add(
                            ActivityTransition.Builder()
                                .setActivityType(activityType)
                                .setActivityTransition(ActivityTransition.ACTIVITY_TRANSITION_EXIT)
                                .build(),
                        )
                    }
                }

            val request = ActivityTransitionRequest(transitions)
            runCatching {
                client.requestActivityTransitionUpdates(request, transitionPendingIntent())
            }.onFailure {
                sessionManager.updateDetectedActivity(DetectedActivityType.UNKNOWN)
            }
        }

        @SuppressLint("MissingPermission")
        fun stopMonitoring() {
            if (hasActivityPermission()) {
                runCatching {
                    client.removeActivityTransitionUpdates(transitionPendingIntent())
                }
            }
            sessionManager.updateDetectedActivity(DetectedActivityType.UNKNOWN)
        }

        private fun transitionPendingIntent(): PendingIntent {
            val intent =
                Intent(context, ActivityTransitionReceiver::class.java).apply {
                    action = ACTION_ACTIVITY_TRANSITION
                }
            val flags =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
            return PendingIntent.getBroadcast(context, REQ_CODE, intent, flags)
        }

        companion object {
            const val ACTION_ACTIVITY_TRANSITION =
                "com.destinationalarm.app.action.ACTIVITY_TRANSITION"
            private const val REQ_CODE = 7001
        }
    }
