package com.destinationalarm.wear

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.wear.ongoing.OngoingActivity
import androidx.wear.ongoing.Status
import com.destinationalarm.shared.wear.WearTripEventType
import java.util.Locale
import kotlin.math.roundToInt

object WearOngoingNotificationHelper {
    private const val CHANNEL_TRACKING = "wear_trip_tracking_channel"
    private const val CHANNEL_ALARM = "wear_trip_alarm_channel"
    private const val NOTIFICATION_ID = 7001

    fun showOrUpdateTripNotification(
        context: Context,
        destinationName: String,
        remainingMeters: Double?,
        eventType: WearTripEventType,
    ) {
        if (eventType == WearTripEventType.TRIP_CANCELLED) {
            cancelTripNotification(context)
            return
        }

        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        ensureChannels(nm)

        val isUrgent =
            eventType == WearTripEventType.ARRIVED || eventType == WearTripEventType.APPROACHING
        val channelId = if (eventType == WearTripEventType.ARRIVED) CHANNEL_ALARM else CHANNEL_TRACKING

        val distLabel = formatDistanceShort(context, remainingMeters)
        val statusText =
            when (eventType) {
                WearTripEventType.ARRIVED -> "ARRIVED • $destinationName"
                WearTripEventType.APPROACHING -> "Approaching • $distLabel"
                else -> "$destinationName • $distLabel"
            }

        val openIntent =
            PendingIntent.getActivity(
                context,
                7101,
                Intent(context, WearMainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val stopPending =
            PendingIntent.getBroadcast(
                context,
                7102,
                Intent(context, WearNotificationActionReceiver::class.java).apply {
                    action = WearNotificationActionReceiver.ACTION_STOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val snoozePending =
            PendingIntent.getBroadcast(
                context,
                7103,
                Intent(context, WearNotificationActionReceiver::class.java).apply {
                    action = WearNotificationActionReceiver.ACTION_SNOOZE
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val builder =
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(destinationName.ifBlank { context.getString(R.string.app_name) })
                .setContentText(distLabel)
                .setOngoing(true)
                .setCategory(
                    if (eventType == WearTripEventType.ARRIVED) {
                        NotificationCompat.CATEGORY_ALARM
                    } else {
                        NotificationCompat.CATEGORY_NAVIGATION
                    },
                )
                .setPriority(
                    if (isUrgent) NotificationCompat.PRIORITY_MAX else NotificationCompat.PRIORITY_DEFAULT,
                )
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setContentIntent(openIntent)
                .addAction(0, context.getString(R.string.wear_stop), stopPending)

        if (eventType == WearTripEventType.ARRIVED) {
            builder
                .setFullScreenIntent(openIntent, true)
                .addAction(0, context.getString(R.string.wear_snooze), snoozePending)
        }

        val ongoingActivity =
            OngoingActivity.Builder(context, NOTIFICATION_ID, builder)
                .setAnimatedIcon(android.R.drawable.ic_lock_idle_alarm)
                .setStaticIcon(android.R.drawable.ic_lock_idle_alarm)
                .setTouchIntent(openIntent)
                .setStatus(Status.Builder().addTemplate(statusText).build())
                .build()
        ongoingActivity.apply(context)

        nm.notify(NOTIFICATION_ID, builder.build())
    }

    fun cancelTripNotification(context: Context) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.cancel(NOTIFICATION_ID)
    }

    private fun formatDistanceShort(
        context: Context,
        remainingMeters: Double?,
    ): String {
        if (remainingMeters == null) return context.getString(R.string.wear_waiting_gps)
        val meters = remainingMeters.roundToInt().coerceAtLeast(0)
        return if (meters < 1_000) {
            context.getString(R.string.wear_distance_m, meters)
        } else {
            String.format(Locale.US, "%.1f km left", meters / 1000.0)
        }
    }

    private fun ensureChannels(nm: NotificationManager) {
        val tracking =
            NotificationChannel(
                CHANNEL_TRACKING,
                "Active Bus Stop Tracking",
                NotificationManager.IMPORTANCE_LOW,
            )
        val alarm =
            NotificationChannel(
                CHANNEL_ALARM,
                "Arrival Wrist Alarm",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setBypassDnd(true)
            }
        nm.createNotificationChannel(tracking)
        nm.createNotificationChannel(alarm)
    }
}
