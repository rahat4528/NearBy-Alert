package com.destinationalarm.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.domain.alarm.AlarmEscalationPolicy
import com.destinationalarm.app.domain.alarm.AlarmRuntimeState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SnoozeScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        fun scheduleSnooze(
            destinationId: Long,
            destinationName: String,
            destinationAddress: String,
            distanceMeters: Double,
            isTestAlarm: Boolean,
            delayMs: Long = AlarmEscalationPolicy.SNOOZE_DURATION_MS,
        ): Long {
            val triggerAtMs = System.currentTimeMillis() + delayMs
            val pending =
                snoozePendingIntent(
                    destinationId = destinationId,
                    destinationName = destinationName,
                    destinationAddress = destinationAddress,
                    distanceMeters = distanceMeters,
                    isTestAlarm = isTestAlarm,
                )

            val canExact =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    alarmManager.canScheduleExactAlarms()
                } else {
                    true
                }

            if (canExact) {
                val showIntent =
                    PendingIntent.getActivity(
                        context,
                        3001,
                        Intent(context, MainActivity::class.java),
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                    )
                alarmManager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtMs, showIntent),
                    pending,
                )
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pending,
                )
            }

            return triggerAtMs
        }

        fun cancelSnooze() {
            val pending =
                snoozePendingIntent(
                    destinationId = -1L,
                    destinationName = "",
                    destinationAddress = "",
                    distanceMeters = 0.0,
                    isTestAlarm = false,
                )
            alarmManager.cancel(pending)
        }

        fun ringAgainIntent(snoozed: AlarmRuntimeState): Intent =
            Intent(context, AlarmPlaybackService::class.java).apply {
                action = AlarmPlaybackService.ACTION_TRIGGER_ALARM
                putExtra(AlarmPlaybackService.EXTRA_FROM_SNOOZE, true)
                putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ID, snoozed.destinationId)
                putExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME, snoozed.destinationName)
                putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS, snoozed.destinationAddress)
                putExtra(AlarmPlaybackService.EXTRA_DISTANCE_METERS, snoozed.distanceMeters)
                putExtra(AlarmPlaybackService.EXTRA_IS_TEST_ALARM, snoozed.isTestAlarm)
            }

        private fun snoozePendingIntent(
            destinationId: Long,
            destinationName: String,
            destinationAddress: String,
            distanceMeters: Double,
            isTestAlarm: Boolean,
        ): PendingIntent {
            val intent =
                Intent(context, SnoozeReceiver::class.java).apply {
                    action = ACTION_SNOOZE_FIRE
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ID, destinationId)
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME, destinationName)
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS, destinationAddress)
                    putExtra(AlarmPlaybackService.EXTRA_DISTANCE_METERS, distanceMeters)
                    putExtra(AlarmPlaybackService.EXTRA_IS_TEST_ALARM, isTestAlarm)
                }
            return PendingIntent.getBroadcast(
                context,
                SNOOZE_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        companion object {
            const val ACTION_SNOOZE_FIRE = "com.destinationalarm.app.action.SNOOZE_FIRE"
            private const val SNOOZE_REQUEST_CODE = 3002
        }
    }
