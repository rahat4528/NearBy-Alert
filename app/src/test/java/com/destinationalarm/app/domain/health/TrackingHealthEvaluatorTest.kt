package com.destinationalarm.app.domain.health

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class TrackingHealthEvaluatorTest {
    private fun baseHealthyInput() =
        HealthCheckInput(
            isTrackingActive = true,
            isGpsEnabled = true,
            hasFineLocationPermission = true,
            hasBackgroundLocationPermission = true,
            batteryPercent = 65,
            isCharging = false,
            lastValidFixTimestampMs = 100_000L,
            trackingStartedTimestampMs = 50_000L,
            nowMs = 120_000L,
        )

    @Test
    fun `returns empty list when tracking is completely healthy`() {
        val warnings = TrackingHealthEvaluator.evaluate(baseHealthyInput())
        assertThat(warnings).isEmpty()
    }

    @Test
    fun `flags critical warnings when GPS off or location permission missing`() {
        val warnings =
            TrackingHealthEvaluator.evaluate(
                baseHealthyInput().copy(
                    isGpsEnabled = false,
                    hasFineLocationPermission = false,
                ),
            )
        val types = warnings.map { it.type }
        assertThat(types).containsAtLeast(
            HealthIssueType.GPS_DISABLED,
            HealthIssueType.LOCATION_PERMISSION_MISSING,
        )
        assertThat(warnings.all { it.severity == HealthSeverity.CRITICAL }).isTrue()
    }

    @Test
    fun `flags low battery only below 15 percent and not charging`() {
        val lowNotCharging =
            TrackingHealthEvaluator.evaluate(
                baseHealthyInput().copy(batteryPercent = 12, isCharging = false),
            )
        assertThat(lowNotCharging.map { it.type }).containsExactly(HealthIssueType.LOW_BATTERY)

        val lowWhileCharging =
            TrackingHealthEvaluator.evaluate(
                baseHealthyInput().copy(batteryPercent = 12, isCharging = true),
            )
        assertThat(lowWhileCharging).isEmpty()
    }

    @Test
    fun `flags stale GPS fix after 2 minutes without valid fix`() {
        val stale =
            TrackingHealthEvaluator.evaluate(
                baseHealthyInput().copy(
                    lastValidFixTimestampMs = 10_000L,
                    // 125 seconds elapsed
                    nowMs = 135_000L,
                ),
            )
        assertThat(stale.map { it.type }).containsExactly(HealthIssueType.NO_GPS_FIX_TOO_LONG)
    }

    @Test
    fun `flags warning when full screen intent permission is revoked while tracking`() {
        val fsiDenied =
            TrackingHealthEvaluator.evaluate(
                baseHealthyInput().copy(canUseFullScreenIntent = false),
            )
        assertThat(fsiDenied.map { it.type }).containsExactly(HealthIssueType.FULL_SCREEN_INTENT_MISSING)
        assertThat(fsiDenied.first().severity).isEqualTo(HealthSeverity.WARNING)
    }

    @Test
    fun `warns while tracking when do not disturb mutes alarms`() {
        val muted = TrackingHealthEvaluator.evaluate(baseHealthyInput().copy(isAlarmMuted = true))
        assertThat(muted.map { it.type }).containsExactly(HealthIssueType.ALARM_MUTED_BY_DND)
    }
}
