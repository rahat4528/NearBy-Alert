package com.destinationalarm.app.domain.community

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StopSyncPlannerTest {
    @Test
    fun `sync skips cleanly when community feature disabled or remote unconfigured`() {
        val disabled =
            StopSyncPlanner.planSync(
                communityEnabled = false,
                remoteConfigured = true,
                forceRefresh = true,
                cachedRegionLastSyncedMs = null,
                cachedRegionUpdatedAtIso = null,
                nowMs = 1_000_000L,
            )
        assertThat(disabled.shouldFetchFromNetwork).isFalse()

        val unconfigured =
            StopSyncPlanner.planSync(
                communityEnabled = true,
                remoteConfigured = false,
                forceRefresh = true,
                cachedRegionLastSyncedMs = null,
                cachedRegionUpdatedAtIso = null,
                nowMs = 1_000_000L,
            )
        assertThat(unconfigured.shouldFetchFromNetwork).isFalse()
    }

    @Test
    fun `incremental sync uses cursor when region stale and skips when region fresh`() {
        val now = 2_000_000L
        val fresh =
            StopSyncPlanner.planSync(
                communityEnabled = true,
                remoteConfigured = true,
                forceRefresh = false,
                cachedRegionLastSyncedMs = now - 60_000L,
                cachedRegionUpdatedAtIso = "2026-12-11T10:00:00Z",
                nowMs = now,
            )
        assertThat(fresh.shouldFetchFromNetwork).isFalse()

        val stale =
            StopSyncPlanner.planSync(
                communityEnabled = true,
                remoteConfigured = true,
                forceRefresh = false,
                cachedRegionLastSyncedMs = now - 20 * 60_000L,
                cachedRegionUpdatedAtIso = "2026-12-11T10:00:00Z",
                nowMs = now,
            )
        assertThat(stale.shouldFetchFromNetwork).isTrue()
        assertThat(stale.sinceUpdatedAtIso).isEqualTo("2026-12-11T10:00:00Z")
    }

    @Test
    fun `reconcile removes hidden stops, updates approved counts, and preserves pending vote`() {
        val localStops =
            mapOf(
                "stop-1" to
                    CommunityStop(
                        id = "stop-1",
                        nameBn = "শাহবাগ মোড়",
                        nameEn = "Shahbagh More",
                        latitude = 23.7389,
                        longitude = 90.3958,
                        status = CommunityStopStatus.PENDING,
                        confirmCount = 1,
                        updatedAtIso = "2026-12-11T09:00:00Z",
                        isPendingLocalAction = true,
                        userVote = 1,
                    ),
                "stop-hidden" to
                    CommunityStop(
                        id = "stop-hidden",
                        nameBn = "ভুল স্টপ",
                        nameEn = "Spam Stop",
                        latitude = 23.74,
                        longitude = 90.40,
                        status = CommunityStopStatus.APPROVED,
                        updatedAtIso = "2026-12-11T09:00:00Z",
                    ),
            )

        val remoteStops =
            listOf(
                CommunityStop(
                    id = "stop-1",
                    nameBn = "শাহবাগ মোড়",
                    nameEn = "Shahbagh More",
                    latitude = 23.7389,
                    longitude = 90.3958,
                    status = CommunityStopStatus.APPROVED,
                    confirmCount = 3,
                    updatedAtIso = "2026-12-11T10:15:00Z",
                ),
                CommunityStop(
                    id = "stop-hidden",
                    nameBn = "ভুল স্টপ",
                    nameEn = "Spam Stop",
                    latitude = 23.74,
                    longitude = 90.40,
                    status = CommunityStopStatus.HIDDEN,
                    reportCount = 3,
                    updatedAtIso = "2026-12-11T10:20:00Z",
                ),
            )

        val pending =
            listOf(
                PendingSyncAction(
                    localId = 1L,
                    actionType = PendingActionType.CONFIRM,
                    stopId = "stop-1",
                    vote = 1,
                ),
            )

        val reconciled = StopSyncPlanner.reconcileStops(remoteStops, localStops, pending)

        assertThat(reconciled.stopIdsToRemove).containsExactly("stop-hidden")
        assertThat(reconciled.stopsToUpsert).hasSize(1)
        val merged = reconciled.stopsToUpsert.first()
        assertThat(merged.status).isEqualTo(CommunityStopStatus.APPROVED)
        assertThat(merged.confirmCount).isEqualTo(3)
        assertThat(merged.userVote).isEqualTo(1)
        assertThat(merged.isPendingLocalAction).isTrue()
        assertThat(reconciled.newestUpdatedAtIso).isEqualTo("2026-12-11T10:20:00Z")
    }

    @Test
    fun `exponential backoff scales with attempt count and caps safely`() {
        assertThat(StopSyncPlanner.computeRetryBackoffMs(0)).isEqualTo(30_000L)
        assertThat(StopSyncPlanner.computeRetryBackoffMs(1)).isEqualTo(60_000L)
        assertThat(StopSyncPlanner.computeRetryBackoffMs(2)).isEqualTo(120_000L)
        assertThat(StopSyncPlanner.computeRetryBackoffMs(9)).isEqualTo(3_600_000L)
    }
}
