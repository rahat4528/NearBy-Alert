package com.destinationalarm.app.data.health

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.location.LocationManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.destinationalarm.app.domain.health.HealthCheckInput
import com.destinationalarm.app.domain.health.HealthWarning
import com.destinationalarm.app.domain.health.TrackingHealthEvaluator
import com.destinationalarm.app.domain.tracking.TrackingState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

data class DevicePermissionStatus(
    val hasFineLocation: Boolean,
    val hasBackgroundLocation: Boolean,
    val hasNotifications: Boolean,
    val canUseFullScreenIntent: Boolean,
    val canScheduleExactAlarms: Boolean,
    val isBatteryOptimizationIgnored: Boolean,
    val isGpsEnabled: Boolean,
    val hasActivityRecognition: Boolean = true,
)

@Singleton
class SystemHealthMonitor
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        fun getPermissionAndSystemStatus(): DevicePermissionStatus {
            val fine =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACCESS_FINE_LOCATION,
                ) == PackageManager.PERMISSION_GRANTED

            val background =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACCESS_BACKGROUND_LOCATION,
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }

            val notifications =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED &&
                        NotificationManagerCompat.from(context).areNotificationsEnabled()
                } else {
                    NotificationManagerCompat.from(context).areNotificationsEnabled()
                }

            val notificationManager =
                context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val fullScreenIntent =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    notificationManager.canUseFullScreenIntent()
                } else {
                    true
                }

            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val exactAlarms =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    alarmManager.canScheduleExactAlarms()
                } else {
                    true
                }

            val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            val batteryIgnored = powerManager.isIgnoringBatteryOptimizations(context.packageName)

            val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val gpsEnabled =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    locationManager.isLocationEnabled
                } else {
                    @Suppress("DEPRECATION")
                    locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                        locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                }

            val activityRecognition =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.ACTIVITY_RECOGNITION,
                    ) == PackageManager.PERMISSION_GRANTED
                } else {
                    true
                }

            return DevicePermissionStatus(
                hasFineLocation = fine,
                hasBackgroundLocation = background,
                hasNotifications = notifications,
                canUseFullScreenIntent = fullScreenIntent,
                canScheduleExactAlarms = exactAlarms,
                isBatteryOptimizationIgnored = batteryIgnored,
                isGpsEnabled = gpsEnabled,
                hasActivityRecognition = activityRecognition,
            )
        }

        fun evaluateTrackingHealth(
            trackingState: TrackingState,
            trackingStartedTimestampMs: Long?,
        ): List<HealthWarning> {
            val status = getPermissionAndSystemStatus()
            val (batteryPercent, isCharging) = readBatteryStatus()
            return TrackingHealthEvaluator.evaluate(
                HealthCheckInput(
                    isTrackingActive = trackingState.isTracking,
                    isGpsEnabled = status.isGpsEnabled,
                    hasFineLocationPermission = status.hasFineLocation,
                    hasBackgroundLocationPermission = status.hasBackgroundLocation,
                    batteryPercent = batteryPercent,
                    isCharging = isCharging,
                    lastValidFixTimestampMs = trackingState.lastValidFixTimestampMs,
                    trackingStartedTimestampMs = trackingStartedTimestampMs,
                    nowMs = System.currentTimeMillis(),
                    canUseFullScreenIntent = status.canUseFullScreenIntent,
                    isAlarmMuted =
                        (context.getSystemService(Context.AUDIO_SERVICE) as AudioManager)
                            .isStreamMute(AudioManager.STREAM_ALARM),
                ),
            )
        }

        fun readBatteryPercent(): Int = readBatteryStatus().first

        private fun readBatteryStatus(): Pair<Int, Boolean> {
            val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1

            val percent =
                if (level >= 0 && scale > 0) {
                    (level * 100) / scale
                } else {
                    100
                }
            val charging =
                status == BatteryManager.BATTERY_STATUS_CHARGING ||
                    status == BatteryManager.BATTERY_STATUS_FULL
            return percent to charging
        }
    }
