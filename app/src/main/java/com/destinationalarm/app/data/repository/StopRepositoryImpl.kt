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
import com.destinationalarm.app.domain.community.PendingActionType
import com.destinationalarm.app.domain.community.StopActionResult
import com.destinationalarm.app.domain.community.StopDeduplicator
import com.destinationalarm.app.domain.community.StopReportReason
import com.destinationalarm.app.domain.community.StopSyncPlanner
import com.destinationalarm.app.domain.community.StopSyncResult
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
import com.destinationalarm.app.service.CommunityStopSyncScheduler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class StopRepositoryImpl
    @Inject
    constructor(
        private val stopDao: CommunityStopDao,
        private val remoteService: SupabaseStopService,
        private val settingsRepository: SettingsRepository,
        private val syncScheduler: CommunityStopSyncScheduler,
    ) : StopRepository {
        private val deduplicator = StopDeduplicator()
        private val syncMutex = Mutex()

        override fun observeCachedStops(): Flow<List<CommunityStop>> =
            stopDao.observeAllVisibleStops().map { entities -> entities.map { it.toDomain() } }

        override suspend fun searchCachedStops(query: String): List<CommunityStop> =
            withContext(Dispatchers.IO) {
                if (!settingsRepository.settings.first().communityStopsEnabled) {
                    return@withContext emptyList()
                }
                val trimmed = query.trim()
                val entities =
                    if (trimmed.isEmpty()) {
                        stopDao.getAllVisibleStops().take(15)
                    } else {
                        stopDao.searchVisibleStops(trimmed)
                    }
                entities.map { it.toDomain() }
            }

        override suspend fun getCachedStopById(stopId: String): CommunityStop? =
            withContext(Dispatchers.IO) {
                stopDao.getStopById(stopId)?.toDomain()
            }

        override suspend fun syncNearbyStops(
            center: GeoPoint,
            forceRefresh: Boolean,
        ): StopSyncResult =
            withContext(Dispatchers.IO) {
                syncMutex.withLock {
                    val enabled = settingsRepository.settings.first().communityStopsEnabled
                    if (!enabled) {
                        return@withLock StopSyncResult(
                            syncedFromNetwork = false,
                            stopsUpdated = 0,
                            pendingActionsFlushed = 0,
                            skippedReason = "Community stops disabled",
                        )
                    }

                    val flushSummary = flushPendingActionsInternal(nowMs = System.currentTimeMillis())

                    val bbox = BoundingBox.around(center.latitude, center.longitude, radiusMeters = 6_000.0)
                    val regionKey = bbox.quantizedKey()
                    val region = stopDao.getSyncRegion(regionKey)
                    val nowMs = System.currentTimeMillis()
                    val decision =
                        StopSyncPlanner.planSync(
                            communityEnabled = true,
                            remoteConfigured = remoteService.isConfigured(),
                            forceRefresh = forceRefresh,
                            cachedRegionLastSyncedMs = region?.lastSyncedAtMs,
                            cachedRegionUpdatedAtIso = region?.lastUpdatedAtIso,
                            nowMs = nowMs,
                        )

                    if (!decision.shouldFetchFromNetwork) {
                        return@withLock StopSyncResult(
                            syncedFromNetwork = false,
                            stopsUpdated = 0,
                            pendingActionsFlushed = flushSummary.flushedCount,
                            skippedReason = decision.reason,
                        )
                    }

                    val remoteResult =
                        remoteService.fetchStopsInBbox(
                            bbox = bbox,
                            sinceUpdatedAtIso = decision.sinceUpdatedAtIso,
                            includePending = true,
                        )

                    val remoteStops =
                        remoteResult.getOrElse { error ->
                            return@withLock StopSyncResult(
                                syncedFromNetwork = false,
                                stopsUpdated = 0,
                                pendingActionsFlushed = flushSummary.flushedCount,
                                skippedReason = "Offline/network error: ${error.message ?: "unavailable"}",
                            )
                        }

                    val localById = stopDao.getAllVisibleStops().associate { it.id to it.toDomain() }
                    val pending = stopDao.getAllPendingActions().map { it.toDomain() }
                    val reconciled =
                        StopSyncPlanner.reconcileStops(
                            remoteStops = remoteStops,
                            localStopsById = localById,
                            pendingActions = pending,
                        )

                    if (reconciled.stopIdsToRemove.isNotEmpty()) {
                        stopDao.deleteStopsByIds(reconciled.stopIdsToRemove)
                    }
                    if (reconciled.stopsToUpsert.isNotEmpty()) {
                        stopDao.upsertStops(
                            reconciled.stopsToUpsert.map { CommunityStopEntity.fromDomain(it, nowMs) },
                        )
                    }

                    val nextCursor =
                        reconciled.newestUpdatedAtIso
                            ?: region?.lastUpdatedAtIso.orEmpty()
                    stopDao.upsertSyncRegion(
                        SyncRegionEntity(
                            regionKey = regionKey,
                            minLat = bbox.minLat,
                            minLng = bbox.minLng,
                            maxLat = bbox.maxLat,
                            maxLng = bbox.maxLng,
                            lastSyncedAtMs = nowMs,
                            lastUpdatedAtIso = nextCursor,
                        ),
                    )

                    StopSyncResult(
                        syncedFromNetwork = true,
                        stopsUpdated = reconciled.stopsToUpsert.size + reconciled.stopIdsToRemove.size,
                        pendingActionsFlushed = flushSummary.flushedCount,
                    )
                }
            }

        override suspend fun suggestStop(
            nameBn: String,
            nameEn: String,
            location: GeoPoint,
        ): StopActionResult =
            withContext(Dispatchers.IO) {
                val enabled = settingsRepository.settings.first().communityStopsEnabled
                if (!enabled) {
                    return@withContext StopActionResult.Failed("Community bus stops disabled in settings")
                }

                val existing = stopDao.getAllVisibleStops().map { it.toDomain() }
                val dupCheck =
                    deduplicator.checkDuplicate(
                        candidateNameBn = nameBn,
                        candidateNameEn = nameEn,
                        candidateLat = location.latitude,
                        candidateLng = location.longitude,
                        existingStops = existing,
                    )
                if (dupCheck.isDuplicate) {
                    return@withContext StopActionResult.RejectedDuplicate(dupCheck)
                }

                val nowMs = System.currentTimeMillis()
                val tempId = "local-${UUID.randomUUID()}"
                val optimistic =
                    CommunityStop(
                        id = tempId,
                        nameBn = nameBn.trim(),
                        nameEn = nameEn.trim(),
                        latitude = location.latitude,
                        longitude = location.longitude,
                        status = CommunityStopStatus.PENDING,
                        confirmCount = 1,
                        isPendingLocalAction = true,
                        userVote = 1,
                    )

                if (!remoteService.isConfigured()) {
                    stopDao.upsertStop(CommunityStopEntity.fromDomain(optimistic, nowMs))
                    stopDao.insertPendingAction(
                        PendingStopActionEntity(
                            actionType = PendingActionType.SUGGEST.name,
                            stopId = tempId,
                            nameBn = optimistic.nameBn,
                            nameEn = optimistic.nameEn,
                            latitude = optimistic.latitude,
                            longitude = optimistic.longitude,
                            nextRetryAtMs = nowMs + StopSyncPlanner.computeRetryBackoffMs(0),
                            createdAtMs = nowMs,
                        ),
                    )
                    settingsRepository.incrementCommunityContributionCount()
                    return@withContext StopActionResult.QueuedOffline(
                        localStop = optimistic,
                        reason = "Saved offline (remote not configured)",
                    )
                }

                val remoteResult =
                    remoteService.submitStop(
                        nameBn = optimistic.nameBn,
                        nameEn = optimistic.nameEn,
                        latitude = optimistic.latitude,
                        longitude = optimistic.longitude,
                    )

                remoteResult.fold(
                    onSuccess = { created ->
                        stopDao.upsertStop(CommunityStopEntity.fromDomain(created, nowMs))
                        settingsRepository.incrementCommunityContributionCount()
                        StopActionResult.Success(created)
                    },
                    onFailure = { error ->
                        val httpErr = error as? SupabaseHttpException
                        if (httpErr?.isDuplicateError == true) {
                            return@fold StopActionResult.RejectedDuplicate(
                                com.destinationalarm.app.domain.community.DuplicateCheckResult(
                                    isDuplicate = true,
                                    nameSimilarity = 1.0,
                                ),
                            )
                        }
                        if (httpErr?.isPermanentRejection == true) {
                            return@fold StopActionResult.Failed(httpErr.message)
                        }
                        // Network outage / rate limit / transient failure -> cache & queue safely
                        stopDao.upsertStop(CommunityStopEntity.fromDomain(optimistic, nowMs))
                        stopDao.insertPendingAction(
                            PendingStopActionEntity(
                                actionType = PendingActionType.SUGGEST.name,
                                stopId = tempId,
                                nameBn = optimistic.nameBn,
                                nameEn = optimistic.nameEn,
                                latitude = optimistic.latitude,
                                longitude = optimistic.longitude,
                                nextRetryAtMs = nowMs + StopSyncPlanner.computeRetryBackoffMs(0),
                                createdAtMs = nowMs,
                            ),
                        )
                        syncScheduler.enqueueImmediateFlush()
                        settingsRepository.incrementCommunityContributionCount()
                        StopActionResult.QueuedOffline(
                            localStop = optimistic,
                            reason = "Saved locally and queued for background upload",
                        )
                    },
                )
            }

        override suspend fun confirmStop(
            stopId: String,
            vote: Int,
        ): StopActionResult =
            withContext(Dispatchers.IO) {
                val enabled = settingsRepository.settings.first().communityStopsEnabled
                if (!enabled) {
                    return@withContext StopActionResult.Failed("Community bus stops disabled in settings")
                }

                val current =
                    stopDao.getStopById(stopId)?.toDomain()
                        ?: return@withContext StopActionResult.Failed("Stop not found in cache")
                val normalizedVote = if (vote >= 0) 1 else -1
                val hadUpvote = current.userVote == 1
                val delta =
                    when {
                        normalizedVote == 1 && !hadUpvote -> 1
                        normalizedVote == -1 && hadUpvote -> -1
                        else -> 0
                    }
                val nowMs = System.currentTimeMillis()
                val updatedLocal =
                    current.copy(
                        confirmCount = (current.confirmCount + delta).coerceAtLeast(0),
                        userVote = normalizedVote,
                        isPendingLocalAction = true,
                    )
                stopDao.upsertStop(CommunityStopEntity.fromDomain(updatedLocal, nowMs))
                if (current.userVote == 0) {
                    settingsRepository.incrementCommunityContributionCount()
                }

                // Local unsynced stop ID cannot be confirmed remotely until SUGGEST flushes; queue it.
                if (stopId.startsWith("local-") || !remoteService.isConfigured()) {
                    queueAction(
                        PendingStopActionEntity(
                            actionType = PendingActionType.CONFIRM.name,
                            stopId = stopId,
                            vote = normalizedVote,
                            nextRetryAtMs = nowMs + StopSyncPlanner.computeRetryBackoffMs(0),
                            createdAtMs = nowMs,
                        ),
                    )
                    return@withContext StopActionResult.QueuedOffline(
                        localStop = updatedLocal,
                        reason = "Confirmation saved locally and queued",
                    )
                }

                remoteService.upsertConfirmation(stopId, normalizedVote).fold(
                    onSuccess = {
                        val synced = updatedLocal.copy(isPendingLocalAction = false)
                        stopDao.upsertStop(CommunityStopEntity.fromDomain(synced, nowMs))
                        StopActionResult.Success(synced)
                    },
                    onFailure = { error ->
                        val httpErr = error as? SupabaseHttpException
                        if (httpErr?.isPermanentRejection == true) {
                            StopActionResult.Failed(httpErr.message)
                        } else {
                            queueAction(
                                PendingStopActionEntity(
                                    actionType = PendingActionType.CONFIRM.name,
                                    stopId = stopId,
                                    vote = normalizedVote,
                                    nextRetryAtMs = nowMs + StopSyncPlanner.computeRetryBackoffMs(0),
                                    createdAtMs = nowMs,
                                ),
                            )
                            StopActionResult.QueuedOffline(
                                localStop = updatedLocal,
                                reason = "Confirmation queued for background retry",
                            )
                        }
                    },
                )
            }

        override suspend fun reportStop(
            stopId: String,
            reason: StopReportReason,
        ): StopActionResult =
            withContext(Dispatchers.IO) {
                val enabled = settingsRepository.settings.first().communityStopsEnabled
                if (!enabled) {
                    return@withContext StopActionResult.Failed("Community bus stops disabled in settings")
                }
                val current =
                    stopDao.getStopById(stopId)?.toDomain()
                        ?: return@withContext StopActionResult.Failed("Stop not found in cache")

                val nowMs = System.currentTimeMillis()
                val updatedLocal =
                    current.copy(
                        reportCount = if (current.reportedByMe) current.reportCount else current.reportCount + 1,
                        reportedByMe = true,
                        isPendingLocalAction = true,
                    )
                stopDao.upsertStop(CommunityStopEntity.fromDomain(updatedLocal, nowMs))
                if (!current.reportedByMe) {
                    settingsRepository.incrementCommunityContributionCount()
                }

                if (stopId.startsWith("local-") || !remoteService.isConfigured()) {
                    queueAction(
                        PendingStopActionEntity(
                            actionType = PendingActionType.REPORT.name,
                            stopId = stopId,
                            reportReason = reason.name,
                            nextRetryAtMs = nowMs + StopSyncPlanner.computeRetryBackoffMs(0),
                            createdAtMs = nowMs,
                        ),
                    )
                    return@withContext StopActionResult.QueuedOffline(
                        localStop = updatedLocal,
                        reason = "Report saved locally and queued",
                    )
                }

                remoteService.submitReport(stopId, reason).fold(
                    onSuccess = {
                        val synced = updatedLocal.copy(isPendingLocalAction = false)
                        stopDao.upsertStop(CommunityStopEntity.fromDomain(synced, nowMs))
                        StopActionResult.Success(synced)
                    },
                    onFailure = { error ->
                        val httpErr = error as? SupabaseHttpException
                        if (httpErr?.isPermanentRejection == true) {
                            StopActionResult.Failed(httpErr.message)
                        } else {
                            queueAction(
                                PendingStopActionEntity(
                                    actionType = PendingActionType.REPORT.name,
                                    stopId = stopId,
                                    reportReason = reason.name,
                                    nextRetryAtMs = nowMs + StopSyncPlanner.computeRetryBackoffMs(0),
                                    createdAtMs = nowMs,
                                ),
                            )
                            StopActionResult.QueuedOffline(
                                localStop = updatedLocal,
                                reason = "Report queued for background retry",
                            )
                        }
                    },
                )
            }

        override suspend fun flushPendingActions(): StopSyncResult =
            withContext(Dispatchers.IO) {
                syncMutex.withLock {
                    if (!settingsRepository.settings.first().communityStopsEnabled) {
                        return@withLock StopSyncResult(
                            syncedFromNetwork = false,
                            stopsUpdated = 0,
                            pendingActionsFlushed = 0,
                            skippedReason = "Community stops disabled",
                        )
                    }
                    val summary = flushPendingActionsInternal(nowMs = System.currentTimeMillis())
                    StopSyncResult(
                        syncedFromNetwork = summary.flushedCount > 0,
                        stopsUpdated = summary.flushedCount,
                        pendingActionsFlushed = summary.flushedCount,
                        skippedReason = if (summary.hadTransientFailure) "Transient retry scheduled" else null,
                    )
                }
            }

        override suspend fun refreshContributionCount() {
            withContext(Dispatchers.IO) {
                if (!settingsRepository.settings.first().communityStopsEnabled || !remoteService.isConfigured()) {
                    return@withContext
                }
                remoteService.fetchContributionCount().onSuccess { count ->
                    settingsRepository.updateCommunityContributionCount(count)
                }
            }
        }

        private suspend fun queueAction(entity: PendingStopActionEntity) {
            stopDao.insertPendingAction(entity)
            if (remoteService.isConfigured()) {
                syncScheduler.enqueueImmediateFlush()
            }
        }

        private data class FlushSummary(
            val flushedCount: Int,
            val hadTransientFailure: Boolean,
        )

        private suspend fun flushPendingActionsInternal(nowMs: Long): FlushSummary {
            if (!remoteService.isConfigured()) {
                return FlushSummary(flushedCount = 0, hadTransientFailure = false)
            }
            val dueActions = stopDao.getDuePendingActions(nowMs)
            if (dueActions.isEmpty()) {
                return FlushSummary(flushedCount = 0, hadTransientFailure = false)
            }

            var flushed = 0
            var transientFailure = false
            val idRemap = mutableMapOf<String, String>()

            for (action in dueActions) {
                val effectiveStopId = idRemap[action.stopId] ?: action.stopId
                val type = runCatching { PendingActionType.valueOf(action.actionType) }.getOrNull()
                if (type == null) {
                    stopDao.deletePendingAction(action.localId)
                    continue
                }

                when (type) {
                    PendingActionType.SUGGEST -> {
                        val res =
                            remoteService.submitStop(
                                nameBn = action.nameBn,
                                nameEn = action.nameEn,
                                latitude = action.latitude,
                                longitude = action.longitude,
                            )
                        res.fold(
                            onSuccess = { serverStop ->
                                idRemap[action.stopId] = serverStop.id
                                stopDao.remapPendingStopId(action.stopId, serverStop.id)
                                stopDao.deleteStopById(action.stopId)
                                stopDao.upsertStop(CommunityStopEntity.fromDomain(serverStop, nowMs))
                                stopDao.deletePendingAction(action.localId)
                                flushed++
                            },
                            onFailure = { error ->
                                handlePendingFailure(action, error, nowMs)?.also { transientFailure = true }
                            },
                        )
                    }
                    PendingActionType.CONFIRM -> {
                        if (effectiveStopId.startsWith("local-")) {
                            transientFailure = true
                            continue
                        }
                        val res = remoteService.upsertConfirmation(effectiveStopId, action.vote)
                        res.fold(
                            onSuccess = {
                                stopDao.deletePendingAction(action.localId)
                                markStopSynced(effectiveStopId, nowMs)
                                flushed++
                            },
                            onFailure = { error ->
                                handlePendingFailure(action, error, nowMs)?.also { transientFailure = true }
                            },
                        )
                    }
                    PendingActionType.REPORT -> {
                        if (effectiveStopId.startsWith("local-")) {
                            transientFailure = true
                            continue
                        }
                        val reason =
                            StopReportReason.entries.firstOrNull {
                                it.name == action.reportReason || it.wireValue == action.reportReason
                            } ?: StopReportReason.WRONG_LOCATION
                        val res = remoteService.submitReport(effectiveStopId, reason)
                        res.fold(
                            onSuccess = {
                                stopDao.deletePendingAction(action.localId)
                                markStopSynced(effectiveStopId, nowMs)
                                flushed++
                            },
                            onFailure = { error ->
                                handlePendingFailure(action, error, nowMs)?.also { transientFailure = true }
                            },
                        )
                    }
                }
            }
            return FlushSummary(flushedCount = flushed, hadTransientFailure = transientFailure)
        }

        private suspend fun markStopSynced(
            stopId: String,
            nowMs: Long,
        ) {
            stopDao.getStopById(stopId)?.let { existing ->
                stopDao.upsertStop(existing.copy(isPendingLocalAction = false, cachedAtMs = nowMs))
            }
        }

        private suspend fun handlePendingFailure(
            action: PendingStopActionEntity,
            error: Throwable,
            nowMs: Long,
        ): Unit? {
            val httpErr = error as? SupabaseHttpException
            if (httpErr?.isPermanentRejection == true) {
                stopDao.deletePendingAction(action.localId)
                if (action.actionType == PendingActionType.SUGGEST.name) {
                    stopDao.deleteStopById(action.stopId)
                }
                return null
            }
            val nextAttempt = action.attemptCount + 1
            val delayMs = StopSyncPlanner.computeRetryBackoffMs(nextAttempt)
            stopDao.updatePendingAction(
                action.copy(
                    attemptCount = nextAttempt,
                    nextRetryAtMs = nowMs + delayMs,
                ),
            )
            return Unit
        }
    }
