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

    @Test
    fun movingUpdatesOnlyRemainingPart() = runTest(dispatcher) {
        vm.onMove(here)
        assertNull(vm.state.value)

        vm.onRouteClick(cafe)
        vm.onLocation(here)
        advanceUntilIdle()
        val before = assertIs<RouteContent.Success>(vm.state.value?.content)
        vm.onMove(GeoPoint(43.245, 76.955))

        val after = assertIs<RouteContent.Success>(vm.state.value?.content)
        assertEquals(before.route, after.route)
        assertEquals(30, after.remaining.durationSeconds)
        assertEquals(1, requests.size)
    }

    private val aside = GeoPoint(43.24, 76.96)

    @Test
    fun leavingRouteRebuildsItOnce() = runTest(dispatcher) {
        vm.onRouteClick(cafe)
        vm.onLocation(here)
        advanceUntilIdle()
        vm.onFollowingChanged(true)

        // Один скачок GPS маршрут не меняет
        vm.onMove(aside)
        vm.onMove(here)
        repeat(2) { vm.onMove(aside) }
        advanceUntilIdle()
        assertEquals(1, requests.size)

        // Пока идёт запрос и пауза после него, новых запросов нет, а старый маршрут виден
        repeat(5) { vm.onMove(aside) }
        assertIs<RouteContent.Success>(vm.state.value?.content)
        advanceUntilIdle()
        assertEquals(2, requests.size)
        val content = assertIs<RouteContent.Success>(vm.state.value?.content)
        assertEquals(aside, content.route.points.first())
        assertEquals(true, vm.state.value?.following)
    }

    @Test
    fun routeIsNotRebuiltWhileOnlyViewed() = runTest(dispatcher) {
        vm.onRouteClick(cafe)
        vm.onLocation(here)
        advanceUntilIdle()
        repeat(5) { vm.onMove(aside) }
        advanceUntilIdle()
        assertEquals(1, requests.size)
    }
}
