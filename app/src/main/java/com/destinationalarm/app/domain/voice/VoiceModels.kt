package com.destinationalarm.app.domain.voice

enum class VoiceLanguage {
    BANGLA,
    ENGLISH,
}

enum class TtsAvailability {
    READY,
    MISSING_VOICE_DATA,
    UNSUPPORTED_OR_ERROR,
    CHECKING,
}

enum class VoicePromptKind {
    THRESHOLD_APPROACHING,
    FINAL_ARRIVAL,
}

data class VoiceAnnouncementCommand(
    val kind: VoicePromptKind,
    val distanceMeters: Double,
    val crossedThresholdMeters: Int?,
)
