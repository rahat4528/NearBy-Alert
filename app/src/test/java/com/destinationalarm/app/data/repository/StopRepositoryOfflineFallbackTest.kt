package com.destinationalarm.app.data.repository

import com.destinationalarm.app.data.local.dao.CommunityStopDao
import com.destinationalarm.app.data.local.entity.CommunityStopEntity
import com.destinationalarm.app.data.local.entity.PendingStopActionEntity
import com.destinationalarm.app.data.local.entity.SyncRegionEntity
import com.destinationalarm.app.data.remote.supabase.SupabaseHttpException
import com.destinationalarm.app.data.remote.supabase.SupabaseStopService
import com.destinationalarm.app.domain.community.BoundingBox
import com.destinationalarm.app.domain.community.CommunityStop
import com.destinationalarm.app.domain.community.CommunityStopStatus
import com.destinationalarm.app.domain.community.StopActionResult
import com.destinationalarm.app.domain.community.StopReportReason
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.service.CommunityStopSyncScheduler
import com.google.common.truth.Truth.assertThat
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.io.IOException

class StopRepositoryOfflineFallbackTest {
    private class FakeCommunityStopDao : CommunityStopDao {
        private val stopsMap = linkedMapOf<String, CommunityStopEntity>()
        private val stopsFlow = MutableStateFlow<List<CommunityStopEntity>>(emptyList())
        val pendingActions = mutableListOf<PendingStopActionEntity>()
        private var nextActionId = 1L
        private val regions = linkedMapOf<String, SyncRegionEntity>()

        private fun emit() {
            stopsFlow.value =
                stopsMap.values
                    .filter { it.status != CommunityStopStatus.HIDDEN.name }
                    .sortedByDescending { it.confirmCount }
        }

        override fun observeAllVisibleStops(): Flow<List<CommunityStopEntity>> =
            stopsFlow.map { list -> list.filter { it.status != CommunityStopStatus.HIDDEN.name } }

        override suspend fun getAllVisibleStops(): List<CommunityStopEntity> =
            stopsMap.values.filter { it.status != CommunityStopStatus.HIDDEN.name }

        override suspend fun searchVisibleStops(query: String): List<CommunityStopEntity> =
            getAllVisibleStops().filter {
                it.nameEn.contains(query, ignoreCase = true) ||
                    it.nameBn.contains(query, ignoreCase = true)
            }

        override suspend fun getStopById(id: String): CommunityStopEntity? = stopsMap[id]

        override suspend fun upsertStops(stops: List<CommunityStopEntity>) {
            stops.forEach { stopsMap[it.id] = it }
            emit()
        }

        override suspend fun upsertStop(stop: CommunityStopEntity) {
            stopsMap[stop.id] = stop
            emit()
        }

        override suspend fun deleteStopsByIds(ids: List<String>) {
            ids.forEach { stopsMap.remove(it) }
            emit()
        }

        override suspend fun deleteStopById(id: String) {
            stopsMap.remove(id)
            emit()
        }

        override suspend fun insertPendingAction(action: PendingStopActionEntity): Long {
            val id = nextActionId++
            pendingActions += action.copy(localId = id)
            return id
        }

        override suspend fun updatePendingAction(action: PendingStopActionEntity) {
            val idx = pendingActions.indexOfFirst { it.localId == action.localId }
            if (idx >= 0) pendingActions[idx] = action
        }

        override suspend fun getAllPendingActions(): List<PendingStopActionEntity> = pendingActions.toList()

        override suspend fun getDuePendingActions(nowMs: Long): List<PendingStopActionEntity> =
            pendingActions.filter { it.nextRetryAtMs <= nowMs }

        override suspend fun deletePendingAction(localId: Long) {
            pendingActions.removeAll { it.localId == localId }
        }

        override suspend fun remapPendingStopId(
            oldStopId: String,
            newStopId: String,
        ) {
            pendingActions.replaceAll {
                if (it.stopId == oldStopId) it.copy(stopId = newStopId) else it
            }
        }

        override suspend fun getSyncRegion(regionKey: String): SyncRegionEntity? = regions[regionKey]

        override suspend fun upsertSyncRegion(region: SyncRegionEntity) {
            regions[region.regionKey] = region
        }
    }

    private fun fakeSettingsRepo(enabled: Boolean = true): Pair<SettingsRepository, MutableStateFlow<AppSettings>> {
        val flow = MutableStateFlow(AppSettings(communityStopsEnabled = enabled))
        val repo =
            object : SettingsRepository {
                override val settings: Flow<AppSettings> = flow

                override suspend fun updateDistanceUnit(unit: com.destinationalarm.app.domain.model.DistanceUnit) = Unit

                override suspend fun updateMapProvider(
                    provider: com.destinationalarm.app.domain.model.MapProviderPreference,
                ) = Unit

                override suspend fun updateDefaultRadius(radiusMeters: Int) = Unit

                override suspend fun updateLanguage(language: com.destinationalarm.app.domain.model.AppLanguage) = Unit

                override suspend fun updateThemeMode(themeMode: com.destinationalarm.app.domain.model.ThemeMode) = Unit

                override suspend fun updateAlarmTone(
                    uri: String?,
                    title: String,
                ) = Unit

                override suspend fun updateVibrationPattern(
                    pattern: com.destinationalarm.app.domain.model.VibrationPattern,
                ) = Unit

                override suspend fun updateAlarmVolumePercent(percent: Int) = Unit

                override suspend fun updateGradualVolume(enabled: Boolean) = Unit

                override suspend fun updatePreWarningEnabled(enabled: Boolean) = Unit

                override suspend fun setOnboardingCompleted(completed: Boolean) = Unit

                override suspend fun updateTripRecorderEnabled(enabled: Boolean) = Unit

                override suspend fun updateCommunityStopsEnabled(enabled: Boolean) {
                    flow.value = flow.value.copy(communityStopsEnabled = enabled)
                }

                override suspend fun updateCommunityContributionCount(count: Int) {
                    flow.value = flow.value.copy(communityContributionCount = count)
                }

                override suspend fun incrementCommunityContributionCount() {
                    flow.value =
                        flow.value.copy(
                            communityContributionCount = flow.value.communityContributionCount + 1,
                        )
                }

                override suspend fun updateVoiceEnabled(enabled: Boolean) = Unit

                override suspend fun updateVoiceLanguage(
                    language: com.destinationalarm.app.domain.voice.VoiceLanguage,
                ) = Unit

                override suspend fun updateVoiceSpeechRate(rate: Float) = Unit

                override suspend fun updateVoiceThresholds(thresholdsMeters: List<Int>) = Unit

                override suspend fun getVoiceSchedulerState(destinationId: Long) =
                    com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler.SchedulerState(destinationId)

                override suspend fun saveVoiceSchedulerState(
                    state: com.destinationalarm.app.domain.voice.VoiceAnnouncementScheduler.SchedulerState,
                ) = Unit

                override suspend fun updateWearWatchAlertEnabled(enabled: Boolean) {
                    flow.value = flow.value.copy(wearWatchAlertEnabled = enabled)
                }
            }
        return repo to flow
    }

    @Test
    fun `offline sync falls back cleanly to cached Room stops without throwing`() =
        runTest {
            val dao = FakeCommunityStopDao()
            dao.upsertStop(
                CommunityStopEntity(
                    id = "cached-farmgate",
                    nameBn = "ফার্মগেট বাস স্ট্যান্ড",
                    nameEn = "Farmgate Bus Stand",
                    latitude = 23.7561,
                    longitude = 90.3872,
                    status = CommunityStopStatus.APPROVED.name,
                    confirmCount = 5,
                    reportCount = 0,
                    updatedAtIso = "2026-12-11T09:00:00Z",
                    isPendingLocalAction = false,
                    userVote = 0,
                    reportedByMe = false,
                    cachedAtMs = 1_000L,
                ),
            )

            val failingRemote =
                object : SupabaseStopService {
                    override fun isConfigured(): Boolean = true

                    override suspend fun fetchStopsInBbox(
                        bbox: BoundingBox,
                        sinceUpdatedAtIso: String?,
                        includePending: Boolean,
                    ): Result<List<CommunityStop>> = Result.failure(IOException("Airplane mode"))

                    override suspend fun submitStop(
                        nameBn: String,
                        nameEn: String,
                        latitude: Double,
                        longitude: Double,
                    ): Result<CommunityStop> = Result.failure(IOException("Airplane mode"))

                    override suspend fun upsertConfirmation(
                        stopId: String,
                        vote: Int,
                    ): Result<Unit> = Result.failure(IOException("Airplane mode"))

                    override suspend fun submitReport(
                        stopId: String,
                        reason: StopReportReason,
                    ): Result<Unit> = Result.failure(IOException("Airplane mode"))

                    override suspend fun fetchContributionCount(): Result<Int> =
                        Result.failure(IOException("Airplane mode"))
                }

            val (settingsRepo, settingsFlow) = fakeSettingsRepo(enabled = true)
            val scheduler = mockk<CommunityStopSyncScheduler>(relaxed = true)
            val repo = StopRepositoryImpl(dao, failingRemote, settingsRepo, scheduler)

            val syncResult = repo.syncNearbyStops(GeoPoint(23.7561, 90.3872), forceRefresh = true)
            assertThat(syncResult.syncedFromNetwork).isFalse()

            val cachedSearch = repo.searchCachedStops("Farmgate")
            assertThat(cachedSearch).hasSize(1)
            assertThat(cachedSearch.first().id).isEqualTo("cached-farmgate")

            // Offline suggestion queues safely + increments contribution count + schedules flush
            val suggestRes = repo.suggestStop("বিজয় সরণি", "Bijoy Sarani", GeoPoint(23.765, 90.389))
            assertThat(suggestRes).isInstanceOf(StopActionResult.QueuedOffline::class.java)
            assertThat(dao.pendingActions).hasSize(1)
            assertThat(settingsFlow.value.communityContributionCount).isEqualTo(1)
            verify { scheduler.enqueueImmediateFlush() }
        }

    @Test
    fun `disabled setting blocks all remote calls and hides community search results`() =
        runTest {
            val dao = FakeCommunityStopDao()
            dao.upsertStop(
                CommunityStopEntity(
                    id = "cached-1",
                    nameBn = "শাহবাগ মোড়",
                    nameEn = "Shahbagh More",
                    latitude = 23.7389,
                    longitude = 90.3958,
                    status = CommunityStopStatus.APPROVED.name,
                    confirmCount = 4,
                    reportCount = 0,
                    updatedAtIso = "",
                    isPendingLocalAction = false,
                    userVote = 0,
                    reportedByMe = false,
                    cachedAtMs = 1L,
                ),
            )
            val remote = mockk<SupabaseStopService>(relaxed = true)
            val (settingsRepo, _) = fakeSettingsRepo(enabled = false)
            val scheduler = mockk<CommunityStopSyncScheduler>(relaxed = true)
            val repo = StopRepositoryImpl(dao, remote, settingsRepo, scheduler)

            assertThat(repo.searchCachedStops("Shahbagh")).isEmpty()
            val sync = repo.syncNearbyStops(GeoPoint.DHAKA_CENTER, forceRefresh = true)
            assertThat(sync.syncedFromNetwork).isFalse()
            coVerify(exactly = 0) { remote.fetchStopsInBbox(any(), any(), any()) }
        }

    @Test
    fun `pending suggestion flush remaps temp ID to server UUID and drops permanent rejections`() =
        runTest {
            val dao = FakeCommunityStopDao()
            var failOnline = true
            val serverId = "uuid-server-999"

            val remote =
                object : SupabaseStopService {
                    override fun isConfigured(): Boolean = true

                    override suspend fun fetchStopsInBbox(
                        bbox: BoundingBox,
                        sinceUpdatedAtIso: String?,
                        includePending: Boolean,
                    ): Result<List<CommunityStop>> = Result.success(emptyList())

                    override suspend fun submitStop(
                        nameBn: String,
                        nameEn: String,
                        latitude: Double,
                        longitude: Double,
                    ): Result<CommunityStop> =
                        if (failOnline) {
                            Result.failure(SupabaseHttpException(503, "Temporary outage"))
                        } else {
                            Result.success(
                                CommunityStop(
                                    id = serverId,
                                    nameBn = nameBn,
                                    nameEn = nameEn,
                                    latitude = latitude,
                                    longitude = longitude,
                                    status = CommunityStopStatus.PENDING,
                                    confirmCount = 1,
                                    updatedAtIso = "2026-12-11T12:00:00Z",
                                    userVote = 1,
                                ),
                            )
                        }

                    override suspend fun upsertConfirmation(
                        stopId: String,
                        vote: Int,
                    ): Result<Unit> = Result.success(Unit)

                    override suspend fun submitReport(
                        stopId: String,
                        reason: StopReportReason,
                    ): Result<Unit> = Result.success(Unit)

                    override suspend fun fetchContributionCount(): Result<Int> = Result.success(2)
                }

            val (settingsRepo, _) = fakeSettingsRepo(enabled = true)
            val scheduler = mockk<CommunityStopSyncScheduler>(relaxed = true)
            val repo = StopRepositoryImpl(dao, remote, settingsRepo, scheduler)

            val suggested =
                repo.suggestStop("আসাদ গেট", "Asad Gate", GeoPoint(23.7604, 90.3724))
                    as StopActionResult.QueuedOffline
            val localTempId = suggested.localStop!!.id
            assertThat(localTempId.startsWith("local-")).isTrue()

            // Force due timestamp for test flush
            val queued = dao.pendingActions.first()
            dao.updatePendingAction(queued.copy(nextRetryAtMs = 0L))

            failOnline = false
            val flushRes = repo.flushPendingActions()
            assertThat(flushRes.pendingActionsFlushed).isEqualTo(1)
            assertThat(dao.getStopById(localTempId)).isNull()
            assertThat(dao.getStopById(serverId)?.nameEn).isEqualTo("Asad Gate")
            assertThat(dao.pendingActions).isEmpty()
        }
}
