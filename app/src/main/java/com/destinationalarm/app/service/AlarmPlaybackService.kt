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
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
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
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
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

    @Inject lateinit var strings: AppStrings

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var triggerJob: Job? = null
    private var escalationJob: Job? = null
    private var snoozeJob: Job? = null
    private var fallbackTone: ToneGenerator? = null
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

    // stopSelf(id) is ignored when a newer start is on its way; plain stopSelf() would crash the app then.
    @Volatile private var latestStartId = 0

    override fun onCreate() {
        super.onCreate()
        ensureAlarmChannel()
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        latestStartId = startId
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

                val fromSnooze = intent?.getBooleanExtra(EXTRA_FROM_SNOOZE, false) ?: false
                if (isDuplicateTrigger(destId, isTestAlarm, fromSnooze)) {
                    // GPS engine and backup geofence can both report arrival. Do not restart the
                    // escalation or cut a snooze short, but startForegroundService() still needs an answer.
                    val current = alarmStateHolder.state.value
                    if (current.isSnoozed) {
                        startForegroundSnoozeNotification(current.destinationName)
                    } else {
                        startForegroundAlarmNotification(destName, distanceMeters, current.isEscalated, isTestAlarm)
                    }
                    if (AlarmLauncher.onDelivered(intent, flags)) stopSelf(startId)
                    return START_REDELIVER_INTENT
                }

                startForegroundAlarmNotification(
                    destinationName = destName,
                    distanceMeters = distanceMeters,
                    isEscalated = false,
                    isTestAlarm = isTestAlarm,
                )
                if (AlarmLauncher.onDelivered(intent, flags)) {
                    stopSelf(startId)
                    return START_NOT_STICKY
                }

                triggerJob?.cancel()
                triggerJob =
                    serviceScope.launch {
                        val settings =
                            runCatching {
                                withTimeoutOrNull(SETTINGS_TIMEOUT_MS) { settingsRepository.settings.first() }
                            }.getOrNull() ?: AppSettings()
                        ensureActive() // runCatching swallows cancellation: Stop may have been pressed meanwhile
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
        // If the process is killed while ringing, ring again instead of going silent.
        return START_REDELIVER_INTENT
    }

    private fun isDuplicateTrigger(
        destinationId: Long,
        isTestAlarm: Boolean,
        fromSnooze: Boolean,
    ): Boolean {
        val current = alarmStateHolder.state.value
        val sameTrip = !isTestAlarm && !current.isTestAlarm && current.destinationId == destinationId
        val ringing = current.isRinging && escalationJob?.isActive == true
        val snoozed = current.isSnoozed && snoozeJob?.isActive == true && !fromSnooze
        return sameTrip && (ringing || snoozed)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        stopPlaybackResources()
        // A stale "ringing" flag would block recovery and the alarm of the next trip.
        alarmStateHolder.reset()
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
        snoozeJob?.cancel()
        snoozeJob = null
        snoozeScheduler.cancelSnooze()
        releaseWakeLock()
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
            stopSelf(latestStartId)
            return
        }

        wearBridge.notifyTripCancelled(current.destinationId, current.destinationName)
        serviceScope.launch {
            try {
                withContext(NonCancellable) {
                    tripControlUseCase.cancelTrip()
                }
            } finally {
                stopSelf(latestStartId)
            }
        }
    }

    private fun snoozeAlarmForOneMinute() {
        val current = alarmStateHolder.state.value
        if (!current.isRinging) {
            if (snoozeJob?.isActive != true) stopSelf(latestStartId)
            return
        }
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

        // Without exact-alarm access (the Android 14+ default) AlarmManager may deliver a 1-minute snooze
        // many minutes late and may not start this service at all. Stay in the foreground and time it here;
        // the AlarmManager alarm above only covers the process being killed.
        startForegroundSnoozeNotification(current.destinationName)
        acquireWakeLock()
        snoozeJob =
            serviceScope.launch {
                delay((snoozeUntil - System.currentTimeMillis()).coerceAtLeast(0L))
                AlarmLauncher.ring(this@AlarmPlaybackService, snoozeScheduler.ringAgainIntent(current))
            }
    }

    private fun startMediaPlayer(
        toneUriString: String?,
        initialGain: Float,
    ) {
        mediaPlayer?.release()
        mediaPlayer = null
        stopFallbackTone()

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
                    player.setOnErrorListener { failed, what, extra ->
                        Log.e(TAG, "Alarm tone failed while ringing ($what/$extra)")
                        if (mediaPlayer === failed) {
                            mediaPlayer = null
                            failed.release()
                            startFallbackTone()
                        }
                        true
                    }
                    // Calls default to the quiet earpiece; Android 8 cannot be told otherwise.
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && isAlarmMutedByDnd()) {
                        player.preferredDevice = builtInSpeaker()
                    }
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
        startFallbackTone()
    }

    /** Synthesized tone for phones whose alarm sound is missing, deleted or set to "None". */
    private fun startFallbackTone() {
        stopFallbackTone()
        fallbackTone =
            runCatching {
                ToneGenerator(AudioManager.STREAM_ALARM, ToneGenerator.MAX_VOLUME).apply {
                    startTone(ToneGenerator.TONE_SUP_CONGESTION)
                }
            }.onFailure { Log.e(TAG, "Fallback tone unavailable", it) }.getOrNull()
    }

    private fun stopFallbackTone() {
        fallbackTone?.let { tone ->
            runCatching {
                tone.stopTone()
                tone.release()
            }
        }
        fallbackTone = null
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
                    .setUsage(
                        if (isAlarmMutedByDnd()) {
                            VibrationAttributes.USAGE_COMMUNICATION_REQUEST
                        } else {
                            VibrationAttributes.USAGE_ALARM
                        },
                    )
                    .build()
            vibrator.vibrate(effect, vibAttrs)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, alarmAudioAttributes())
        }
    }

    private fun stopPlaybackResources() {
        triggerJob?.cancel()
        triggerJob = null
        escalationJob?.cancel()
        escalationJob = null
        snoozeJob?.cancel()
        snoozeJob = null
        stopFallbackTone()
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
            isCallAudioInterrupted && !mustOverrideInterruption() ->
                (lastTargetVolumeScalar * 0.15f).coerceAtMost(
                    0.15f,
                )
            isVoiceDucking -> (lastTargetVolumeScalar * 0.25f).coerceAtLeast(0.08f)
            else -> lastTargetVolumeScalar
        }

    /** Another app that grabs audio focus and never returns it must not mute the escalated alarm. */
    private fun mustOverrideInterruption(): Boolean =
        alarmStateHolder.state.value.isEscalated && audioManager.mode == AudioManager.MODE_NORMAL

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
            .setUsage(
                if (isAlarmMutedByDnd()) AudioAttributes.USAGE_VOICE_COMMUNICATION else AudioAttributes.USAGE_ALARM,
            )
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    /**
     * Do Not Disturb can mute alarms ("Total silence", or alarms not allowed), and Android 15+ gives apps no way
     * to lift that. Only calls stay audible, so the arrival alarm the user armed is then played as one.
     */
    private fun isAlarmMutedByDnd(): Boolean = audioManager.isStreamMute(AudioManager.STREAM_ALARM)

    private fun builtInSpeaker(): AudioDeviceInfo? =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }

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
        enterForeground(ALARM_NOTIFICATION_ID, notification)
        notificationManager.cancel(SNOOZE_NOTIFICATION_ID)
        notificationManager.cancel(AlarmLauncher.FALLBACK_NOTIFICATION_ID)
    }

    private fun startForegroundSnoozeNotification(destinationName: String) {
        val stopPending =
            PendingIntent.getService(
                this,
                4002,
                Intent(this, AlarmPlaybackService::class.java).apply { action = ACTION_STOP_ALARM },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        val notification =
            NotificationCompat.Builder(this, SNOOZE_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_launcher_foreground)
                .setContentTitle(strings.get(R.string.notif_snoozed_title, destinationName))
                .setContentText(strings.get(R.string.notif_snoozed_body))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .addAction(0, strings.get(R.string.notif_stop_alarm), stopPending)
                .build()
        enterForeground(SNOOZE_NOTIFICATION_ID, notification)
        notificationManager.cancel(ALARM_NOTIFICATION_ID)
    }

    /** Ringing matters more than foreground status: if Android refuses, show the notification and carry on. */
    private fun enterForeground(
        id: Int,
        notification: Notification,
    ) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(id, notification)
            }
        }.onFailure {
            Log.e(TAG, "Alarm foreground start refused, ringing anyway", it)
            runCatching { notificationManager.notify(id, notification) }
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
                isTestAlarm -> strings.get(R.string.notif_alarm_title_test, destinationName)
                isEscalated -> strings.get(R.string.notif_alarm_title_escalated, destinationName)
                else -> strings.get(R.string.notif_alarm_title, destinationName)
            }
        val canFullScreen =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                notificationManager.canUseFullScreenIntent()
            } else {
                true
            }
        val distText =
            if (isTestAlarm) {
                strings.get(R.string.notif_alarm_body_test)
            } else if (!canFullScreen) {
                strings.get(R.string.notif_alarm_body_tap, DistanceCalculator.formatDistance(distanceMeters))
            } else {
                strings.get(R.string.notif_alarm_body, DistanceCalculator.formatDistance(distanceMeters))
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
                // Do not use setSilent(): it is documented to stop the notification from popping up, and may
                // affect the full-screen intent too. The channel itself has no sound.
                .setContentIntent(fullScreenPending)
                .addAction(0, strings.get(R.string.notif_stop_alarm), stopPending)
                .addAction(0, strings.get(R.string.notif_snooze_1m), snoozePending)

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
                strings.get(R.string.channel_alarm_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = strings.get(R.string.channel_alarm_desc)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                setSound(null, null) // MediaPlayer plays directly on USAGE_ALARM stream
                enableVibration(false)
            }
        notificationManager.createNotificationChannel(channel)
        notificationManager.createNotificationChannel(
            NotificationChannel(
                SNOOZE_CHANNEL_ID,
                strings.get(R.string.channel_snooze_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { lockscreenVisibility = Notification.VISIBILITY_PUBLIC },
        )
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
        const val EXTRA_FROM_SNOOZE = "extra_from_snooze"

        private const val ALARM_CHANNEL_ID = "destination_wakeup_alarm_channel"
        private const val ALARM_NOTIFICATION_ID = 3001
        private const val SNOOZE_CHANNEL_ID = "destination_alarm_snooze_channel"
        private const val SNOOZE_NOTIFICATION_ID = 3002
        private const val SETTINGS_TIMEOUT_MS = 2_000L
        private const val TAG = "AlarmPlayback"
    }
}
