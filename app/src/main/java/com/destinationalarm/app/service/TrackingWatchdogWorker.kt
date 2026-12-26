package com.destinationalarm.app.service

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.destinationalarm.app.MainActivity
import com.destinationalarm.app.R
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.data.health.SystemHealthMonitor
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.recorder.TripEventType
import com.destinationalarm.app.domain.recorder.TripRecorder
import com.destinationalarm.app.domain.repository.DestinationRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WatchdogEntryPoint {
    fun destinationRepository(): DestinationRepository

    fun trackingSessionManager(): TrackingSessionManager

    fun alarmStateHolder(): AlarmStateHolder

    fun geofenceManager(): GeofenceManager

    fun watchdogScheduler(): TrackingWatchdogScheduler

    fun tripRecorder(): TripRecorder

    fun systemHealthMonitor(): SystemHealthMonitor
}

class TrackingWatchdogWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        WatchdogRecoveryHelper.verifyAndRecover(applicationContext)
        return Result.success()
    }
}

class TrackingWatchdogReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action != TrackingWatchdogScheduler.ACTION_WATCHDOG_PING) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                WatchdogRecoveryHelper.verifyAndRecover(context.applicationContext)
            } finally {
                pending.finish()
            }
        }
    }
}

object WatchdogRecoveryHelper {
    suspend fun verifyAndRecover(context: Context) {
        val ep =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                WatchdogEntryPoint::class.java,
            )
        val activeDest = ep.destinationRepository().observeActiveAlarm().first()
        if (activeDest == null) {
            ep.watchdogScheduler().cancelWatchdog()
            ep.geofenceManager().unregisterBackupGeofence()
            return
        }

        val tracking = ep.trackingSessionManager().trackingState.value
        val alarmState = ep.alarmStateHolder().state.value

        val trackingAlive = tracking.isTracking && TrackingForegroundService.isServiceRunning
        if (!trackingAlive &&
            !tracking.alarmTriggered &&
            !alarmState.isRinging &&
            !alarmState.isSnoozed
        ) {
            val started =
                runCatching {
                    val intent =
                        Intent(context, TrackingForegroundService::class.java).apply {
                            action = TrackingForegroundService.ACTION_START
                            putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, activeDest.id)
                            putExtra(TrackingForegroundService.EXTRA_IS_RECOVERY, true)
                        }
                    ContextCompat.startForegroundService(context, intent)
                    true
                }.getOrDefault(false)

            if (started) {
                ep.tripRecorder().logEvent(
                    eventType = TripEventType.SERVICE_RESTARTED_BY_WATCHDOG,
                    batteryPercent = ep.systemHealthMonitor().readBatteryPercent(),
                    serviceState = "RESTARTED",
                )
            } else {
                postRecoveryPromptNotification(context, activeDest.name)
            }
            ep.geofenceManager().registerBackupGeofence(activeDest)
        }

        // Re-arm next 5-minute alarm watchdog ping while trip remains active
        ep.watchdogScheduler().scheduleNextPing()
    }

    internal fun postRecoveryPromptNotification(
        context: Context,
        destName: String,
    ) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "tracking_recovery_channel"
        val strings = context.appStrings()
        val channel =
            NotificationChannel(
                channelId,
                strings.get(R.string.channel_recovery_name),
                NotificationManager.IMPORTANCE_HIGH,
            )
        nm.createNotificationChannel(channel)

        val openApp =
            PendingIntent.getActivity(
                context,
                6100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val notification =
            NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(strings.get(R.string.notif_recovery_title))
                .setContentText(strings.get(R.string.notif_recovery_body, destName))
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setAutoCancel(true)
                .setContentIntent(openApp)
                .build()

        nm.notify(6101, notification)
    }
}

@Singleton
class TrackingWatchdogScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        fun startWatchdog() {
            val workRequest =
                PeriodicWorkRequestBuilder<TrackingWatchdogWorker>(
                    15,
                    TimeUnit.MINUTES,
                ).build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                workRequest,
            )
            scheduleNextPing()
        }

        fun scheduleNextPing() {
            val triggerAt = System.currentTimeMillis() + WATCHDOG_PING_INTERVAL_MS
            val pending = pingPendingIntent()
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }

        fun cancelWatchdog() {
            WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
            alarmManager.cancel(pingPendingIntent())
        }

        private fun pingPendingIntent(): PendingIntent {
            val intent =
                Intent(context, TrackingWatchdogReceiver::class.java).apply {
                    action = ACTION_WATCHDOG_PING
                }
            return PendingIntent.getBroadcast(
                context,
                PING_REQ_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        companion object {
            const val ACTION_WATCHDOG_PING = "com.destinationalarm.app.action.WATCHDOG_PING"
            private const val WORK_NAME = "nearby_alert_tracking_watchdog"
            private const val WATCHDOG_PING_INTERVAL_MS = 5 * 60 * 1000L
            private const val PING_REQ_CODE = 6002
        }
    }
