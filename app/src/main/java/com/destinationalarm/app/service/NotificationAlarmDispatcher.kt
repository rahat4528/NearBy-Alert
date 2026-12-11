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
class NotificationAlarmDispatcher @Inject constructor(
    @ApplicationContext private val context: Context
) : AlarmDispatcher {

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    init {
        ensureChannels()
    }

    override fun dispatchApproachingWarning(
        destination: Destination,
        distanceMeters: Double,
        etaSeconds: Long?
    ) {
        if (!canPostNotifications()) return
        ensureChannels()

        val distText = DistanceCalculator.formatDistance(distanceMeters)
        val etaText = EtaCalculator.formatEta(etaSeconds)

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Approaching ${destination.name}")
            .setContentText("$distText away • ETA $etaText — get ready to wake up")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(mainPendingIntent())
            .build()

        NotificationManagerCompat.from(context).notify(APPROACHING_NOTIFICATION_ID, notification)
    }

    override fun dispatchFinalAlarm(destination: Destination, distanceMeters: Double) {
        if (!canPostNotifications()) return
        ensureChannels()

        val distText = DistanceCalculator.formatDistance(distanceMeters)
        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Wake up! Reached ${destination.name}")
            .setContentText("You are $distText from your stop.")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(false)
            .setOngoing(true)
            .setContentIntent(mainPendingIntent())
            .build()

        NotificationManagerCompat.from(context).notify(FINAL_ALARM_NOTIFICATION_ID, notification)
    }

    override fun clearAlerts() {
        NotificationManagerCompat.from(context).cancel(APPROACHING_NOTIFICATION_ID)
        NotificationManagerCompat.from(context).cancel(FINAL_ALARM_NOTIFICATION_ID)
    }

    private fun mainPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            100,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannels() {
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "Destination Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when approaching or arriving at your bus stop"
            enableVibration(true)
        }
        notificationManager.createNotificationChannel(alertChannel)
    }

    private fun canPostNotifications(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    companion object {
        const val ALERT_CHANNEL_ID = "destination_alerts_channel"
        private const val APPROACHING_NOTIFICATION_ID = 2002
        private const val FINAL_ALARM_NOTIFICATION_ID = 2003
    }
}
