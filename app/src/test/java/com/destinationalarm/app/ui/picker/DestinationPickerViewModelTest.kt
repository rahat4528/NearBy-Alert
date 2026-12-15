package com.destinationalarm.app.ui.picker

import androidx.lifecycle.SavedStateHandle
import com.destinationalarm.app.domain.model.AppSettings
import com.destinationalarm.app.domain.model.Destination
import com.destinationalarm.app.domain.model.GeoPoint
import com.destinationalarm.app.domain.model.PlaceSearchResult
import com.destinationalarm.app.domain.model.PlaceSource
import com.destinationalarm.app.domain.repository.DestinationRepository
import com.destinationalarm.app.domain.repository.GeocodingProvider
import com.destinationalarm.app.domain.repository.LocationProvider
import com.destinationalarm.app.domain.repository.SettingsRepository
import com.destinationalarm.app.domain.repository.StopRepository
import com.google.common.truth.Truth.assertThat
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DestinationPickerViewModelTest {
    private val testDispatcher = StandardTestDispatcher()
    private lateinit var destinationRepo: DestinationRepository
    private lateinit var placeSearchRepo: GeocodingProvider
    private lateinit var locationProvider: LocationProvider
    private lateinit var settingsRepo: SettingsRepository
    private lateinit var stopRepo: StopRepository
    private val settingsFlow = MutableStateFlow(AppSettings())

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
        destinationRepo = mockk(relaxed = true)
        placeSearchRepo = mockk(relaxed = true)
        locationProvider = mockk(relaxed = true)
        settingsRepo =
            mockk(relaxed = true) {
                coEvery { settings } returns settingsFlow
            }
        stopRepo = mockk(relaxed = true)
        coEvery { locationProvider.getCurrentOrLastKnownLocation() } returns GeoPoint.DHAKA_CENTER
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `tapping map reverse geocodes and sets pinned location`() =
        runTest {
            val point = GeoPoint(23.7561, 90.3872)
            coEvery { placeSearchRepo.reverseGeocode(point) } returns ("Farmgate" to "Farmgate, Dhaka")

            val vm =
                DestinationPickerViewModel(
                    SavedStateHandle(),
                    destinationRepo,
                    placeSearchRepo,
                    locationProvider,
                    settingsRepo,
                    stopRepo,
                )
            advanceUntilIdle()

            vm.onMapTapped(point)
            advanceUntilIdle()

            val state = vm.uiState.value
            assertThat(state.pinnedLocation).isEqualTo(point)
            assertThat(state.locationName).isEqualTo("Farmgate")
            assertThat(state.locationAddress).isEqualTo("Farmgate, Dhaka")
        }

    @Test
    fun `custom radius text clamps between 10m and 20000m`() =
        runTest {
            val vm =
                DestinationPickerViewModel(
                    SavedStateHandle(),
                    destinationRepo,
                    placeSearchRepo,
                    locationProvider,
                    settingsRepo,
                    stopRepo,
                )
            advanceUntilIdle()

            vm.onRadiusTextChanged("25000")
            vm.normalizeRadiusInput()
            assertThat(vm.uiState.value.radiusMeters).isEqualTo(20_000)

            vm.onRadiusTextChanged("3")
            vm.normalizeRadiusInput()
            assertThat(vm.uiState.value.radiusMeters).isEqualTo(10)
        }

    @Test
    fun `confirmDestinationAlarm persists active destination and favorite label`() =
        runTest {
            val result =
                PlaceSearchResult(
                    id = "offline_farmgate",
                    name = "Farmgate",
                    address = "Kazi Nazrul Islam Ave, Dhaka",
                    latitude = 23.7561,
                    longitude = 90.3872,
                    source = PlaceSource.OFFLINE_DHAKA_PRESET,
                )
            coEvery { placeSearchRepo.resolvePlaceCoordinates(result) } returns result
            coEvery { destinationRepo.setActiveAlarm(any()) } returns 1L

            val vm =
                DestinationPickerViewModel(
                    SavedStateHandle(),
                    destinationRepo,
                    placeSearchRepo,
                    locationProvider,
                    settingsRepo,
                    stopRepo,
                )
            advanceUntilIdle()

            vm.onSearchResultSelected(result)
            advanceUntilIdle()
            vm.onPresetRadiusSelected(300)
            vm.setFavoriteLabel("Office")

            var confirmedId = -1L
            vm.confirmDestinationAlarm { confirmedId = it }
            advanceUntilIdle()

            assertThat(confirmedId).isEqualTo(1L)
            coVerify {
                destinationRepo.setActiveAlarm(
                    match { dest: Destination ->
                        dest.name == "Farmgate" &&
                            dest.radiusMeters == 300 &&
                            dest.isFavorite &&
                            dest.favoriteLabel == "Office"
                    },
                )
            }
        }
}
