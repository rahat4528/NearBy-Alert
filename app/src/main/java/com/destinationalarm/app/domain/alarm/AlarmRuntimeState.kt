package com.destinationalarm.app.domain.alarm

data class AlarmRuntimeState(
    val isRinging: Boolean = false,
    val isSnoozed: Boolean = false,
    val isEscalated: Boolean = false,
    val isTestAlarm: Boolean = false,
    val destinationId: Long = -1L,
    val destinationName: String = "",
    val destinationAddress: String = "",
    val distanceMeters: Double = 0.0,
    val elapsedSeconds: Long = 0L,
    val snoozeUntilMs: Long? = null,
)
