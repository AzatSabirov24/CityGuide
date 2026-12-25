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
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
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
class MyLocationTest {

    private val dispatcher = StandardTestDispatcher()
    private val here = GeoPoint(43.24, 76.95)
    private val there = GeoPoint(43.25, 76.96)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel() = PlacesViewModel(
        City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
        object : PlacesRepository {
            override suspend fun getPlaces(cityId: String, categories: List<Category>?, text: String?, near: GeoCircle?, area: BoundingBox?) =
                emptyList<Place>()
        },
        SavedPlaces("favorites", null),
        SavedPlaces("recent", null),
    )

    @Test
    fun mapMovesOnlyAfterClick() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onUserLocation(here)
        assertEquals(here, vm.state.value.userLocation)
        assertNull(vm.state.value.focusTarget)

        vm.onMyLocationClick()
        assertTrue(vm.state.value.locating)
        vm.onUserLocation(there)
        assertEquals(there, vm.state.value.focusTarget)
        assertFalse(vm.state.value.locating)

        vm.onFocused(here) // закончилась прошлая анимация
        assertEquals(there, vm.state.value.focusTarget)
        vm.onFocused(there)
        assertNull(vm.state.value.focusTarget)
    }

    @Test
    fun failureIsReportedOnlyAfterClickAndKeepsLastLocation() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onUserLocation(null)
        assertFalse(vm.state.value.locationFailed)

        vm.onUserLocation(here)
        vm.onMyLocationClick()
        vm.onUserLocation(null)
        assertTrue(vm.state.value.locationFailed)
        assertEquals(here, vm.state.value.userLocation)
    }

    @Test
    fun lateAnswerStillMovesMap() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onMyLocationClick()
        advanceTimeBy(16_000)
        assertTrue(vm.state.value.locationFailed)
        assertFalse(vm.state.value.locating)

        vm.onUserLocation(here)
        assertEquals(here, vm.state.value.focusTarget)
        assertFalse(vm.state.value.locationFailed)
    }
}
