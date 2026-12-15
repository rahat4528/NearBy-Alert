package com.destinationalarm.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.tracking.DetectedActivityType
import com.google.android.gms.location.ActivityTransition
import com.google.android.gms.location.ActivityTransitionResult
import com.google.android.gms.location.DetectedActivity
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

class ActivityTransitionReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface ActivityEntryPoint {
        fun trackingSessionManager(): TrackingSessionManager
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (!ActivityTransitionResult.hasResult(intent)) return
        val result = ActivityTransitionResult.extractResult(intent) ?: return

        val entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                ActivityEntryPoint::class.java,
            )
        val sessionManager = entryPoint.trackingSessionManager()

        var updatedActivity: DetectedActivityType? = null
        for (event in result.transitionEvents) {
            if (event.transitionType == ActivityTransition.ACTIVITY_TRANSITION_ENTER) {
                updatedActivity = mapDetectedActivity(event.activityType)
            } else if (event.transitionType == ActivityTransition.ACTIVITY_TRANSITION_EXIT &&
                updatedActivity == null
            ) {
                updatedActivity = DetectedActivityType.UNKNOWN
            }
        }

        updatedActivity?.let { activity ->
            sessionManager.updateDetectedActivity(activity)
            if (sessionManager.trackingState.value.isTracking) {
                runCatching {
                    val refreshIntent =
                        Intent(context, TrackingForegroundService::class.java).apply {
                            action = TrackingForegroundService.ACTION_RE_EVALUATE_POLICY
                        }
                    context.startService(refreshIntent)
                }
            }
        }
    }

    private fun mapDetectedActivity(activityType: Int): DetectedActivityType =
        when (activityType) {
            DetectedActivity.IN_VEHICLE -> DetectedActivityType.IN_VEHICLE
            DetectedActivity.STILL -> DetectedActivityType.STILL
            DetectedActivity.WALKING,
            DetectedActivity.RUNNING,
            DetectedActivity.ON_FOOT,
            -> DetectedActivityType.WALKING
            DetectedActivity.ON_BICYCLE -> DetectedActivityType.ON_BICYCLE
            else -> DetectedActivityType.UNKNOWN
        }
}
