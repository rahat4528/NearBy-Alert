package com.destinationalarm.wear

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.destinationalarm.shared.wear.WearCommandType

class WearNotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val tripId = WearStateStore.uiState.value.tripId
        when (intent.action) {
            ACTION_STOP -> {
                WearHapticController.stopHaptics(context)
                WearOngoingNotificationHelper.cancelTripNotification(context)
                WearStateStore.markLocalDismissed()
                WearPhoneCommandSender.sendCommand(context, tripId, WearCommandType.STOP_ALARM)
            }
            ACTION_SNOOZE -> {
                WearHapticController.stopHaptics(context)
                WearOngoingNotificationHelper.cancelTripNotification(context)
                WearPhoneCommandSender.sendCommand(context, tripId, WearCommandType.SNOOZE_1M)
            }
        }
    }

    companion object {
        const val ACTION_STOP = "com.destinationalarm.wear.ACTION_STOP"
        const val ACTION_SNOOZE = "com.destinationalarm.wear.ACTION_SNOOZE"
    }
}
