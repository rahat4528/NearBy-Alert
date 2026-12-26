package com.destinationalarm.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R

/**
 * Starts [AlarmPlaybackService] and never lets an Android background-start restriction turn into
 * a silent failure: foreground start, then plain start (allowed while tracking runs), then a
 * looping alarm-sound notification.
 */
object AlarmLauncher {
    private const val TAG = "AlarmLauncher"
    private const val FALLBACK_CHANNEL_ID = "destination_alarm_fallback_channel"
    const val FALLBACK_NOTIFICATION_ID = 3003

    fun ring(
        context: Context,
        alarmIntent: Intent,
    ) {
        val started =
            runCatching { ContextCompat.startForegroundService(context, alarmIntent) }
                .recoverCatching { context.startService(alarmIntent) }
        started.exceptionOrNull()?.let { error ->
            Log.e(TAG, "Alarm service blocked, using notification alarm", error)
            postFallbackAlarm(
                context,
                alarmIntent.getStringExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME).orEmpty(),
            )
        }
    }

    private fun postFallbackAlarm(
        context: Context,
        destinationName: String,
    ) {
        val strings = context.appStrings()
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(
            NotificationChannel(
                FALLBACK_CHANNEL_ID,
                strings.get(R.string.channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setBypassDnd(true)
                enableVibration(true)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setSound(
                    RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                    AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build(),
                )
            },
        )
        val openApp =
            PendingIntent.getActivity(
                context,
                4100,
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat.Builder(context, FALLBACK_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(strings.get(R.string.notif_alarm_title, destinationName))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .setFullScreenIntent(openApp, true)
                .build()
                .apply { flags = flags or Notification.FLAG_INSISTENT }
        runCatching { manager.notify(FALLBACK_NOTIFICATION_ID, notification) }
    }
}
