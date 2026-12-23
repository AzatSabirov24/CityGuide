package com.ascoding.cityguide.feature.cities

import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.model.City
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AddCityTest {

    private val dispatcher = StandardTestDispatcher()
    private val istanbul = City("N1", "Стамбул", "Турция", 41.0, 28.97, available = false)

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    /** Сервер отвечает «ещё загружается» [polls] раз, потом отдаёт город или ошибку. */
    private fun TestScope.openPicker(polls: Int, fails: Boolean = false): CityPickerViewModel {
        var left = polls
        val vm = CityPickerViewModel(
            object : CitiesRepository {
                override suspend fun searchCities(query: String) = emptyList<City>()
                override suspend fun searchWorld(query: String) = listOf(istanbul)
                override suspend fun download(cityId: String): City? = when {
                    left-- > 0 -> null
                    fails -> error("502")
                    else -> istanbul.copy(available = true)
                }
            },
        )
        backgroundScope.launch { vm.state.collect {} }
        vm.onOpen()
        vm.onQueryChange("стамбул")
        advanceUntilIdle()
        return vm
    }

    @Test
    fun cityIsFoundInTheWorldAndOpenedWhenReady() = runTest(dispatcher) {
        val vm = openPicker(polls = 3)
        assertNull(vm.state.value.world.search)

        vm.onSearchWorld()
        advanceUntilIdle()
        assertEquals(CitiesContent.Success(listOf(istanbul)), vm.state.value.world.search)

        vm.onDownload(istanbul)
        runCurrent()
        assertEquals(istanbul, vm.state.value.world.downloading)

        advanceUntilIdle()
        assertNull(vm.state.value.world.downloading)
        assertEquals("N1", vm.state.value.world.downloaded?.id)
    }

    @Test
    fun cityIsNotOpenedAfterTheSheetIsClosed() = runTest(dispatcher) {
        val vm = openPicker(polls = 3)
        vm.onDownload(istanbul)
        runCurrent()
        vm.onClose()
        advanceUntilIdle()

        assertEquals(WorldState(), vm.state.value.world)
    }

    @Test
    fun failureIsShown() = runTest(dispatcher) {
        val vm = openPicker(polls = 1, fails = true)
        vm.onDownload(istanbul)
        advanceUntilIdle()

        assertTrue(vm.state.value.world.downloadFailed)
        assertNull(vm.state.value.world.downloading)
    }
}
