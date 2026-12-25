package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class BuildingClickTest {

    private val dispatcher = StandardTestDispatcher()
    private val known = GeoPoint(43.24, 76.94)
    private val unknown = GeoPoint(43.25, 76.95)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun lastClickWinsAndFailureKeepsThePoint() = runTest(dispatcher) {
        val vm = PlacesViewModel(
            City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
            object : PlacesRepository {
                override suspend fun getPlaces(
                    cityId: String, categories: List<Category>?, text: String?, near: GeoCircle?, area: BoundingBox?,
                ) = emptyList<Place>()

                override suspend fun findBuilding(point: GeoPoint): Place? {
                    delay(1000)
                    return Place("way/1", "проспект Абая, 10", Category.ADDRESS, point.lat, point.lon).takeIf { point == known }
                }
            },
            SavedPlaces("favorites", null),
            SavedPlaces("recent", null),
        )
        vm.onBuildingClick(unknown)
        assertTrue(vm.state.value.findingAddress)
        vm.onBuildingClick(known)
        advanceUntilIdle()
        assertEquals("way/1", vm.state.value.selected?.id)
        assertFalse(vm.state.value.findingAddress)

        // Адрес не узнали, но дорогу туда построить можно
        vm.onBuildingClick(unknown)
        advanceUntilIdle()
        assertEquals(unknown, vm.state.value.selected?.let { GeoPoint(it.lat, it.lon) })

        // Закрыли, не дождавшись
        vm.onBuildingClick(known)
        vm.onPlaceSelected(null)
        advanceUntilIdle()
        assertNull(vm.state.value.selected)
        assertFalse(vm.state.value.findingAddress)
    }
}
