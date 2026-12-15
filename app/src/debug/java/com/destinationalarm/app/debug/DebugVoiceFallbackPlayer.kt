package com.destinationalarm.app.debug

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import com.destinationalarm.app.R
import com.destinationalarm.app.domain.voice.VoiceFallbackPlayer
import com.destinationalarm.app.domain.voice.VoiceLanguage
import com.destinationalarm.app.domain.voice.VoicePromptKind
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Debug-only offline audio fallback using synthesized placeholder clips in `src/debug/res/raw/`.
 * Excluded completely from release builds (`NoOpVoiceFallbackPlayer`).
 */
@Singleton
class DebugVoiceFallbackPlayer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) : VoiceFallbackPlayer {
        private var mediaPlayer: MediaPlayer? = null

        override fun playFallback(
            kind: VoicePromptKind,
            language: VoiceLanguage,
            distanceMeters: Double,
            onStarted: () -> Unit,
            onFinished: () -> Unit,
        ): Boolean {
            stop()
            val rawRes =
                when (kind) {
                    VoicePromptKind.FINAL_ARRIVAL ->
                        when (language) {
                            VoiceLanguage.BANGLA -> R.raw.voice_bn_arrived
                            VoiceLanguage.ENGLISH -> R.raw.voice_en_arrived
                        }
                    VoicePromptKind.THRESHOLD_APPROACHING ->
                        if (distanceMeters >= 1_000.0) {
                            R.raw.voice_bn_approaching_far
                        } else {
                            R.raw.voice_bn_approaching_near
                        }
                }

            val player = MediaPlayer()
            val started =
                runCatching {
                    val afd = context.resources.openRawResourceFd(rawRes)
                    player.setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build(),
                    )
                    player.setDataSource(afd.fileDescriptor, afd.startOffset, afd.length)
                    afd.close()
                    player.setOnCompletionListener {
                        stop()
                        onFinished()
                    }
                    player.setOnErrorListener { _, _, _ ->
                        stop()
                        onFinished()
                        true
                    }
                    player.prepare()
                    onStarted()
                    player.start()
                    true
                }.getOrDefault(false)

            if (started) {
                mediaPlayer = player
                return true
            }
            player.release()
            return false
        }

        override fun stop() {
            mediaPlayer?.let { player ->
                runCatching {
                    if (player.isPlaying) player.stop()
                    player.release()
                }
            }
            mediaPlayer = null
        }
    }
