package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.feature.places.data.RoutesRepository
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.Route
import com.ascoding.cityguide.model.TravelMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class RouteViewModelTest {

    private val dispatcher = StandardTestDispatcher()
    private val here = GeoPoint(43.24, 76.95)
    private val cafe = Place("node/1", "Кафе", Category.CAFE, 43.25, 76.96)

    /** Каждый запрос идёт секунду; расстояние зависит от способа, чтобы отличать ответы. */
    private val requests = mutableListOf<TravelMode>()
    private val vm by lazy {
        RouteViewModel(object : RoutesRepository {
            override suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route {
                requests += mode
                delay(1000)
                return Route(mode.ordinal, 60, listOf(from, to))
            }
        })
    }

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun switchingModeCancelsPreviousRequest() = runTest(dispatcher) {
        vm.onRouteClick(cafe)
        vm.onLocation(here)
        advanceTimeBy(500)
        vm.onModeSelected(TravelMode.CAR)
        advanceUntilIdle()

        assertEquals(listOf(TravelMode.FOOT, TravelMode.CAR), requests)
        val content = assertIs<RouteContent.Success>(vm.state.value?.content)
        assertEquals(TravelMode.CAR.ordinal, content.route.distanceMeters)
    }

    @Test
    fun timeoutUsesLastKnownLocation() = runTest(dispatcher) {
        vm.onLocation(here)
        vm.onRouteClick(cafe)
        advanceUntilIdle()
        assertIs<RouteContent.Success>(vm.state.value?.content)
    }

    @Test
    fun lateLocationStillBuildsRoute() = runTest(dispatcher) {
        vm.onRouteClick(cafe)
        advanceUntilIdle()
        assertIs<RouteContent.Error>(vm.state.value?.content)

        vm.onLocation(here)
        advanceUntilIdle()
        assertIs<RouteContent.Success>(vm.state.value?.content)
    }

    @Test
    fun farPlaceAndDeniedLocationAreErrorsWithoutRequest() = runTest(dispatcher) {
        vm.onRouteClick(cafe)
        vm.onLocation(null)
        assertIs<RouteContent.Error>(vm.state.value?.content)

        vm.onRouteClick(cafe)
        vm.onLocation(GeoPoint(13.75, 100.5))
        advanceUntilIdle()
        assertIs<RouteContent.Error>(vm.state.value?.content)
        assertEquals(emptyList(), requests)
    }

    @Test
    fun closedRouteDoesNotReappear() = runTest(dispatcher) {
        vm.onRouteClick(cafe)
        vm.onLocation(here)
        advanceTimeBy(500)
        vm.onClose()
        advanceUntilIdle()
        assertNull(vm.state.value)
    }
}
