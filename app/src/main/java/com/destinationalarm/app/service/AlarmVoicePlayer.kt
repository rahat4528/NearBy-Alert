package com.destinationalarm.app.service

import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.voice.NumberToBanglaFormatter
import com.destinationalarm.app.domain.voice.TtsAvailability
import com.destinationalarm.app.domain.voice.VoiceFallbackPlayer
import com.destinationalarm.app.domain.voice.VoiceLanguage
import com.destinationalarm.app.domain.voice.VoicePromptKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Handles spoken Bangla (bn-BD) and English announcements over USAGE_ALARM.
 * Debug builds exercise placeholder raw clips isolated in `src/debug/res/raw/`;
 * release builds bind [VoiceFallbackPlayer] as a no-op with no raw placeholders bundled.
 */
@Singleton
class AlarmVoicePlayer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val voiceFallbackPlayer: VoiceFallbackPlayer,
    ) {
        private val engineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

        private var tts: TextToSpeech? = null
        private var isTtsInitialized = false
        private var voiceFocusRequest: AudioFocusRequest? = null
        private var duckRestoreJob: Job? = null
        private var currentDuckCallback: ((Boolean) -> Unit)? = null

        private val _availability =
            MutableStateFlow(
                mapOf(
                    VoiceLanguage.BANGLA to TtsAvailability.CHECKING,
                    VoiceLanguage.ENGLISH to TtsAvailability.CHECKING,
                ),
            )
        val availability: StateFlow<Map<VoiceLanguage, TtsAvailability>> = _availability.asStateFlow()

        private val focusChangeListener =
            AudioManager.OnAudioFocusChangeListener { focusChange ->
                when (focusChange) {
                    // Phone call or higher-priority transient interruption: stop voice playback cleanly
                    AudioManager.AUDIOFOCUS_LOSS,
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
                    -> stopSpeaking()
                }
            }

        fun warmUpAndCheckAvailability() {
            if (tts != null) {
                refreshAvailabilityLocked()
                return
            }
            tts =
                TextToSpeech(context) { status ->
                    if (status == TextToSpeech.SUCCESS) {
                        isTtsInitialized = true
                        refreshAvailabilityLocked()
                    } else {
                        isTtsInitialized = false
                        _availability.value =
                            mapOf(
                                VoiceLanguage.BANGLA to TtsAvailability.UNSUPPORTED_OR_ERROR,
                                VoiceLanguage.ENGLISH to TtsAvailability.UNSUPPORTED_OR_ERROR,
                            )
                    }
                }
        }

        fun refreshAvailability() {
            if (tts == null) {
                warmUpAndCheckAvailability()
            } else {
                refreshAvailabilityLocked()
            }
        }

        fun buildInstallTtsDataIntent(): Intent = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA)

        fun speakThreshold(
            language: VoiceLanguage,
            distanceMeters: Double,
            speechRate: Float,
            onDuckAlarmAudio: (Boolean) -> Unit = {},
        ) {
            val text = buildThresholdUtterance(language, distanceMeters)
            speakOrFallback(
                text = text,
                language = language,
                kind = VoicePromptKind.THRESHOLD_APPROACHING,
                distanceMeters = distanceMeters,
                speechRate = speechRate,
                onDuckAlarmAudio = onDuckAlarmAudio,
            )
        }

        fun speakArrival(
            language: VoiceLanguage,
            speechRate: Float,
            onDuckAlarmAudio: (Boolean) -> Unit = {},
        ) {
            val text =
                when (language) {
                    VoiceLanguage.BANGLA -> context.getString(R.string.voice_spoken_arrival_bn)
                    VoiceLanguage.ENGLISH -> context.getString(R.string.voice_spoken_arrival_en)
                }
            speakOrFallback(
                text = text,
                language = language,
                kind = VoicePromptKind.FINAL_ARRIVAL,
                distanceMeters = 0.0,
                speechRate = speechRate,
                onDuckAlarmAudio = onDuckAlarmAudio,
            )
        }

        fun previewVoice(
            language: VoiceLanguage,
            speechRate: Float,
        ) {
            val text =
                when (language) {
                    VoiceLanguage.BANGLA -> context.getString(R.string.voice_spoken_preview_bn)
                    VoiceLanguage.ENGLISH -> context.getString(R.string.voice_spoken_preview_en)
                }
            speakOrFallback(
                text = text,
                language = language,
                kind = VoicePromptKind.THRESHOLD_APPROACHING,
                distanceMeters = 500.0,
                speechRate = speechRate,
                onDuckAlarmAudio = {},
            )
        }

        fun stopSpeaking() {
            duckRestoreJob?.cancel()
            duckRestoreJob = null
            runCatching { tts?.stop() }
            voiceFallbackPlayer.stop()
            currentDuckCallback?.invoke(false)
            currentDuckCallback = null
            abandonVoiceAudioFocus()
        }

        fun release() {
            stopSpeaking()
            runCatching { tts?.shutdown() }
            tts = null
            isTtsInitialized = false
        }

        private fun speakOrFallback(
            text: String,
            language: VoiceLanguage,
            kind: VoicePromptKind,
            distanceMeters: Double,
            speechRate: Float,
            onDuckAlarmAudio: (Boolean) -> Unit,
        ) {
            engineScope.launch {
                stopSpeaking()
                currentDuckCallback = onDuckAlarmAudio
                requestVoiceAudioFocus()

                val engine = tts
                if (engine == null) {
                    warmUpAndCheckAvailability()
                }

                val currentAvail = _availability.value[language]
                val canSpeakTts =
                    isTtsInitialized &&
                        tts != null &&
                        currentAvail == TtsAvailability.READY

                if (canSpeakTts) {
                    val activeTts = tts!!
                    val locale = localeFor(language)
                    val langResult = activeTts.setLanguage(locale)
                    if (langResult >= TextToSpeech.LANG_AVAILABLE) {
                        val utteranceId = "nearby-${UUID.randomUUID()}"
                        activeTts.setAudioAttributes(voiceAlarmAttributes())
                        activeTts.setSpeechRate(speechRate.coerceIn(0.6f, 1.5f))
                        activeTts.setOnUtteranceProgressListener(
                            object : UtteranceProgressListener() {
                                override fun onStart(id: String?) {
                                    engineScope.launch { onDuckAlarmAudio(true) }
                                }

                                override fun onDone(id: String?) {
                                    engineScope.launch { finishUtterance(onDuckAlarmAudio) }
                                }

                                @Deprecated("Deprecated in Java")
                                override fun onError(id: String?) {
                                    engineScope.launch {
                                        playBundledFallback(kind, language, distanceMeters, onDuckAlarmAudio)
                                    }
                                }

                                override fun onError(
                                    id: String?,
                                    errorCode: Int,
                                ) {
                                    engineScope.launch {
                                        playBundledFallback(kind, language, distanceMeters, onDuckAlarmAudio)
                                    }
                                }
                            },
                        )

                        onDuckAlarmAudio(true)
                        scheduleSafetyDuckRestore(onDuckAlarmAudio)
                        val speakStatus = activeTts.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
                        if (speakStatus == TextToSpeech.SUCCESS) {
                            return@launch
                        }
                    }
                }

                playBundledFallback(kind, language, distanceMeters, onDuckAlarmAudio)
            }
        }

        private fun playBundledFallback(
            kind: VoicePromptKind,
            language: VoiceLanguage,
            distanceMeters: Double,
            onDuckAlarmAudio: (Boolean) -> Unit,
        ) {
            val started =
                voiceFallbackPlayer.playFallback(
                    kind = kind,
                    language = language,
                    distanceMeters = distanceMeters,
                    onStarted = {
                        onDuckAlarmAudio(true)
                        scheduleSafetyDuckRestore(onDuckAlarmAudio)
                    },
                    onFinished = {
                        engineScope.launch { finishUtterance(onDuckAlarmAudio) }
                    },
                )
            if (!started) {
                finishUtterance(onDuckAlarmAudio)
            }
        }

        private fun finishUtterance(onDuckAlarmAudio: (Boolean) -> Unit) {
            duckRestoreJob?.cancel()
            duckRestoreJob = null
            voiceFallbackPlayer.stop()
            onDuckAlarmAudio(false)
            if (currentDuckCallback === onDuckAlarmAudio) {
                currentDuckCallback = null
            }
            abandonVoiceAudioFocus()
        }

        private fun scheduleSafetyDuckRestore(onDuckAlarmAudio: (Boolean) -> Unit) {
            duckRestoreJob?.cancel()
            duckRestoreJob =
                engineScope.launch {
                    delay(8_000L)
                    finishUtterance(onDuckAlarmAudio)
                }
        }

        private fun buildThresholdUtterance(
            language: VoiceLanguage,
            distanceMeters: Double,
        ): String =
            when (language) {
                VoiceLanguage.BANGLA -> {
                    val formatted = NumberToBanglaFormatter.formatBanglaDistance(distanceMeters)
                    context.getString(R.string.voice_spoken_threshold_bn, formatted.spokenWords)
                }
                VoiceLanguage.ENGLISH -> {
                    val formatted = NumberToBanglaFormatter.formatEnglishDistance(distanceMeters)
                    context.getString(R.string.voice_spoken_threshold_en, formatted)
                }
            }

        private fun refreshAvailabilityLocked() {
            val engine = tts ?: return
            if (!isTtsInitialized) return
            val bnStatus = mapLangStatus(engine.isLanguageAvailable(LOCALE_BN_BD))
            val enStatus = mapLangStatus(engine.isLanguageAvailable(Locale.US))
            _availability.value =
                mapOf(
                    VoiceLanguage.BANGLA to bnStatus,
                    VoiceLanguage.ENGLISH to enStatus,
                )
        }

        private fun mapLangStatus(code: Int): TtsAvailability =
            when {
                code >= TextToSpeech.LANG_AVAILABLE -> TtsAvailability.READY
                code == TextToSpeech.LANG_MISSING_DATA -> TtsAvailability.MISSING_VOICE_DATA
                else -> TtsAvailability.UNSUPPORTED_OR_ERROR
            }

        private fun localeFor(language: VoiceLanguage): Locale =
            when (language) {
                VoiceLanguage.BANGLA -> LOCALE_BN_BD
                VoiceLanguage.ENGLISH -> Locale.US
            }

        private fun requestVoiceAudioFocus() {
            val req =
                AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                    .setAudioAttributes(voiceAlarmAttributes())
                    .setOnAudioFocusChangeListener(focusChangeListener)
                    .setWillPauseWhenDucked(false)
                    .build()
            voiceFocusRequest = req
            audioManager.requestAudioFocus(req)
        }

        private fun abandonVoiceAudioFocus() {
            voiceFocusRequest?.let { req ->
                audioManager.abandonAudioFocusRequest(req)
            }
            voiceFocusRequest = null
        }

        private fun voiceAlarmAttributes(): AudioAttributes =
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()

        companion object {
            private val LOCALE_BN_BD: Locale =
                Locale.Builder().setLanguage("bn").setRegion("BD").build()
        }
    }
