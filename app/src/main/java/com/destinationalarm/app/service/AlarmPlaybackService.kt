package com.destinationalarm.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.destinationalarm.app.R
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.domain.alarm.AlarmEscalationPolicy
import com.destinationalarm.app.domain.alarm.AlarmRuntimeState
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.VibrationPattern
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.domain.util.DistanceCalculator
import com.destinationalarm.app.domain.wear.WearBridge
import com.destinationalarm.app.ui.alarm.AlarmActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class AlarmPlaybackService : Service() {
    @Inject lateinit var settingsRepository: SettingsRepository

    @Inject lateinit var alarmStateHolder: AlarmStateHolder

    @Inject lateinit var tripControlUseCase: TripControlUseCase

    @Inject lateinit var snoozeScheduler: SnoozeScheduler

    @Inject lateinit var alarmVoicePlayer: AlarmVoicePlayer

    @Inject lateinit var wearBridge: WearBridge

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var escalationJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var previousAlarmVolume: Int? = null
    private var currentVibrationPattern: VibrationPattern? = null
    private var lastTargetVolumeScalar: Float = 0.3f
    private var isVoiceDucking: Boolean = false
    private var isCallAudioInterrupted: Boolean = false

    private val focusChangeListener =
        AudioManager.OnAudioFocusChangeListener { focusChange ->
            when (focusChange) {
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK,
                -> {
                    isCallAudioInterrupted = true
                    alarmVoicePlayer.stopSpeaking()
                    applyLoopPlayerGain()
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    isCallAudioInterrupted = false
                    applyLoopPlayerGain()
                }
            }
        }

    private val notificationManager by lazy {
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }
    private val audioManager by lazy {
        getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    private val powerManager by lazy {
        getSystemService(Context.POWER_SERVICE) as PowerManager
    }

    override fun onCreate() {
        super.onCreate()
        ensureAlarmChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        when (intent?.action) {
            ACTION_STOP_ALARM -> {
                stopAlarmAndClearTrip()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE_1M -> {
                snoozeAlarmForOneMinute()
                return START_NOT_STICKY
            }
            ACTION_TRIGGER_ALARM, null -> {
                val destId = intent?.getLongExtra(EXTRA_DESTINATION_ID, -1L) ?: -1L
                val destName =
                    intent?.getStringExtra(EXTRA_DESTINATION_NAME)
                        ?.takeIf { it.isNotBlank() } ?: "Your Destination"
                val destAddress = intent?.getStringExtra(EXTRA_DESTINATION_ADDRESS).orEmpty()
                val distanceMeters = intent?.getDoubleExtra(EXTRA_DISTANCE_METERS, 0.0) ?: 0.0
                val isTestAlarm = intent?.getBooleanExtra(EXTRA_IS_TEST_ALARM, false) ?: false

                startForegroundAlarmNotification(
                    destinationName = destName,
                    distanceMeters = distanceMeters,
                    isEscalated = false,
                    isTestAlarm = isTestAlarm,
                )

                serviceScope.launch {
                    val settings = settingsRepository.settings.first()
                    startRinging(
                        destinationId = destId,
                        destinationName = destName,
                        destinationAddress = destAddress,
                        distanceMeters = distanceMeters,
                        isTestAlarm = isTestAlarm,
                        settings = settings,
                    )
                }
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopPlaybackResources()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startRinging(
        destinationId: Long,
        destinationName: String,
        destinationAddress: String,
        distanceMeters: Double,
        isTestAlarm: Boolean,
        settings: AppSettings,
    ) {
        snoozeScheduler.cancelSnooze()
        acquireWakeLock()

        alarmStateHolder.update {
            AlarmRuntimeState(
                isRinging = true,
                isSnoozed = false,
                isEscalated = false,
                isTestAlarm = isTestAlarm,
                destinationId = destinationId,
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                distanceMeters = distanceMeters,
                elapsedSeconds = 0L,
                snoozeUntilMs = null,
            )
        }

        val initialSnapshot =
            AlarmEscalationPolicy.evaluate(
                elapsedSeconds = 0L,
                targetVolumePercent = settings.alarmVolumePercent,
                gradualIncrease = settings.gradualVolumeIncrease,
                configuredVibration = settings.vibrationPattern,
            )

        ensureSystemAlarmStreamAudible(
            targetPercent = settings.alarmVolumePercent,
            forceMax = false,
        )
        lastTargetVolumeScalar = initialSnapshot.volumeScalar
        isVoiceDucking = false
        isCallAudioInterrupted = false
        requestAlarmAudioFocus()
        startMediaPlayer(settings.alarmToneUri, effectiveLoopGain())
        startVibration(initialSnapshot.effectiveVibration)
        if (!isTestAlarm) {
            wearBridge.notifyArrived(
                tripId = destinationId,
                destinationName = destinationName,
                remainingMeters = distanceMeters,
                radiusMeters = 0,
            )
        }
        if (settings.voiceEnabled) {
            alarmVoicePlayer.speakArrival(
                language = settings.voiceLanguage,
                speechRate = settings.voiceSpeechRate,
                onDuckAlarmAudio = { duck ->
                    isVoiceDucking = duck
                    applyLoopPlayerGain()
                },
            )
        }
        launchLockScreenUi(
            destinationName = destinationName,
            destinationAddress = destinationAddress,
            distanceMeters = distanceMeters,
            isTestAlarm = isTestAlarm,
        )

        escalationJob?.cancel()
        escalationJob =
            serviceScope.launch {
                var elapsed = 0L
                while (isActive) {
                    val snapshot =
                        AlarmEscalationPolicy.evaluate(
                            elapsedSeconds = elapsed,
                            targetVolumePercent = settings.alarmVolumePercent,
                            gradualIncrease = settings.gradualVolumeIncrease,
                            configuredVibration = settings.vibrationPattern,
                        )

                    lastTargetVolumeScalar = snapshot.volumeScalar
                    applyLoopPlayerGain()

                    if (snapshot.forceMaxSystemAlarmStream) {
                        ensureSystemAlarmStreamAudible(100, forceMax = true)
                    }

                    if (snapshot.effectiveVibration != currentVibrationPattern) {
                        startVibration(snapshot.effectiveVibration)
                    }

                    val wasEscalated = alarmStateHolder.state.value.isEscalated
                    alarmStateHolder.update {
                        it.copy(
                            elapsedSeconds = elapsed,
                            isEscalated = snapshot.isEscalated,
                        )
                    }

                    if (snapshot.isEscalated && !wasEscalated) {
                        notificationManager.notify(
                            ALARM_NOTIFICATION_ID,
                            buildAlarmNotification(
                                destinationName = destinationName,
                                distanceMeters = distanceMeters,
                                isEscalated = true,
                                isTestAlarm = isTestAlarm,
                            ),
                        )
                    }

                    delay(1_000L)
                    elapsed += 1L
                }
            }
    }

    private fun stopAlarmAndClearTrip() {
        val current = alarmStateHolder.state.value
        val wasTest = current.isTestAlarm
        snoozeScheduler.cancelSnooze()
        stopPlaybackResources()
        alarmStateHolder.reset()
        stopForeground(STOP_FOREGROUND_REMOVE)

        if (wasTest) {
            stopSelf()
            return
        }

        wearBridge.notifyTripCancelled(current.destinationId, current.destinationName)
        serviceScope.launch {
            try {
                withContext(NonCancellable) {
                    tripControlUseCase.cancelTrip()
                }
            } finally {
                stopSelf()
            }
        }
    }

    private fun snoozeAlarmForOneMinute() {
        val current = alarmStateHolder.state.value
        stopPlaybackResources()

        val snoozeUntil =
            snoozeScheduler.scheduleSnooze(
                destinationId = current.destinationId,
                destinationName = current.destinationName.ifBlank { "Your Destination" },
                destinationAddress = current.destinationAddress,
                distanceMeters = current.distanceMeters,
                isTestAlarm = current.isTestAlarm,
            )

        alarmStateHolder.update {
            it.copy(
                isRinging = false,
                isSnoozed = true,
                isEscalated = false,
                snoozeUntilMs = snoozeUntil,
            )
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun startMediaPlayer(
        toneUriString: String?,
        initialGain: Float,
    ) {
        mediaPlayer?.release()
        mediaPlayer = null

        val candidateUris =
            listOfNotNull(
                toneUriString?.let { Uri.parse(it) },
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION),
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            )

        val attributes = alarmAudioAttributes()
        for (uri in candidateUris) {
            val player = MediaPlayer()
            val started =
                runCatching {
                    player.setAudioAttributes(attributes)
                    player.setDataSource(this, uri)
                    player.isLooping = true
                    player.setVolume(initialGain, initialGain)
                    player.prepare()
                    player.start()
                    true
                }.getOrDefault(false)

            if (started) {
                mediaPlayer = player
                return
            } else {
                player.release()
            }
        }
    }

    private fun startVibration(pattern: VibrationPattern) {
        currentVibrationPattern = pattern
        val vibrator = resolveVibrator() ?: return
        vibrator.cancel()

        if (pattern == VibrationPattern.OFF) return

        val timings =
            when (pattern) {
                VibrationPattern.STRONG_PULSE -> longArrayOf(0L, 700L, 350L, 700L, 350L)
                VibrationPattern.CONTINUOUS -> longArrayOf(0L, 1200L, 200L)
                VibrationPattern.GENTLE -> longArrayOf(0L, 350L, 700L)
                VibrationPattern.OFF -> return
            }
        val amplitudes =
            when (pattern) {
                VibrationPattern.STRONG_PULSE -> intArrayOf(0, 255, 0, 255, 0)
                VibrationPattern.CONTINUOUS -> intArrayOf(0, 255, 0)
                VibrationPattern.GENTLE -> intArrayOf(0, 140, 0)
                VibrationPattern.OFF -> return
            }

        val effect = VibrationEffect.createWaveform(timings, amplitudes, 0)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val vibAttrs =
                VibrationAttributes.Builder()
                    .setUsage(VibrationAttributes.USAGE_ALARM)
                    .build()
            vibrator.vibrate(effect, vibAttrs)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, alarmAudioAttributes())
        }
    }

    private fun stopPlaybackResources() {
        escalationJob?.cancel()
        escalationJob = null
        alarmVoicePlayer.stopSpeaking()
        isVoiceDucking = false
        isCallAudioInterrupted = false

        mediaPlayer?.let { player ->
            runCatching {
                if (player.isPlaying) player.stop()
                player.release()
            }
        }
        mediaPlayer = null

        resolveVibrator()?.cancel()
        currentVibrationPattern = null

        abandonAlarmAudioFocus()
        restoreSystemAlarmStreamVolume()
        releaseWakeLock()
    }

    private fun ensureSystemAlarmStreamAudible(
        targetPercent: Int,
        forceMax: Boolean,
    ) {
        runCatching {
            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            val currentVol = audioManager.getStreamVolume(AudioManager.STREAM_ALARM)
            if (previousAlarmVolume == null) {
                previousAlarmVolume = currentVol
            }
            val desired =
                if (forceMax) {
                    maxVol
                } else {
                    ((maxVol * targetPercent.coerceIn(20, 100)) / 100f).roundToInt().coerceAtLeast(1)
                }
            if (currentVol < desired) {
                audioManager.setStreamVolume(AudioManager.STREAM_ALARM, desired, 0)
            }
        }
    }

    private fun restoreSystemAlarmStreamVolume() {
        val prev = previousAlarmVolume ?: return
        previousAlarmVolume = null
        runCatching {
            audioManager.setStreamVolume(AudioManager.STREAM_ALARM, prev, 0)
        }
    }

    private fun effectiveLoopGain(): Float =
        when {
            isCallAudioInterrupted -> (lastTargetVolumeScalar * 0.15f).coerceAtMost(0.15f)
            isVoiceDucking -> (lastTargetVolumeScalar * 0.25f).coerceAtLeast(0.08f)
            else -> lastTargetVolumeScalar
        }

    private fun applyLoopPlayerGain() {
        val gain = effectiveLoopGain()
        mediaPlayer?.let { player ->
            runCatching {
                player.setVolume(gain, gain)
            }
        }
    }

    private fun requestAlarmAudioFocus() {
        val req =
            AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(alarmAudioAttributes())
                .setOnAudioFocusChangeListener(focusChangeListener)
                .setWillPauseWhenDucked(false)
                .build()
        audioFocusRequest = req
        audioManager.requestAudioFocus(req)
    }

    private fun abandonAlarmAudioFocus() {
        audioFocusRequest?.let { req ->
            audioManager.abandonAudioFocusRequest(req)
        }
        audioFocusRequest = null
    }

    private fun alarmAudioAttributes(): AudioAttributes =
        AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    private fun resolveVibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        runCatching {
            wakeLock =
                powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "DestinationAlarm::AlarmRingWakeLock",
                ).apply {
                    acquire(10 * 60 * 1000L)
                }
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            runCatching {
                if (wl.isHeld) wl.release()
            }
        }
        wakeLock = null
    }

    private fun launchLockScreenUi(
        destinationName: String,
        destinationAddress: String,
        distanceMeters: Double,
        isTestAlarm: Boolean,
    ) {
        val intent =
            buildAlarmActivityIntent(
                destinationName = destinationName,
                destinationAddress = destinationAddress,
                distanceMeters = distanceMeters,
                isTestAlarm = isTestAlarm,
            )
        runCatching { startActivity(intent) }
    }

    private fun startForegroundAlarmNotification(
        destinationName: String,
        distanceMeters: Double,
        isEscalated: Boolean,
        isTestAlarm: Boolean,
    ) {
        val notification =
            buildAlarmNotification(
                destinationName = destinationName,
                distanceMeters = distanceMeters,
                isEscalated = isEscalated,
                isTestAlarm = isTestAlarm,
            )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                ALARM_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
            )
        } else {
            startForeground(ALARM_NOTIFICATION_ID, notification)
        }
    }

    private fun buildAlarmNotification(
        destinationName: String,
        distanceMeters: Double,
        isEscalated: Boolean,
        isTestAlarm: Boolean,
    ): Notification {
        val title =
            when {
                isTestAlarm -> "TEST ALARM • $destinationName"
                isEscalated -> "URGENT: Wake up! $destinationName"
                else -> "Wake up! Reaching $destinationName"
            }
        val canFullScreen =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                notificationManager.canUseFullScreenIntent()
            } else {
                true
            }
        val distText =
            if (isTestAlarm) {
                "Test alarm ring — verify sound, vibration & lock screen"
            } else if (!canFullScreen) {
                "${DistanceCalculator.formatDistance(distanceMeters)} away • Tap to open Stop & Snooze"
            } else {
                "You are ${DistanceCalculator.formatDistance(distanceMeters)} from your stop"
            }

        val fullScreenPending =
            PendingIntent.getActivity(
                this,
                4001,
                buildAlarmActivityIntent(destinationName, "", distanceMeters, isTestAlarm),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val stopPending =
            PendingIntent.getService(
                this,
                4002,
                Intent(this, AlarmPlaybackService::class.java).apply { action = ACTION_STOP_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val snoozePending =
            PendingIntent.getService(
                this,
                4003,
                Intent(this, AlarmPlaybackService::class.java).apply { action = ACTION_SNOOZE_1M },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )

        val builder =
            NotificationCompat.Builder(this, ALARM_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(title)
                .setContentText(distText)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setSilent(true) // Audio/vibration managed directly by AlarmPlaybackService via USAGE_ALARM
                .setContentIntent(fullScreenPending)
                .addAction(0, getString(R.string.notif_stop_alarm), stopPending)
                .addAction(0, getString(R.string.notif_snooze_1m), snoozePending)

        if (canFullScreen) {
            builder.setFullScreenIntent(fullScreenPending, true)
        }
        return builder.build()
    }

    private fun buildAlarmActivityIntent(
        destinationName: String,
        destinationAddress: String,
        distanceMeters: Double,
        isTestAlarm: Boolean,
    ): Intent =
        Intent(this, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_DESTINATION_NAME, destinationName)
            putExtra(EXTRA_DESTINATION_ADDRESS, destinationAddress)
            putExtra(EXTRA_DISTANCE_METERS, distanceMeters)
            putExtra(EXTRA_IS_TEST_ALARM, isTestAlarm)
        }

    private fun ensureAlarmChannel() {
        val channel =
            NotificationChannel(
                ALARM_CHANNEL_ID,
                "Wake-Up Destination Alarm",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Full-screen alarm alerts when you reach your bus stop"
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                setSound(null, null) // MediaPlayer plays directly on USAGE_ALARM stream
                enableVibration(false)
            }
        notificationManager.createNotificationChannel(channel)
    }

    companion object {
        const val ACTION_TRIGGER_ALARM = "com.destinationalarm.app.action.TRIGGER_ALARM"
        const val ACTION_STOP_ALARM = "com.destinationalarm.app.action.STOP_ALARM"
        const val ACTION_SNOOZE_1M = "com.destinationalarm.app.action.SNOOZE_1M"

        const val EXTRA_DESTINATION_ID = "extra_destination_id"
        const val EXTRA_DESTINATION_NAME = "extra_destination_name"
        const val EXTRA_DESTINATION_ADDRESS = "extra_destination_address"
        const val EXTRA_DISTANCE_METERS = "extra_distance_meters"
        const val EXTRA_IS_TEST_ALARM = "extra_is_test_alarm"

        private const val ALARM_CHANNEL_ID = "destination_wakeup_alarm_channel"
        private const val ALARM_NOTIFICATION_ID = 3001
    }
}
