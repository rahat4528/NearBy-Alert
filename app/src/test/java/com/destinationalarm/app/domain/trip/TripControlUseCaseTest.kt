package com.destinationalarm.app.domain.trip

import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.tracking.TrackingState
import com.destinationalarm.app.domain.tracking.TrackingStatus
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class TripControlUseCaseTest {
    private val homeStop =
        Destination(
            id = 10L,
            name = "Uttara House Building",
            address = "Dhaka",
            latitude = 23.8759,
            longitude = 90.3996,
            radiusMeters = 500,
            isFavorite = true,
            favoriteLabel = "Home",
        )

    private fun createUseCase(
        favorites: List<Destination> = listOf(homeStop),
        activeAlarm: Destination? = null,
        trackingState: TrackingState = TrackingState(),
        serviceAlive: Boolean = false,
        readiness: TripReadinessStatus =
            TripReadinessStatus(
                hasLocationPermission = true,
                hasBackgroundLocation = true,
                hasNotifications = true,
                isGpsEnabled = true,
            ),
        startOutcome: ServiceStartOutcome = ServiceStartOutcome.STARTED,
        defaultRadius: Int = 300,
    ): Triple<TripControlUseCase, DestinationRepository, TripRuntimeGateway> {
        val destRepo =
            mockk<DestinationRepository>(relaxed = true) {
                every { observeFavorites() } returns MutableStateFlow(favorites)
                every { observeActiveAlarm() } returns MutableStateFlow(activeAlarm)
                coEvery { getDestinationById(10L) } returns homeStop
                coEvery { setActiveAlarm(any()) } answers { firstArg<Destination>().id.takeIf { it > 0 } ?: 10L }
            }
        val settingsRepo =
            mockk<SettingsRepository>(relaxed = true) {
                every { settings } returns MutableStateFlow(AppSettings(defaultRadiusMeters = defaultRadius))
            }
        val runtimeGateway =
            mockk<TripRuntimeGateway>(relaxed = true) {
                every { currentTrackingState() } returns trackingState
                every { isTrackingServiceAlive() } returns serviceAlive
                every { readinessStatus() } returns readiness
                every { startTrackingService(any()) } returns startOutcome
            }
        val syncGateway = mockk<QuickAccessSyncGateway>(relaxed = true)

        return Triple(
            TripControlUseCase(destRepo, settingsRepo, runtimeGateway, syncGateway),
            destRepo,
            runtimeGateway,
        )
    }

    @Test
    fun `reconciles stale active alarm after process crash against dead service`() =
        runTest {
            val (useCase, _, _) =
                createUseCase(
                    activeAlarm = homeStop,
                    trackingState = TrackingState(isTracking = false, destination = null),
                    serviceAlive = false,
                )

            val snapshot = useCase.getTripState()
            assertThat(snapshot.isTracking).isFalse()
            assertThat(snapshot.hasStaleStoppedTrip).isTrue()
            assertThat(snapshot.activeDestination).isEqualTo(homeStop)
            assertThat(snapshot.remainingDistanceMeters).isNull()
        }

    @Test
    fun `startTrip rejects cleanly when location permission or GPS is missing`() =
        runTest {
            val (noPermUseCase, destNoPerm, _) =
                createUseCase(
                    readiness = TripReadinessStatus(false, false, true, true),
                )
            assertThat(noPermUseCase.startTrip(10L)).isEqualTo(StartTripResult.PermissionsMissing)
            coVerify(exactly = 0) { destNoPerm.setActiveAlarm(any()) }

            val (noGpsUseCase, destNoGps, _) =
                createUseCase(
                    readiness = TripReadinessStatus(true, true, true, false),
                )
            assertThat(noGpsUseCase.startTrip(10L)).isEqualTo(StartTripResult.GpsDisabled)
            coVerify(exactly = 0) { destNoGps.setActiveAlarm(any()) }
        }

    @Test
    fun `startTrip applies last-used radius and routes to foreground UI when OS blocks background FGS`() =
        runTest {
            val (useCase, destRepo, _) =
                createUseCase(
                    startOutcome = ServiceStartOutcome.BLOCKED_BACKGROUND_RESTRICTION,
                    defaultRadius = 100,
                )

            val result = useCase.startTrip(destinationId = null, useLastUsedRadius = true)
            assertThat(result).isEqualTo(StartTripResult.RequiresForegroundUiRoute(10L))
            coVerify { destRepo.setActiveAlarm(match { it.radiusMeters == 100 && it.id == 10L }) }
        }

    @Test
    fun `cancelTrip stops service and clears active alarm`() =
        runTest {
            val (useCase, destRepo, runtimeGateway) =
                createUseCase(
                    activeAlarm = homeStop,
                    trackingState = TrackingState(isTracking = true, status = TrackingStatus.TRACKING),
                    serviceAlive = true,
                )

            assertThat(useCase.cancelTrip()).isTrue()
            verify { runtimeGateway.stopTrackingService() }
            coVerify { destRepo.clearActiveAlarm() }
        }
}
