package com.destinationalarm.app.data.tracking

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.destinationalarm.app.domain.tracking.DetectedActivityType
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.service.TrackingForegroundService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TrackingSessionManager
    @Inject
    constructor() {
        private val _trackingState = MutableStateFlow(TrackingState())
        val trackingState: StateFlow<TrackingState> = _trackingState.asStateFlow()

        fun updateState(transform: (TrackingState) -> TrackingState) {
            _trackingState.update(transform)
        }

        fun updateDetectedActivity(activity: DetectedActivityType) {
            _trackingState.update { it.copy(detectedActivity = activity) }
        }

        fun reset() {
            _trackingState.value = TrackingState()
        }

        fun startTrackingService(
            context: Context,
            destinationId: Long,
        ) {
            val intent =
                Intent(context, TrackingForegroundService::class.java).apply {
                    action = TrackingForegroundService.ACTION_START
                    putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, destinationId)
                }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopTrackingService(context: Context) {
            val intent =
                Intent(context, TrackingForegroundService::class.java).apply {
                    action = TrackingForegroundService.ACTION_STOP
                }
            context.startService(intent)
        }
    }
