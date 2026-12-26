package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.feature.places.data.ChipSettings
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.Place
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class ChipSettingsTest {

    private val dispatcher = StandardTestDispatcher()
    private val settings = MapSettings()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun choiceSurvivesRestartInFixedOrder() {
        ChipSettings(settings).apply {
            toggle(PlaceFilter.FUEL)
            toggle(PlaceFilter.CAFE)
            toggle(PlaceFilter.EAT)
        }
        val expected = listOf(PlaceFilter.CAFE) + (ChipSettings.DEFAULT - PlaceFilter.EAT) + PlaceFilter.FUEL
        assertEquals(expected, ChipSettings(settings).chips.value)
        ChipSettings(settings).reset()
        assertEquals(ChipSettings.DEFAULT, ChipSettings(settings).chips.value)
    }

    @Test
    fun lastChipStaysAndUnknownNamesAreIgnored() {
        settings.putString("map_chips", "PARK,REMOVED,FAVORITES")
        val chips = ChipSettings(settings)
        chips.toggle(PlaceFilter.PARK)
        assertEquals(listOf(PlaceFilter.PARK), chips.chips.value)
        settings.putString("map_chips", "REMOVED")
        assertEquals(ChipSettings.DEFAULT, ChipSettings(settings).chips.value)
    }

    @Test
    fun everyFilterButFavoritesCanBeChosen() {
        PlaceFilter.entries.forEach {
            assertEquals(it == PlaceFilter.FAVORITES, it.group == null, it.name)
            assertEquals(it == PlaceFilter.FAVORITES, it.categories.isEmpty(), it.name)
        }
    }

    @Test
    fun removingSelectedChipShowsFirstRemaining() = runTest(dispatcher) {
        val requests = mutableListOf<List<Category>?>()
        val chips = ChipSettings(settings)
        val vm = PlacesViewModel(
            City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
            object : PlacesRepository {
                override suspend fun getPlaces(
                    cityId: String, categories: List<Category>?, text: String?, area: BoundingBox?,
                ): List<Place> {
                    requests += categories
                    return emptyList()
                }
            },
            SavedPlaces("favorites", settings),
            SavedPlaces("recent", settings),
            chips,
        )
        advanceUntilIdle()
        chips.toggle(PlaceFilter.PARK)
        advanceUntilIdle()
        assertEquals(listOf<List<Category>?>(PlaceFilter.EAT.categories), requests)

        chips.toggle(PlaceFilter.EAT)
        advanceUntilIdle()
        assertEquals(PlaceFilter.BAR, vm.state.value.selectedFilter)
        assertEquals(chips.chips.value, vm.state.value.chips)
        assertEquals(PlaceFilter.BAR.categories, requests.last())
    }
}
