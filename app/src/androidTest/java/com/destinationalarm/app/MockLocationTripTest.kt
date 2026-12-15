package com.destinationalarm.app

import android.content.Context
import android.location.Location
import android.location.LocationManager
import android.location.provider.ProviderProperties
import android.os.Build
import android.os.SystemClock
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.tracking.AlarmTriggerEngine
import com.destinationalarm.app.domain.tracking.LocationFix
import com.destinationalarm.app.domain.tracking.TriggerConfig
import com.destinationalarm.app.domain.tracking.TriggerEvent
import com.destinationalarm.app.domain.tracking.TriggerState
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented test verifying mock-location movement toward a Dhaka destination
 * triggers the arrival alarm after 2 consecutive in-radius fixes.
 *
 * Requires mock locations allowed for the test package on the target device/emulator.
 */
@RunWith(AndroidJUnit4::class)
class MockLocationTripTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val testProviderName = "nearby_mock_gps"

    @After
    fun cleanup() {
        runCatching { locationManager.removeTestProvider(testProviderName) }
    }

    @Test
    fun mockLocationStreamMovesUserToDestinationAndTriggersOnce() {
        val registeredMockProvider =
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    locationManager.addTestProvider(
                        testProviderName,
                        false,
                        false,
                        false,
                        false,
                        true,
                        true,
                        true,
                        ProviderProperties.POWER_USAGE_LOW,
                        ProviderProperties.ACCURACY_FINE,
                    )
                } else {
                    @Suppress("DEPRECATION")
                    locationManager.addTestProvider(
                        testProviderName,
                        false,
                        false,
                        false,
                        false,
                        true,
                        true,
                        true,
                        1,
                        1,
                    )
                }
                locationManager.setTestProviderEnabled(testProviderName, true)
                true
            }.getOrDefault(false)

        val target = GeoPoint(23.7389, 90.3958) // Shahbagh
        val engine = AlarmTriggerEngine()
        val config = TriggerConfig(target = target, radiusMeters = 300)
        var state = TriggerState()
        val firedEvents = mutableListOf<TriggerEvent>()

        val waypoints =
            listOf(
                // Farmgate (~2.1 km)
                GeoPoint(23.7561, 90.3872),
                // Karwan Bazar / Bangla Motor (~800 m)
                GeoPoint(23.7450, 90.3910),
                // Entering Shahbagh (#1)
                GeoPoint(23.7395, 90.3955),
                // Inside Shahbagh (#2 -> triggers)
                GeoPoint(23.7390, 90.3958),
            )

        for (wp in waypoints) {
            val location =
                Location(testProviderName).apply {
                    latitude = wp.latitude
                    longitude = wp.longitude
                    accuracy = 12f
                    speed = 10f
                    time = System.currentTimeMillis()
                    elapsedRealtimeNanos = SystemClock.elapsedRealtimeNanos()
                }
            if (registeredMockProvider) {
                locationManager.setTestProviderLocation(testProviderName, location)
            }
            val eval =
                engine.evaluate(
                    fix =
                        LocationFix(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            accuracyMeters = location.accuracy,
                            speedMetersPerSecond = location.speed,
                            timestampMs = location.time,
                        ),
                    config = config,
                    currentState = state,
                )
            state = eval.updatedState
            if (eval.event is TriggerEvent.FinalAlarm) {
                firedEvents += eval.event
            }
        }

        assertEquals(1, firedEvents.size)
        assertTrue(state.hasFiredFinalAlarm)
    }
}
