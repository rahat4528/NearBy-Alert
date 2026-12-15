package com.destinationalarm.shared.wear

/**
 * Pure Kotlin event deduplicator guarding the Wear OS companion against:
 * - MessageClient retries / multi-path replays delivering the same [WearTripEventPayload.eventId].
 * - Repeated APPROACHING or ARRIVED triggers within the same trip causing duplicate haptics.
 * - Stale TRIP_STARTED messages arriving out of order after ARRIVED or TRIP_CANCELLED.
 */
class WearEventDeduplicator {
    private val seenEventIds = LinkedHashSet<String>()
    private var activeTripId: Long? = null
    private var lastEventForTrip: WearTripEventType? = null

    fun shouldProcess(payload: WearTripEventPayload): Boolean {
        if (!seenEventIds.add(payload.eventId)) {
            return false
        }
        if (seenEventIds.size > MAX_REMEMBERED_IDS) {
            val iterator = seenEventIds.iterator()
            if (iterator.hasNext()) {
                iterator.next()
                iterator.remove()
            }
        }

        if (activeTripId != payload.tripId) {
            activeTripId = payload.tripId
            lastEventForTrip = payload.eventType
            return true
        }

        // Prevent out-of-order replays or double haptic blasts on the same trip
        val current = lastEventForTrip
        val allowed =
            when (payload.eventType) {
                WearTripEventType.TRIP_STARTED -> current == null
                WearTripEventType.APPROACHING ->
                    current == null || current == WearTripEventType.TRIP_STARTED
                WearTripEventType.ARRIVED ->
                    current != WearTripEventType.ARRIVED && current != WearTripEventType.TRIP_CANCELLED
                WearTripEventType.TRIP_CANCELLED ->
                    current != WearTripEventType.TRIP_CANCELLED
            }

        if (allowed) {
            lastEventForTrip = payload.eventType
        }
        return allowed
    }

    fun reset() {
        seenEventIds.clear()
        activeTripId = null
        lastEventForTrip = null
    }

    companion object {
        private const val MAX_REMEMBERED_IDS = 128
    }
}
