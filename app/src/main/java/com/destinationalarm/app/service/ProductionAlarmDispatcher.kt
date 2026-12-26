package com.destinationalarm.app.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.tracking.AlarmDispatcher
import com.destinationalarm.app.domain.tracking.EtaCalculator
import com.destinationalarm.app.domain.util.DistanceCalculator
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProductionAlarmDispatcher
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val snoozeScheduler: SnoozeScheduler,
        private val strings: AppStrings,
    ) : AlarmDispatcher {
        private val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        init {
            ensureApproachingChannel()
        }

        override fun dispatchApproachingWarning(
            destination: Destination,
            distanceMeters: Double,
            etaSeconds: Long?,
        ) {
            if (!canPostNotifications()) return
            ensureApproachingChannel()

            val distText = DistanceCalculator.formatDistance(distanceMeters)
            val etaText = EtaCalculator.formatEta(etaSeconds)

            val openApp =
                PendingIntent.getActivity(
                    context,
                    2100,
                    Intent(context, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )

            val notification =
                NotificationCompat.Builder(context, APPROACHING_CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_launcher_foreground)
                    .setContentTitle(strings.get(R.string.notif_approaching_title, destination.name))
                    .setContentText(strings.get(R.string.notif_approaching_body, distText, etaText))
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setContentIntent(openApp)
                    .build()

            notificationManager.notify(APPROACHING_NOTIFICATION_ID, notification)
        }

        override fun dispatchFinalAlarm(
            destination: Destination,
            distanceMeters: Double,
        ) {
            val intent =
                Intent(context, AlarmPlaybackService::class.java).apply {
                    action = AlarmPlaybackService.ACTION_TRIGGER_ALARM
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ID, destination.id)
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME, destination.name)
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS, destination.address)
                    putExtra(AlarmPlaybackService.EXTRA_DISTANCE_METERS, distanceMeters)
                    putExtra(AlarmPlaybackService.EXTRA_IS_TEST_ALARM, false)
                }
            AlarmLauncher.ring(context, intent)
        }

        fun triggerTestAlarm() {
            val intent =
                Intent(context, AlarmPlaybackService::class.java).apply {
                    action = AlarmPlaybackService.ACTION_TRIGGER_ALARM
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ID, -1L)
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME, "Farmgate (Test)")
                    putExtra(AlarmPlaybackService.EXTRA_DESTINATION_ADDRESS, "Kazi Nazrul Islam Ave, Dhaka")
                    putExtra(AlarmPlaybackService.EXTRA_DISTANCE_METERS, 250.0)
                    putExtra(AlarmPlaybackService.EXTRA_IS_TEST_ALARM, true)
                }
            ContextCompat.startForegroundService(context, intent)
        }

        override fun clearAlerts() {
            NotificationManagerCompat.from(context).cancel(APPROACHING_NOTIFICATION_ID)
            NotificationManagerCompat.from(context).cancel(AlarmLauncher.FALLBACK_NOTIFICATION_ID)
            snoozeScheduler.cancelSnooze()
            context.stopService(Intent(context, AlarmPlaybackService::class.java))
        }

        private fun ensureApproachingChannel() {
            val channel =
                NotificationChannel(
                    APPROACHING_CHANNEL_ID,
                    strings.get(R.string.channel_approaching_name),
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply {
                    description = strings.get(R.string.channel_approaching_desc)
                    enableVibration(true)
                }
            notificationManager.createNotificationChannel(channel)
        }

        private fun canPostNotifications(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        }

        companion object {
            const val APPROACHING_CHANNEL_ID = "approaching_stop_channel"
            private const val APPROACHING_NOTIFICATION_ID = 2002
        }
    }
