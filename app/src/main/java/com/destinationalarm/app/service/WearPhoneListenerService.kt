package com.destinationalarm.app.service

import android.content.Intent
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.shared.wear.WearCommandType
import com.destinationalarm.shared.wear.WearContract
import com.destinationalarm.shared.wear.WearProtocolCodec
import com.google.android.gms.wearable.MessageEvent
import com.google.android.gms.wearable.WearableListenerService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class WearPhoneListenerService : WearableListenerService() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface WearPhoneEntryPoint {
        fun alarmStateHolder(): AlarmStateHolder

        fun tripControlUseCase(): TripControlUseCase
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onMessageReceived(messageEvent: MessageEvent) {
        if (!messageEvent.path.startsWith("/nearby/")) return
        val cmdType = WearCommandType.fromPath(messageEvent.path) ?: return
        val decoded = WearProtocolCodec.decodeCommand(messageEvent.data)
        if (decoded != null && decoded.protocolVersion != WearContract.PROTOCOL_VERSION) return

        val entryPoint =
            EntryPointAccessors.fromApplication(
                applicationContext,
                WearPhoneEntryPoint::class.java,
            )

        when (cmdType) {
            WearCommandType.STOP_ALARM -> {
                if (entryPoint.alarmStateHolder().state.value.isRinging) {
                    runCatching {
                        startService(
                            Intent(this, AlarmPlaybackService::class.java).apply {
                                action = AlarmPlaybackService.ACTION_STOP_ALARM
                            },
                        )
                    }
                } else {
                    // This service is destroyed soon after the message; finish cancelling anyway.
                    serviceScope.launch(NonCancellable) {
                        entryPoint.tripControlUseCase().cancelTrip()
                    }
                }
            }
            WearCommandType.SNOOZE_1M -> {
                if (entryPoint.alarmStateHolder().state.value.isRinging) {
                    runCatching {
                        startService(
                            Intent(this, AlarmPlaybackService::class.java).apply {
                                action = AlarmPlaybackService.ACTION_SNOOZE_1M
                            },
                        )
                    }
                }
            }
        }
    }
}
