package com.destinationalarm.app

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.destinationalarm.app.debug.E2eEntryPoint
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.service.AlarmPlaybackService
import com.destinationalarm.app.service.TrackingForegroundService
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Drives the real services through the situations that used to silence or lose the alarm. */
@RunWith(AndroidJUnit4::class)
class AlarmReliabilityTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val app =
        EntryPointAccessors.fromApplication(context, E2eEntryPoint::class.java)
    private val alarm get() = app.alarmStateHolder().state.value
    private val stop =
        Destination(
            name = "Reliability E2E",
            address = "Dhaka",
            latitude = 23.7389,
            longitude = 90.3958,
            radiusMeters = 300,
        )

    @Before
    fun setUp() {
        val permissions =
            buildList {
                add(Manifest.permission.ACCESS_COARSE_LOCATION)
                add(Manifest.permission.ACCESS_FINE_LOCATION)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        permissions.forEach { automation.grantRuntimePermission(context.packageName, it) }
        cleanUp()
    }

    @After
    fun cleanUp() =
        runBlocking {
            app.tripControlUseCase().cancelTrip()
            app.alarmDispatcher().clearAlerts()
            delay(1_000L) // cancelTrip() is delivered asynchronously
            assertTrue(
                "Services did not shut down",
                waitUntil { !TrackingForegroundService.isServiceRunning && !alarm.isRinging && !alarm.isSnoozed },
            )
        }

    @Test
    fun reopeningTripWhileRingingKeepsAlarmRinging() =
        runBlocking {
            val id = startTracking()
            app.alarmDispatcher().dispatchFinalAlarm(stop.copy(id = id), 120.0)
            assertTrue("Alarm did not ring", waitUntil { alarm.isRinging })

            sendToTracking(TrackingForegroundService.ACTION_START, id)
            delay(3_000L)

            assertTrue("Re-opening the trip silenced the alarm", alarm.isRinging)
        }

    @Test
    fun secondArrivalSignalDoesNotRestartEscalation() =
        runBlocking {
            val destination = stop.copy(id = app.destinationRepository().setActiveAlarm(stop))
            app.alarmDispatcher().dispatchFinalAlarm(destination, 120.0)
            assertTrue("Alarm did not ring", waitUntil { alarm.elapsedSeconds >= 3L })

            app.alarmDispatcher().dispatchFinalAlarm(destination, 90.0)
            delay(1_500L)

            assertTrue("Escalation restarted at ${alarm.elapsedSeconds}s", alarm.elapsedSeconds >= 3L)
        }

    @Test
    fun cancellingWhileAlarmIsStartingNeitherCrashesNorRings() =
        runBlocking {
            val destination = stop.copy(id = app.destinationRepository().setActiveAlarm(stop))
            repeat(5) {
                app.alarmDispatcher().dispatchFinalAlarm(destination, 120.0)
                app.alarmDispatcher().clearAlerts()
            }
            delay(2_000L)
            assertTrue("Cancelled alarm rang", !alarm.isRinging)

            app.alarmDispatcher().dispatchFinalAlarm(destination, 120.0)
            assertTrue("Alarm did not ring after a cancelled one", waitUntil { alarm.isRinging })
        }

    @Test
    fun stoppingWhileAlarmIsStartingKeepsItStopped() =
        runBlocking {
            val destination = stop.copy(id = app.destinationRepository().setActiveAlarm(stop))
            repeat(2) { app.alarmDispatcher().dispatchFinalAlarm(destination, 120.0) }
            context.startService(
                Intent(context, AlarmPlaybackService::class.java).setAction(AlarmPlaybackService.ACTION_STOP_ALARM),
            )
            delay(4_000L)

            assertTrue("Alarm rang after it was stopped", !alarm.isRinging)
        }

    @Test
    fun rearmingRightAfterCancellingKeepsTracking() =
        runBlocking {
            val id = startTracking()
            repeat(10) {
                sendToTracking(TrackingForegroundService.ACTION_STOP, id)
                sendToTracking(TrackingForegroundService.ACTION_START, id)
                delay(it * 20L)
            }
            delay(2_000L)

            assertTrue("Re-armed trip is not tracking", TrackingForegroundService.isServiceRunning)
        }

    @Test
    fun snoozedAlarmRingsAgainAfterOneMinute() =
        runBlocking {
            val destination = stop.copy(id = app.destinationRepository().setActiveAlarm(stop))
            app.alarmDispatcher().dispatchFinalAlarm(destination, 120.0)
            assertTrue("Alarm did not ring", waitUntil { alarm.isRinging })

            context.startService(
                Intent(context, AlarmPlaybackService::class.java).setAction(AlarmPlaybackService.ACTION_SNOOZE_1M),
            )
            assertTrue("Alarm did not snooze", waitUntil { alarm.isSnoozed && !alarm.isRinging })
            assertTrue("Snoozed alarm never rang again", waitUntil(75_000L) { alarm.isRinging })
        }

    @Test
    fun stoppingFromNotificationClearsSavedTrip() =
        runBlocking {
            val id = startTracking()
            sendToTracking(TrackingForegroundService.ACTION_USER_STOP, id)

            assertTrue("Tracking kept running", waitUntil { !TrackingForegroundService.isServiceRunning })
            delay(1_000L)
            assertNull(app.destinationRepository().observeActiveAlarm().first())
        }

    @Test
    fun stoppingWhileTripIsStartingLeavesNothingRunning() =
        runBlocking {
            repeat(10) {
                val id = app.destinationRepository().setActiveAlarm(stop)
                sendToTracking(TrackingForegroundService.ACTION_START, id)
                sendToTracking(TrackingForegroundService.ACTION_USER_STOP, id)
                delay(it * 20L)
            }
            delay(3_000L)

            assertTrue("A stopped trip kept running", !TrackingForegroundService.isServiceRunning)
            assertNull(app.destinationRepository().observeActiveAlarm().first())
        }

    private suspend fun startTracking(): Long {
        val id = app.destinationRepository().setActiveAlarm(stop)
        sendToTracking(TrackingForegroundService.ACTION_START, id)
        assertTrue("Tracking did not start", waitUntil { TrackingForegroundService.isServiceRunning })
        return id
    }

    private fun sendToTracking(
        action: String,
        destinationId: Long,
    ) {
        val intent =
            Intent(context, TrackingForegroundService::class.java)
                .setAction(action)
                .putExtra(TrackingForegroundService.EXTRA_DESTINATION_ID, destinationId)
        if (action == TrackingForegroundService.ACTION_START) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
    }

    private suspend fun waitUntil(
        timeoutMs: Long = 10_000L,
        condition: () -> Boolean,
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (condition()) return true
            delay(100L)
        }
        return condition()
    }
}
