package com.destinationalarm.app.domain.community

import java.time.Instant
import kotlin.math.min

/**
 * Pure Kotlin planner for incremental bounding-box sync, conflict resolution between
 * remote canonical stop records and locally cached/pending records, and exponential retry backoff.
 */
object StopSyncPlanner {
    private const val BASE_BACKOFF_MS = 30_000L
    private const val MAX_BACKOFF_MS = 3_600_000L
    private const val REGION_FRESH_WINDOW_MS = 15 * 60_000L

    data class SyncDecision(
        val shouldFetchFromNetwork: Boolean,
        val sinceUpdatedAtIso: String?,
        val reason: String,
    )

    data class ReconciledStops(
        val stopsToUpsert: List<CommunityStop>,
        val stopIdsToRemove: List<String>,
        val newestUpdatedAtIso: String?,
    )

    fun planSync(
        communityEnabled: Boolean,
        remoteConfigured: Boolean,
        forceRefresh: Boolean,
        cachedRegionLastSyncedMs: Long?,
        cachedRegionUpdatedAtIso: String?,
        nowMs: Long,
    ): SyncDecision {
        if (!communityEnabled) {
            return SyncDecision(
                shouldFetchFromNetwork = false,
                sinceUpdatedAtIso = null,
                reason = "Community database disabled in settings",
            )
        }
        if (!remoteConfigured) {
            return SyncDecision(
                shouldFetchFromNetwork = false,
                sinceUpdatedAtIso = null,
                reason = "Supabase URL/anon key not configured; offline cache only",
            )
        }
        if (!forceRefresh && cachedRegionLastSyncedMs != null) {
            val ageMs = (nowMs - cachedRegionLastSyncedMs).coerceAtLeast(0L)
            if (ageMs < REGION_FRESH_WINDOW_MS) {
                return SyncDecision(
                    shouldFetchFromNetwork = false,
                    sinceUpdatedAtIso = cachedRegionUpdatedAtIso,
                    reason = "Region cache still fresh (${ageMs / 1000}s old)",
                )
            }
        }
        return SyncDecision(
            shouldFetchFromNetwork = true,
            sinceUpdatedAtIso = cachedRegionUpdatedAtIso?.takeIf { it.isNotBlank() },
            reason =
                if (cachedRegionUpdatedAtIso.isNullOrBlank()) {
                    "Initial bounding-box fetch"
                } else {
                    "Incremental bounding-box sync since $cachedRegionUpdatedAtIso"
                },
        )
    }

    /**
     * Resolves server stops against locally cached stops and pending offline mutations:
     * - Remote stops marked HIDDEN are queued for deletion from local cache unless a user action is still pending.
     * - Existing local flags (`userVote`, `reportedByMe`, `isPendingLocalAction`) are preserved if the stop
     *   still has an un-flushed offline mutation in [pendingActions].
     * - Server canonical fields (`status`, `confirmCount`, `reportCount`, `updatedAtIso`) override stale cache.
     */
    fun reconcileStops(
        remoteStops: List<CommunityStop>,
        localStopsById: Map<String, CommunityStop>,
        pendingActions: List<PendingSyncAction>,
    ): ReconciledStops {
        val pendingByStopId = pendingActions.groupBy { it.stopId }
        val toUpsert = mutableListOf<CommunityStop>()
        val toRemove = mutableListOf<String>()
        var newestIso: String? = null
        var newestEpochMs = Long.MIN_VALUE

        for (remote in remoteStops) {
            val remoteEpoch = parseIsoEpochMs(remote.updatedAtIso)
            if (remoteEpoch != null && remoteEpoch > newestEpochMs) {
                newestEpochMs = remoteEpoch
                newestIso = remote.updatedAtIso
            }

            val pendingForStop = pendingByStopId[remote.id].orEmpty()
            if (remote.status == CommunityStopStatus.HIDDEN && pendingForStop.isEmpty()) {
                toRemove += remote.id
                continue
            }

            val local = localStopsById[remote.id]
            val localEpoch = local?.updatedAtIso?.let(::parseIsoEpochMs)

            // If local already holds an equal or newer timestamp with no remote status change, avoid regression
            val merged =
                if (pendingForStop.isNotEmpty() && local != null) {
                    val hasPendingVote = pendingForStop.any { it.actionType == PendingActionType.CONFIRM }
                    val hasPendingReport = pendingForStop.any { it.actionType == PendingActionType.REPORT }
                    remote.copy(
                        isPendingLocalAction = true,
                        userVote = if (hasPendingVote) local.userVote else remote.userVote,
                        reportedByMe = if (hasPendingReport) local.reportedByMe else remote.reportedByMe,
                    )
                } else if (local != null && localEpoch != null && remoteEpoch != null && localEpoch > remoteEpoch) {
                    local
                } else {
                    remote.copy(
                        userVote = local?.userVote ?: remote.userVote,
                        reportedByMe = local?.reportedByMe ?: remote.reportedByMe,
                        isPendingLocalAction = false,
                    )
                }

            toUpsert += merged
        }

        return ReconciledStops(
            stopsToUpsert = toUpsert,
            stopIdsToRemove = toRemove,
            newestUpdatedAtIso = newestIso,
        )
    }

    fun computeRetryBackoffMs(attemptCount: Int): Long {
        val safeAttempt = attemptCount.coerceIn(0, 10)
        val multiplier = 1L shl min(safeAttempt, 10)
        return (BASE_BACKOFF_MS * multiplier).coerceAtMost(MAX_BACKOFF_MS)
    }

    fun parseIsoEpochMs(iso: String): Long? {
        if (iso.isBlank()) return null
        return runCatching { Instant.parse(iso).toEpochMilli() }.getOrNull()
    }
}
