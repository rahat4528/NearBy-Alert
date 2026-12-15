package com.destinationalarm.app.domain.tracking

import kotlin.math.roundToLong

/**
 * Rolling speed smoother + offline ETA estimator for Dhaka city and highway buses.
 */
class EtaCalculator(
    private val windowSize: Int = 5,
    private val minMovingSpeedMps: Float = 0.8f,
) {
    private val recentSpeedsMps = ArrayDeque<Float>()

    fun recordSpeed(speedMps: Float) {
        if (!speedMps.isFinite() || speedMps < minMovingSpeedMps) return
        if (recentSpeedsMps.size >= windowSize) {
            recentSpeedsMps.removeFirst()
        }
        recentSpeedsMps.addLast(speedMps)
    }

    fun averageSpeedMps(): Float? {
        if (recentSpeedsMps.isEmpty()) return null
        return recentSpeedsMps.average().toFloat()
    }

    fun estimateEtaSeconds(
        remainingDistanceMeters: Double,
        instantaneousSpeedMps: Float? = null,
    ): Long? {
        val safeDistance = remainingDistanceMeters.coerceAtLeast(0.0)
        if (safeDistance == 0.0) return 0L

        val effectiveSpeed =
            averageSpeedMps()
                ?: instantaneousSpeedMps?.takeIf { it.isFinite() && it >= minMovingSpeedMps }
                ?: return null

        return (safeDistance / effectiveSpeed).roundToLong().coerceAtLeast(1L)
    }

    fun reset() {
        recentSpeedsMps.clear()
    }

    companion object {
        fun formatEta(etaSeconds: Long?): String {
            if (etaSeconds == null) return "Calculating..."
            if (etaSeconds < 60L) return "< 1 min"
            val totalMinutes = (etaSeconds / 60L).coerceAtLeast(1L)
            val hours = totalMinutes / 60L
            val mins = totalMinutes % 60L
            return when {
                hours > 0L && mins > 0L -> "${hours}h ${mins}m"
                hours > 0L -> "${hours}h"
                else -> "$mins min"
            }
        }
    }
}
