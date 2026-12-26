package com.destinationalarm.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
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
    private const val EXTRA_START_NUMBER = "extra_start_number"
    const val FALLBACK_NOTIFICATION_ID = 3003

    private val lock = Any()
    private var lastSent = 0L
    private var lastDelivered = 0L
    private var cancelledUpTo = 0L

    fun ring(
        context: Context,
        alarmIntent: Intent,
    ) {
        val started =
            synchronized(lock) {
                alarmIntent.putExtra(EXTRA_START_NUMBER, ++lastSent)
                runCatching { ContextCompat.startForegroundService(context, alarmIntent) }
                    .recoverCatching { context.startService(alarmIntent) }
                    .onFailure { lastSent-- }
            }
        started.exceptionOrNull()?.let { error ->
            Log.e(TAG, "Alarm service blocked, using notification alarm", error)
            postFallbackAlarm(
                context,
                alarmIntent.getStringExtra(AlarmPlaybackService.EXTRA_DESTINATION_NAME).orEmpty(),
            )
        }
    }

    /**
     * Android crashes the app if a service is stopped between startForegroundService() and
     * startForeground(). While a start is still on its way, let it arrive and stop itself instead.
     */
    fun stop(context: Context) {
        synchronized(lock) {
            cancelledUpTo = lastSent
            if (lastDelivered >= lastSent) {
                context.stopService(Intent(context, AlarmPlaybackService::class.java))
            }
        }
    }

    /** Call after startForeground(). Returns true if this start was cancelled while on its way. */
    fun onDelivered(
        intent: Intent?,
        flags: Int,
    ): Boolean {
        val number = intent?.getLongExtra(EXTRA_START_NUMBER, 0L) ?: 0L
        // Redelivered intents carry a number from the killed process.
        if (number == 0L || flags and Service.START_FLAG_REDELIVERY != 0) return false
        return synchronized(lock) {
            lastDelivered = maxOf(lastDelivered, number)
            number <= cancelledUpTo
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
