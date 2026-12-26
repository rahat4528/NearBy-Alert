package com.destinationalarm.app.domain.voice

interface VoiceFallbackPlayer {
    fun playFallback(
        kind: VoicePromptKind,
        language: VoiceLanguage,
        distanceMeters: Double,
        onStarted: () -> Unit,
        onFinished: () -> Unit,
    ): Boolean

    fun stop()
}
