package com.destinationalarm.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.destinationalarm.app.data.alarm.AlarmStateHolder
import com.destinationalarm.app.data.tracking.TrackingSessionManager
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.tracking.AlarmDispatcher
import com.destinationalarm.app.domain.trip.TripControlUseCase
import com.destinationalarm.app.service.AlarmPlaybackService
import com.destinationalarm.app.service.TrackingForegroundService
import com.destinationalarm.app.service.WatchdogRecoveryHelper
import com.google.android.gms.location.LocationServices
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.tasks.await
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * End-to-end instrumented tests driving the real [TrackingForegroundService] and
 * [WatchdogRecoveryHelper] via [FusedLocationProviderClient] mock locations.
 *
 * Requires mock locations allowed for `com.destinationalarm.app` (or `com.destinationalarm.app.test`):
 *   `adb shell appops set com.destinationalarm.app android:mock_location allow`
 */
@RunWith(AndroidJUnit4::class)
class MockLocationTripTest {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface E2eEntryPoint {
        fun destinationRepository(): DestinationRepository

        fun trackingSessionManager(): TrackingSessionManager

        fun alarmStateHolder(): AlarmStateHolder

        fun tripControlUseCase(): TripControlUseCase

        fun alarmDispatcher(): AlarmDispatcher
    }

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private lateinit var entryPoint: E2eEntryPoint

    @Before
    fun setUp() {
        entryPoint =
            EntryPointAccessors.fromApplication(
                context.applicationContext,
                E2eEntryPoint::class.java,
            )
        grantPermissionsForInstrumentation()
        runBlocking {
            entryPoint.tripControlUseCase().cancelTrip()
            entryPoint.alarmDispatcher().clearAlerts()
            entryPoint.alarmStateHolder().reset()
            context.stopService(Intent(context, AlarmPlaybackService::class.java))
            context.stopService(Intent(context, TrackingForegroundService::class.java))
        }
    }

    @After
    fun tearDown() {
        runBlocking {
            runCatching { fusedClient.setMockMode(false).await() }
            entryPoint.tripControlUseCase().cancelTrip()
            entryPoint.alarmDispatcher().clearAlerts()
            entryPoint.alarmStateHolder().reset()
            context.stopService(Intent(context, AlarmPlaybackService::class.java))
            context.stopService(Intent(context, TrackingForegroundService::class.java))
        }
    }

    @Test
    fun mockLocationDrivesTrackingForegroundServiceToTriggerAlarmOnce() =
        runBlocking {
            val mockEnabled = runCatching { fusedClient.setMockMode(true).await() }.isSuccess
            assumeTrue(
                "Mock location app-op not enabled. " +
                    "Run: adb shell appops set com.destinationalarm.app android:mock_location allow",
                mockEnabled,
            )

            val savedId =
                entryPoint.destinationRepository().setActiveAlarm(
                    Destination(
                        name = "Shahbagh E2E",
                        address = "Shahbagh, Dhaka",
                        latitude = 23.7389,
                        longitude = 90.3958,
                        radiusMeters = 300,
                    ),
                )

            val startIntent =
                Intent(context, TrackingForegroundService::class.java).apply {
                    action = TrackingForegroundService.ACTION_START
                    putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, savedId)
                }
            ContextCompat.startForegroundService(context, startIntent)

            assertTrue(
                "TrackingForegroundService failed to enter running state",
                waitUntil(10_000L) {
                    TrackingForegroundService.isServiceRunning &&
                        entryPoint.trackingSessionManager().trackingState.value.isTracking
                },
            )

            // Farmgate (~2.1 km) -> Bangla Motor (~800 m) -> 2 consecutive inside 300 m fixes
            val waypoints =
                listOf(
                    GeoPoint(23.7561, 90.3872),
                    GeoPoint(23.7450, 90.3910),
                    GeoPoint(23.7395, 90.3955),
                    GeoPoint(23.7390, 90.3958),
                )

            pushWaypoints(waypoints, delayBetweenMs = 1_200L)

            assertTrue(
                "Expected TrackingForegroundService to trigger alarm and start AlarmPlaybackService",
                waitUntil(15_000L) {
                    entryPoint.trackingSessionManager().trackingState.value.alarmTriggered &&
                        entryPoint.alarmStateHolder().state.value.isRinging
                },
            )
            assertEquals("Shahbagh E2E", entryPoint.alarmStateHolder().state.value.destinationName)

            // Extra in-radius fix must not re-trigger once AlarmTriggerEngine locks hasFiredFinalAlarm
            val triggeredDestId = entryPoint.alarmStateHolder().state.value.destinationId
            pushMockLocation(GeoPoint(23.7389, 90.3958))
            delay(1_500L)
            assertTrue(entryPoint.trackingSessionManager().trackingState.value.alarmTriggered)
            assertEquals(triggeredDestId, entryPoint.alarmStateHolder().state.value.destinationId)
        }

    @Test
    fun watchdogRestoresTrackingAfterMidTripServiceStopAndCompletesAlarm() =
        runBlocking {
            val mockEnabled = runCatching { fusedClient.setMockMode(true).await() }.isSuccess
            assumeTrue(
                "Mock location app-op not enabled. " +
                    "Run: adb shell appops set com.destinationalarm.app android:mock_location allow",
                mockEnabled,
            )

            val savedId =
                entryPoint.destinationRepository().setActiveAlarm(
                    Destination(
                        name = "Motijheel Watchdog E2E",
                        address = "Motijheel, Dhaka",
                        latitude = 23.7330,
                        longitude = 90.4172,
                        radiusMeters = 300,
                    ),
                )

            ContextCompat.startForegroundService(
                context,
                Intent(context, TrackingForegroundService::class.java).apply {
                    action = TrackingForegroundService.ACTION_START
                    putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, savedId)
                },
            )

            assertTrue(
                "Initial TrackingForegroundService startup failed",
                waitUntil(10_000L) {
                    TrackingForegroundService.isServiceRunning &&
                        entryPoint.trackingSessionManager().trackingState.value.isTracking
                },
            )

            // Record initial far fix before simulated mid-trip kill
            pushMockLocation(GeoPoint(23.7561, 90.3872))
            delay(1_000L)

            // Simulate OS killing the foreground service while Room active destination remains persisted
            context.stopService(Intent(context, TrackingForegroundService::class.java))
            assertTrue(
                "TrackingForegroundService did not stop cleanly",
                waitUntil(8_000L) { !TrackingForegroundService.isServiceRunning },
            )
            entryPoint.trackingSessionManager().reset()
            assertFalse(entryPoint.trackingSessionManager().trackingState.value.isTracking)

            // Run Watchdog recovery and confirm service + tracking resume automatically
            WatchdogRecoveryHelper.verifyAndRecover(context.applicationContext)

            assertTrue(
                "Watchdog failed to restart TrackingForegroundService mid-trip",
                waitUntil(10_000L) {
                    TrackingForegroundService.isServiceRunning &&
                        entryPoint.trackingSessionManager().trackingState.value.isTracking
                },
            )

            pushWaypoints(
                listOf(
                    GeoPoint(23.7335, 90.4172),
                    GeoPoint(23.7330, 90.4172),
                ),
                delayBetweenMs = 1_200L,
            )

            assertTrue(
                "Restored service did not trigger final alarm upon entering radius",
                waitUntil(15_000L) {
                    entryPoint.trackingSessionManager().trackingState.value.alarmTriggered &&
                        entryPoint.alarmStateHolder().state.value.isRinging
                },
            )
            assertEquals("Motijheel Watchdog E2E", entryPoint.alarmStateHolder().state.value.destinationName)
        }

    private suspend fun pushWaypoints(
        points: List<GeoPoint>,
        delayBetweenMs: Long,
    ) {
        for (point in points) {
            pushMockLocation(point)
            delay(delayBetweenMs)
        }
    }

    private suspend fun pushMockLocation(point: GeoPoint) {
        val loc =
            Location(LocationManager.GPS_PROVIDER).apply {
                latitude = point.latitude
                longitude = point.longitude
                accuracy = 10f
                speed = 11f
                time = System.currentTimeMillis()
                elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
            }
        fusedClient.setMockLocation(loc).await()
    }

    private suspend fun waitUntil(
        timeoutMs: Long,
        predicate: () -> Boolean,
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return true
            delay(150L)
        }
        return predicate()
    }

    private fun grantPermissionsForInstrumentation() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val uiAutomation = instrumentation.uiAutomation
        val pkg = context.packageName
        val perms =
            buildList {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    add(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        perms.forEach { perm ->
            runCatching {
                uiAutomation.executeShellCommand("pm grant $pkg $perm").close()
            }
        }
        runCatching {
            uiAutomation.executeShellCommand("appops set $pkg android:mock_location allow").close()
        }
    }
}
