package com.ascoding.cityguide.wear

import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {

    private val here = GeoPoint(43.24, 76.95)
    private val far = Place("node/1", "Magnum", Category.SHOP, 43.30, 76.95)
    private val close = Place("node/2", "Magnum", Category.SHOP, 43.25, 76.95)
    private var answer: () -> List<Place> = { listOf(far, close) }

    private val vm by lazy {
        SearchViewModel(object : PlacesRepository {
            override suspend fun getPlaces(
                cityId: String, categories: List<Category>?, text: String?, near: GeoCircle?, area: BoundingBox?,
            ) = answer()
        })
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun foundIds() = assertIs<SearchState.Found>(vm.state.value).places.map { it.place.id }

    @Test
    fun closestPlaceIsFirst() {
        vm.onLocation(here)
        vm.search(" Magnum ")
        assertEquals(listOf(close.id, far.id), foundIds())
    }

    @Test
    fun keepsServerOrderForHouseNumbersAndWithoutLocation() {
        vm.search("Magnum")
        assertEquals(listOf(far.id, close.id), foundIds())
        vm.onLocation(here)
        vm.search("Абая 10")
        assertEquals(listOf(far.id, close.id), foundIds())
    }

    @Test
    fun lateLocationSortsFoundPlacesOnce() {
        vm.search("Magnum")
        vm.onLocation(here)
        assertEquals(listOf(close.id, far.id), foundIds())
        vm.onLocation(GeoPoint(far.lat, far.lon))
        assertEquals(listOf(close.id, far.id), foundIds())
    }

    @Test
    fun showsEverythingFound() {
        answer = { List(500) { far.copy(id = "node/$it") } }
        vm.search("кафе")
        assertEquals(500, foundIds().size)
    }

    @Test
    fun failureCanBeRetriedAndBlankTextIsIgnored() {
        vm.search("  ")
        assertEquals(SearchState.Idle, vm.state.value)
        answer = { error("нет сети") }
        vm.search("Magnum")
        assertEquals(SearchState.Error("Magnum"), vm.state.value)
    }
}
