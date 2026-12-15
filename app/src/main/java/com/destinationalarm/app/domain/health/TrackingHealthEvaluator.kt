package com.destinationalarm.app.domain.health

enum class HealthSeverity {
    CRITICAL,
    WARNING,
}

enum class HealthIssueType {
    GPS_DISABLED,
    LOCATION_PERMISSION_MISSING,
    NO_GPS_FIX_TOO_LONG,
    LOW_BATTERY,
    BACKGROUND_LOCATION_MISSING,
    FULL_SCREEN_INTENT_MISSING,
}

data class HealthWarning(
    val type: HealthIssueType,
    val severity: HealthSeverity,
    val title: String,
    val message: String,
)

data class HealthCheckInput(
    val isTrackingActive: Boolean,
    val isGpsEnabled: Boolean,
    val hasFineLocationPermission: Boolean,
    val hasBackgroundLocationPermission: Boolean,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val lastValidFixTimestampMs: Long?,
    val trackingStartedTimestampMs: Long?,
    val nowMs: Long,
    val canUseFullScreenIntent: Boolean = true,
)

/**
 * Pure Kotlin evaluator for active-trip reliability & health warnings.
 */
object TrackingHealthEvaluator {
    const val LOW_BATTERY_THRESHOLD_PERCENT = 15
    const val NO_FIX_STALE_THRESHOLD_MS = 120_000L // 2 minutes

    fun evaluate(input: HealthCheckInput): List<HealthWarning> {
        val warnings = mutableListOf<HealthWarning>()

        if (!input.hasFineLocationPermission) {
            warnings +=
                HealthWarning(
                    type = HealthIssueType.LOCATION_PERMISSION_MISSING,
                    severity = HealthSeverity.CRITICAL,
                    title = "Location permission missing",
                    message = "Grant precise location permission so your stop can be detected.",
                )
        }

        if (!input.isGpsEnabled) {
            warnings +=
                HealthWarning(
                    type = HealthIssueType.GPS_DISABLED,
                    severity = HealthSeverity.CRITICAL,
                    title = "GPS is turned off",
                    message = "Turn on Location / GPS immediately or the alarm cannot wake you.",
                )
        }

        if (input.isTrackingActive && !input.hasBackgroundLocationPermission) {
            warnings +=
                HealthWarning(
                    type = HealthIssueType.BACKGROUND_LOCATION_MISSING,
                    severity = HealthSeverity.WARNING,
                    title = "Background location not set to Always",
                    message =
                        "Allow \"All the time\" location so your wake-up backup keeps working " +
                            "if your phone closes the app.",
                )
        }

        if (input.isTrackingActive && !input.canUseFullScreenIntent) {
            warnings +=
                HealthWarning(
                    type = HealthIssueType.FULL_SCREEN_INTENT_MISSING,
                    severity = HealthSeverity.WARNING,
                    title = "Full-screen alarm pop-up is off",
                    message =
                        "Sound will still ring, but turn on full-screen alerts in settings " +
                            "so Stop appears on the lock screen.",
                )
        }

        if (input.isTrackingActive &&
            input.batteryPercent in 1 until LOW_BATTERY_THRESHOLD_PERCENT &&
            !input.isCharging
        ) {
            warnings +=
                HealthWarning(
                    type = HealthIssueType.LOW_BATTERY,
                    severity = HealthSeverity.WARNING,
                    title = "Battery low (${input.batteryPercent}%)",
                    message = "Under 15% remaining — plug in a power bank so the phone does not shut off.",
                )
        }

        if (input.isTrackingActive && input.isGpsEnabled && input.hasFineLocationPermission) {
            val referenceTime = input.lastValidFixTimestampMs ?: input.trackingStartedTimestampMs
            if (referenceTime != null && (input.nowMs - referenceTime) >= NO_FIX_STALE_THRESHOLD_MS) {
                warnings +=
                    HealthWarning(
                        type = HealthIssueType.NO_GPS_FIX_TOO_LONG,
                        severity = HealthSeverity.WARNING,
                        title = "No GPS fix for 2+ minutes",
                        message = "Weak GPS signal inside bus — move phone closer to a window.",
                    )
            }
        }

        return warnings
    }
}
