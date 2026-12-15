package com.destinationalarm.wear

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.destinationalarm.shared.wear.WearEventDeduplicator
import com.destinationalarm.shared.wear.WearOngoingStatePayload
import com.destinationalarm.shared.wear.WearTripEventPayload
import com.destinationalarm.shared.wear.WearTripEventType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WearTripUiState(
    val tripId: Long = -1L,
    val isTripActive: Boolean = false,
    val destinationName: String = "",
    val remainingMeters: Double? = null,
    val radiusMeters: Int = 500,
    val eventType: WearTripEventType = WearTripEventType.TRIP_CANCELLED,
    val isPhoneConnected: Boolean = true,
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val warningBanner: String? = null,
    val lastUpdatedMs: Long = 0L,
)

object WearStateStore {
    private val deduplicator = WearEventDeduplicator()
    private val _uiState = MutableStateFlow(WearTripUiState())
    val uiState: StateFlow<WearTripUiState> = _uiState.asStateFlow()

    @Synchronized
    fun onIncomingTripEvent(
        context: Context,
        payload: WearTripEventPayload,
    ): Boolean {
        if (!deduplicator.shouldProcess(payload)) {
            return false
        }
        val (batPct, charging) = readWatchBattery(context)
        when (payload.eventType) {
            WearTripEventType.TRIP_CANCELLED -> {
                _uiState.value =
                    WearTripUiState(
                        isPhoneConnected = true,
                        batteryPercent = batPct,
                        isCharging = charging,
                    )
            }
            WearTripEventType.TRIP_STARTED,
            WearTripEventType.APPROACHING,
            WearTripEventType.ARRIVED,
            -> {
                _uiState.value =
                    WearTripUiState(
                        tripId = payload.tripId,
                        isTripActive = true,
                        destinationName = payload.destinationName,
                        remainingMeters = payload.remainingMeters,
                        radiusMeters = payload.radiusMeters,
                        eventType = payload.eventType,
                        isPhoneConnected = true,
                        batteryPercent = batPct,
                        isCharging = charging,
                        warningBanner = null,
                        lastUpdatedMs = System.currentTimeMillis(),
                    )
            }
        }
        return true
    }

    fun onOngoingDataUpdated(
        context: Context,
        payload: WearOngoingStatePayload,
    ) {
        val (batPct, charging) = readWatchBattery(context)
        if (!payload.isTracking) {
            _uiState.update {
                WearTripUiState(
                    isPhoneConnected = true,
                    batteryPercent = batPct,
                    isCharging = charging,
                )
            }
            return
        }
        _uiState.update { current ->
            val resolvedType =
                if (current.tripId == payload.tripId && current.eventType == WearTripEventType.ARRIVED) {
                    WearTripEventType.ARRIVED
                } else {
                    payload.eventType
                }
            current.copy(
                tripId = payload.tripId,
                isTripActive = true,
                destinationName = payload.destinationName,
                remainingMeters = payload.remainingMeters,
                radiusMeters = payload.radiusMeters,
                eventType = resolvedType,
                isPhoneConnected = true,
                batteryPercent = batPct,
                isCharging = charging,
                warningBanner = null,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
    }

    fun updatePhoneConnectivity(connected: Boolean) {
        _uiState.update { it.copy(isPhoneConnected = connected) }
    }

    fun showTransientWarning(message: String?) {
        _uiState.update { it.copy(warningBanner = message) }
    }

    fun markLocalDismissed() {
        _uiState.update {
            WearTripUiState(
                isPhoneConnected = it.isPhoneConnected,
                batteryPercent = it.batteryPercent,
                isCharging = it.isCharging,
            )
        }
    }

    fun readWatchBattery(context: Context): Pair<Int, Boolean> {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 100
        val charging =
            status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
        return pct to charging
    }
}
