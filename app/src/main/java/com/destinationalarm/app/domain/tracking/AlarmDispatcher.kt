package com.destinationalarm.app.domain.tracking

import com.destinationalarm.app.domain.model.Destination

/**
 * Abstraction for alerting the user when approaching or entering the destination radius.
 * Milestone 2 uses a notification-based dispatcher; Milestone 3 replaces/enhances this
 * with full USAGE_ALARM escalating audio, vibration, and full-screen lock-screen UI.
 */
interface AlarmDispatcher {
    fun dispatchApproachingWarning(
        destination: Destination,
        distanceMeters: Double,
        etaSeconds: Long?,
    )

    fun dispatchFinalAlarm(
        destination: Destination,
        distanceMeters: Double,
    )

    fun clearAlerts()
}
