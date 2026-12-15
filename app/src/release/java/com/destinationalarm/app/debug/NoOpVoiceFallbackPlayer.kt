package com.destinationalarm.app.debug

import com.destinationalarm.app.domain.voice.VoiceFallbackPlayer
import com.destinationalarm.app.domain.voice.VoiceLanguage
import com.destinationalarm.app.domain.voice.VoicePromptKind
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Release builds intentionally bundle no placeholder raw voice clips; missing device TTS
 * skips spoken fallback cleanly so primary siren + vibration continue uninterrupted.
 */
@Singleton
class NoOpVoiceFallbackPlayer
    @Inject
    constructor() : VoiceFallbackPlayer {
        override fun playFallback(
            kind: VoicePromptKind,
            language: VoiceLanguage,
            distanceMeters: Double,
            onStarted: () -> Unit,
            onFinished: () -> Unit,
        ): Boolean = false

        override fun stop() = Unit
    }
