package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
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
class SavedPlacesTest {

    private val dispatcher = StandardTestDispatcher()
    private val settings = MapSettings()
    private val favorites = SavedPlaces("favorites", settings)
    private val recent = SavedPlaces("recent", settings, limit = 2)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun place(id: String, lat: Double = 43.24) = Place(id, "Место $id", Category.ADDRESS, lat, 76.89)

    private fun SavedPlaces.ids(cityId: String) = places(cityId).value.map { it.id }

    private fun viewModel(vararg found: Place) = PlacesViewModel(
        City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
        object : PlacesRepository {
            override suspend fun getPlaces(
                cityId: String, categories: List<Category>?, text: String?, near: GeoCircle?, area: BoundingBox?,
            ) = found.toList()
        },
        favorites,
        recent,
    )

    @Test
    fun placesAreKeptPerCityAndSurviveRestart() {
        recent.add("almaty", place("1"))
        recent.add("almaty", place("2"))
        recent.add("almaty", place("1"))
        recent.add("hanoi", place("3"))
        assertEquals(listOf("1", "2"), recent.ids("almaty"))

        recent.add("almaty", place("4"))
        val restarted = SavedPlaces("recent", settings, limit = 2)
        assertEquals(listOf("4", "1"), restarted.ids("almaty"))
        assertEquals(listOf("3"), restarted.ids("hanoi"))

        restarted.clear("almaty")
        assertEquals(emptyList(), SavedPlaces("recent", settings).ids("almaty"))
        assertEquals(listOf("3"), SavedPlaces("recent", settings).ids("hanoi"))
    }

    @Test
    fun onlySearchedPlacesAndRoutesBecomeRecent() = runTest(dispatcher) {
        val vm = viewModel(place("1"), place("2"))
        advanceUntilIdle()
        vm.onPlaceSelected(place("1")) // просто нажали на карте
        assertEquals(emptyList(), recent.ids("almaty"))

        vm.onSearch("Абая")
        advanceUntilIdle()
        assertEquals(emptyList(), recent.ids("almaty"))
        vm.onPlaceSelected(place("2"))
        vm.onRouteRequested(place("3"))
        advanceUntilIdle()
        assertEquals(listOf("3", "2"), vm.state.value.recent.map { it.id })

        val single = viewModel(place("5"))
        single.onSearch("Абая 5")
        advanceUntilIdle()
        assertEquals(listOf("5", "3"), recent.ids("almaty"))
    }

    @Test
    fun favoritesFilterFollowsChangesAndRadius() = runTest(dispatcher) {
        val vm = viewModel()
        fun shown() = (vm.state.value.content as PlacesContent.Success).places.map { it.id }

        vm.onFavoriteToggle(place("near"))
        vm.onFavoriteToggle(place("far", lat = 43.40))
        vm.onFilterSelected(PlaceFilter.FAVORITES)
        advanceUntilIdle()
        assertEquals(listOf("far", "near"), shown())

        vm.onRadiusSelected(1)
        vm.onLocationResult(GeoPoint(43.2389, 76.8897))
        advanceUntilIdle()
        assertEquals(listOf("near"), shown())

        vm.onFavoriteToggle(place("near"))
        advanceUntilIdle()
        assertEquals(emptyList(), shown())
    }
}
