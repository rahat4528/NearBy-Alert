package com.destinationalarm.app.domain.voice

import com.destinationalarm.app.domain.tracking.TriggerEvent

/**
 * Pure Kotlin state machine that schedules spoken voice announcements at configured
 * distance thresholds (strictly complementary to the primary alarm & vibration) and
 * survives process death by serializing [spokenThresholds] into persistent storage.
 */
class VoiceAnnouncementScheduler {
    data class SchedulerState(
        val destinationId: Long = -1L,
        val spokenThresholds: Set<Int> = emptySet(),
        val finalArrivalAnnounced: Boolean = false,
    )

    data class Evaluation(
        val command: VoiceAnnouncementCommand?,
        val updatedState: SchedulerState,
    )

    fun evaluate(
        voiceEnabled: Boolean,
        destinationId: Long,
        distanceMeters: Double,
        alarmRadiusMeters: Int,
        configuredThresholdsMeters: List<Int>,
        triggerEvent: TriggerEvent,
        state: SchedulerState,
    ): Evaluation {
        val normalizedState =
            if (state.destinationId != destinationId) {
                SchedulerState(destinationId = destinationId)
            } else {
                state
            }

        if (!voiceEnabled) {
            return Evaluation(command = null, updatedState = normalizedState)
        }

        if (triggerEvent is TriggerEvent.FinalAlarm) {
            if (normalizedState.finalArrivalAnnounced) {
                return Evaluation(command = null, updatedState = normalizedState)
            }
            return Evaluation(
                command =
                    VoiceAnnouncementCommand(
                        kind = VoicePromptKind.FINAL_ARRIVAL,
                        distanceMeters = triggerEvent.distanceMeters,
                        crossedThresholdMeters = null,
                    ),
                updatedState = normalizedState.copy(finalArrivalAnnounced = true),
            )
        }

        if (normalizedState.finalArrivalAnnounced) {
            return Evaluation(command = null, updatedState = normalizedState)
        }

        // Only consider thresholds strictly outside the final alarm radius so approaching callouts
        // don't collide redundantly right inside the stop circle.
        val eligibleThresholds =
            configuredThresholdsMeters
                .filter { it > alarmRadiusMeters }
                .distinct()
                .sortedDescending()

        val crossed =
            eligibleThresholds.filter { threshold ->
                distanceMeters <= threshold && threshold !in normalizedState.spokenThresholds
            }

        if (crossed.isEmpty()) {
            return Evaluation(command = null, updatedState = normalizedState)
        }

        // If a fast bus skipped multiple thresholds in one step, speak ONLY the closest one
        // and consume all higher crossed thresholds so we don't queue stale distance callouts.
        val closestCrossed = crossed.minOrNull()!!
        val nextSpoken = normalizedState.spokenThresholds + crossed

        return Evaluation(
            command =
                VoiceAnnouncementCommand(
                    kind = VoicePromptKind.THRESHOLD_APPROACHING,
                    distanceMeters = distanceMeters,
                    crossedThresholdMeters = closestCrossed,
                ),
            updatedState = normalizedState.copy(spokenThresholds = nextSpoken),
        )
    }

    companion object {
        val AVAILABLE_THRESHOLD_PRESETS_METERS = listOf(2_000, 1_000, 500, 300, 200, 100)
        val DEFAULT_THRESHOLDS_METERS = listOf(2_000, 1_000, 500, 200)

        fun serializeThresholds(thresholds: List<Int>): String =
            thresholds.distinct().sortedDescending().joinToString(",")

        fun parseThresholds(raw: String?): List<Int> {
            if (raw == null) return DEFAULT_THRESHOLDS_METERS
            if (raw.isBlank()) return emptyList()
            val parsed =
                raw.split(",")
                    .mapNotNull { it.trim().toIntOrNull() }
                    .filter { it in 50..20_000 }
                    .distinct()
                    .sortedDescending()
            return parsed
        }
    }
}
