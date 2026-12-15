package com.destinationalarm.app.domain.alarm

import com.destinationalarm.app.domain.model.VibrationPattern

data class EscalationSnapshot(
    val volumeScalar: Float,
    val isEscalated: Boolean,
    val effectiveVibration: VibrationPattern,
    val forceMaxSystemAlarmStream: Boolean,
)

/**
 * Pure Kotlin alarm escalation and snooze rules:
 * - Optional gradual ramp over [RAMP_DURATION_SECONDS] (5 s max) from 30% up to configured volume.
 *   When disabled, starts immediately at configured volume.
 * - After [ESCALATION_THRESHOLD_SECONDS] (60 s) without user dismissal/snooze,
 *   escalates to 100% volume and continuous high-intensity vibration.
 */
object AlarmEscalationPolicy {
    const val RAMP_DURATION_SECONDS = 5L
    const val ESCALATION_THRESHOLD_SECONDS = 60L
    const val SNOOZE_DURATION_MS = 60_000L
    private const val MIN_RAMP_RATIO = 0.30f

    fun evaluate(
        elapsedSeconds: Long,
        targetVolumePercent: Int,
        gradualIncrease: Boolean,
        configuredVibration: VibrationPattern,
    ): EscalationSnapshot {
        val safeElapsed = elapsedSeconds.coerceAtLeast(0L)
        val baseScalar = (targetVolumePercent.coerceIn(20, 100) / 100f)

        if (safeElapsed >= ESCALATION_THRESHOLD_SECONDS) {
            return EscalationSnapshot(
                volumeScalar = 1.0f,
                isEscalated = true,
                effectiveVibration =
                    if (configuredVibration == VibrationPattern.OFF) {
                        VibrationPattern.STRONG_PULSE
                    } else {
                        VibrationPattern.CONTINUOUS
                    },
                forceMaxSystemAlarmStream = true,
            )
        }

        val scalar =
            if (!gradualIncrease || safeElapsed >= RAMP_DURATION_SECONDS) {
                baseScalar
            } else {
                val progress = safeElapsed.toFloat() / RAMP_DURATION_SECONDS.toFloat()
                val ratio = MIN_RAMP_RATIO + (1f - MIN_RAMP_RATIO) * progress
                (baseScalar * ratio).coerceIn(0.15f, 1.0f)
            }

        return EscalationSnapshot(
            volumeScalar = scalar,
            isEscalated = false,
            effectiveVibration = configuredVibration,
            forceMaxSystemAlarmStream = false,
        )
    }
}
