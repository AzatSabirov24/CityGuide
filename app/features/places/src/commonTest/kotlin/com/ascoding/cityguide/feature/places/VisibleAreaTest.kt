package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.Place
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
class VisibleAreaTest {

    private val dispatcher = StandardTestDispatcher()
    private val wide = BoundingBox(100.0, 13.0, 101.0, 14.0)
    private val street = BoundingBox(100.50, 13.70, 100.52, 13.72)
    private val house = BoundingBox(100.505, 13.705, 100.51, 13.71)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** В городе и в [wide] мест больше лимита, на улице — [onStreet]. */
    private fun viewModel(inCity: Int, onStreet: Int, requests: MutableList<BoundingBox?>) = PlacesViewModel(
        City("bangkok", "Бангкок", "Таиланд", 13.7563, 100.5018),
        object : PlacesRepository {
            override suspend fun getPlaces(
                cityId: String, categories: List<Category>?, text: String?, near: GeoCircle?, area: BoundingBox?,
            ): List<Place> {
                requests += area
                val count = if (area == null || area == wide) inCity else onStreet
                return List(minOf(count, PlacesRepository.LIMIT)) { Place("node/$it", "Место", Category.CAFE, 13.71, 100.51) }
            }
        },
        SavedPlaces("favorites", null),
        SavedPlaces("recent", null),
    )

    @Test
    fun bigCityIsLoadedByVisibleArea() = runTest(dispatcher) {
        val requests = mutableListOf<BoundingBox?>()
        val vm = viewModel(inCity = 40_000, onStreet = 30, requests)
        fun content() = vm.state.value.content as PlacesContent.Success

        advanceUntilIdle()
        vm.onAreaVisible(wide)
        advanceUntilIdle()
        assertEquals(true, content().truncated)

        vm.onAreaVisible(street)
        advanceUntilIdle()
        assertEquals(30 to false, content().places.size to content().truncated)

        // Внутри полностью загруженной области запрос не нужен
        vm.onAreaVisible(house)
        advanceUntilIdle()
        assertEquals(listOf(null, wide, street), requests)

        // Новая категория: город снова не помещается, сразу берём видимую область
        vm.onFilterSelected(PlaceFilter.BAR)
        advanceUntilIdle()
        assertEquals(listOf(null, wide, street, null, house), requests)
        assertEquals(30, content().places.size)
    }

    @Test
    fun smallCityIsLoadedOnce() = runTest(dispatcher) {
        val requests = mutableListOf<BoundingBox?>()
        val vm = viewModel(inCity = 1500, onStreet = 30, requests)

        advanceUntilIdle()
        vm.onAreaVisible(street)
        advanceUntilIdle()

        assertEquals(listOf<BoundingBox?>(null), requests)
        assertEquals(PlacesContent.Success::class, vm.state.value.content::class)
    }
}
