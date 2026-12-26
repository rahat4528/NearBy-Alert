package com.destinationalarm.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SnoozeReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != SnoozeScheduler.ACTION_SNOOZE_FIRE) return

        val serviceIntent =
            Intent(context, AlarmPlaybackService::class.java).apply {
                action = AlarmPlaybackService.ACTION_TRIGGER_ALARM
                putExtra(AlarmPlaybackService.EXTRA_FROM_SNOOZE, true)
                putExtra(
                    AlarmPlaybackService.EXTRA_DESTINATION_ID,
                    intent.getLongExtra(AlarmPlaybackService.EXTRA_DESTINATION_ID, -1L),
                )
                putExtra(
                    AlarmPlaybackService.EXTRA_DESTINATION_NAME,
                    intent.getStringExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME).orEmpty(),
                )
                putExtra(
                    AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS,
                    intent.getStringExtra(AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS).orEmpty(),
                )
                putExtra(
                    AlarmPlaybackService.EXTRA_DISTANCE_METERS,
                    intent.getDoubleExtra(AlarmPlaybackService.EXTRA_DISTANCE_METERS, 0.0),
                )
                putExtra(
                    AlarmPlaybackService.EXTRA_IS_TEST_ALARM,
                    intent.getBooleanExtra(AlarmPlaybackService.EXTRA_IS_TEST_ALARM, false),
                )
            }
        AlarmLauncher.ring(context, serviceIntent)
    }
}
