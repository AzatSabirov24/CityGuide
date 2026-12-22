package com.ascoding.cityguide.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

data class PlacesUiState(
    val categories: List<Category> = Category.entries,
    val selectedCategory: Category = Category.FOOD,
    /** null — весь город. */
    val radiusKm: Int? = null,
    /** null, пока местоположение определяется или радиус не выбран. */
    val radiusCenter: RadiusCenter? = null,
    val content: PlacesContent = PlacesContent.Loading,
)

sealed interface PlacesContent {
    data object Loading : PlacesContent
    data class Success(val places: List<Place>) : PlacesContent
    data class Error(val message: String) : PlacesContent
}

class PlacesViewModel(
    private val city: City,
    private val repository: PlacesRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PlacesUiState())
    val state: StateFlow<PlacesUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var locationTimeoutJob: Job? = null

    init {
        load(_state.value.selectedCategory)
    }

    fun onCategorySelected(category: Category) {
        if (category == _state.value.selectedCategory) return
        load(category)
    }

    /** После выбора радиуса экран запрашивает местоположение и передаёт его в [onLocationResult]. */
    fun onRadiusSelected(radiusKm: Int?) {
        locationTimeoutJob?.cancel()
        _state.update { it.copy(radiusKm = radiusKm, radiusCenter = null) }
        load(_state.value.selectedCategory)
        if (radiusKm != null) {
            locationTimeoutJob = viewModelScope.launch {
                delay(LOCATION_TIMEOUT)
                onLocationResult(null)
            }
        }
    }

    /** Ответ может прийти и после таймаута (долго думали над разрешением) — тогда он уточнит список. */
    fun onLocationResult(location: GeoPoint?) {
        locationTimeoutJob?.cancel()
        if (_state.value.radiusKm == null) return
        _state.update { it.copy(radiusCenter = radiusCenter(location, city)) }
        load(_state.value.selectedCategory)
    }

    fun onRetry() {
        load(_state.value.selectedCategory)
    }

    private fun load(category: Category) {
        // Быстрое переключение чипов: отменяем прошлый запрос,
        // чтобы старый ответ не перезаписал список новой категории.
        loadJob?.cancel()
        _state.update { it.copy(selectedCategory = category, content = PlacesContent.Loading) }

        val radiusKm = _state.value.radiusKm
        // Ждём местоположение: загрузку продолжит onLocationResult
        val near = radiusKm?.let {
            val center = _state.value.radiusCenter ?: return
            GeoCircle(center.point, it * 1000)
        }

        loadJob = viewModelScope.launch {
            val content = try {
                PlacesContent.Success(repository.getPlaces(city.id, category, near))
            } catch (e: CancellationException) {
                // Отмену нельзя «проглатывать», иначе корутина не завершится корректно.
                throw e
            } catch (e: Exception) {
                PlacesContent.Error(e.message ?: "Не удалось загрузить места")
            }
            _state.update { it.copy(content = content) }
        }
    }

    private companion object {
        val LOCATION_TIMEOUT = 15.seconds
    }
}
