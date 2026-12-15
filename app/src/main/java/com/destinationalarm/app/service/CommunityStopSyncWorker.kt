package com.destinationalarm.app.service

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.repository.LocationProvider
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@EntryPoint
@InstallIn(SingletonComponent::class)
interface CommunitySyncEntryPoint {
    fun settingsRepository(): SettingsRepository

    fun stopRepository(): StopRepository

    fun locationProvider(): LocationProvider

    fun syncScheduler(): CommunityStopSyncScheduler
}

class CommunityStopSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val entryPoint =
            EntryPointAccessors.fromApplication(
                applicationContext,
                CommunitySyncEntryPoint::class.java,
            )
        val settings = entryPoint.settingsRepository().settings.first()
        if (!settings.communityStopsEnabled) {
            entryPoint.syncScheduler().cancelAll()
            return Result.success()
        }

        val repo = entryPoint.stopRepository()
        val flushResult = repo.flushPendingActions()
        val isPeriodic = inputData.getBoolean(KEY_IS_PERIODIC, false)
        if (isPeriodic) {
            val anchor =
                entryPoint.locationProvider().getCurrentOrLastKnownLocation()
                    ?: GeoPoint.DHAKA_CENTER
            repo.syncNearbyStops(center = anchor, forceRefresh = false)
            repo.refreshContributionCount()
        }

        return if (!flushResult.syncedFromNetwork && flushResult.skippedReason?.startsWith("Transient") == true) {
            Result.retry()
        } else {
            Result.success()
        }
    }

    companion object {
        const val KEY_IS_PERIODIC = "key_is_periodic"
    }
}

@Singleton
class CommunityStopSyncScheduler
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val workManager by lazy { WorkManager.getInstance(context) }

        fun schedulePeriodicSync(enabled: Boolean) {
            if (!enabled) {
                cancelAll()
                return
            }

            // Respect metered data (UNMETERED Wi-Fi) and battery health for background discovery sync.
            val constraints =
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresBatteryNotLow(true)
                    .build()

            val request =
                PeriodicWorkRequestBuilder<CommunityStopSyncWorker>(24, TimeUnit.HOURS)
                    .setConstraints(constraints)
                    .setInputData(
                        androidx.work.workDataOf(CommunityStopSyncWorker.KEY_IS_PERIODIC to true),
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
                    .build()

            workManager.enqueueUniquePeriodicWork(
                PERIODIC_SYNC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                request,
            )
        }

        fun enqueueImmediateFlush() {
            val constraints =
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .setRequiresBatteryNotLow(true)
                    .build()

            val request =
                OneTimeWorkRequestBuilder<CommunityStopSyncWorker>()
                    .setConstraints(constraints)
                    .setInputData(
                        androidx.work.workDataOf(CommunityStopSyncWorker.KEY_IS_PERIODIC to false),
                    )
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                    .build()

            workManager.enqueueUniqueWork(
                IMMEDIATE_FLUSH_WORK,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun cancelAll() {
            workManager.cancelUniqueWork(PERIODIC_SYNC_WORK)
            workManager.cancelUniqueWork(IMMEDIATE_FLUSH_WORK)
        }

        companion object {
            private const val PERIODIC_SYNC_WORK = "community_stops_periodic_sync"
            private const val IMMEDIATE_FLUSH_WORK = "community_stops_immediate_flush"
        }
    }
