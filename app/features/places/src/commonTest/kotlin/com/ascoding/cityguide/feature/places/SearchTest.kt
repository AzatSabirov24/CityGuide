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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SearchTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun searchReplacesCategoryAndClearRestoresIt() = runTest(dispatcher) {
        val requests = mutableListOf<Pair<List<Category>?, String?>>()
        val vm = PlacesViewModel(
            City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
            object : PlacesRepository {
                override suspend fun getPlaces(cityId: String, categories: List<Category>?, text: String?, near: GeoCircle?, area: BoundingBox?): List<Place> {
                    requests += categories to text
                    return listOf(Place("node/1", "Место", Category.HOSPITAL, 43.25, 76.96))
                }
            },
            SavedPlaces("favorites", null),
            SavedPlaces("recent", null),
        )
        vm.onFilterSelected(PlaceFilter.BAR)
        advanceUntilIdle()
        assertFalse(vm.state.value.showResults)

        vm.onSearch("  ")
        vm.onSearch(" больница ")
        advanceUntilIdle()
        assertTrue(vm.state.value.showResults)
        vm.onResultsShown()

        vm.onSearchClear()
        advanceUntilIdle()
        assertNull(vm.state.value.searchText)

        vm.onSearch("вузы")
        advanceUntilIdle()
        vm.onFilterSelected(PlaceFilter.BAR) // та же категория, но из поиска
        advanceUntilIdle()

        val bar = listOf(Category.BAR) to null
        assertEquals(listOf(bar, null to "больница", bar, null to "вузы", bar), requests)
    }
}
