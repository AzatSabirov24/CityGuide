package com.ascoding.cityguide.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PlacesUiState(
    val categories: List<Category> = Category.entries,
    val selectedCategory: Category = Category.FOOD,
    val content: PlacesContent = PlacesContent.Loading,
)

sealed interface PlacesContent {
    data object Loading : PlacesContent
    data class Success(val places: List<Place>) : PlacesContent
    data class Error(val message: String) : PlacesContent
}

class PlacesViewModel(
    private val cityId: String,
    private val repository: PlacesRepository,
) : ViewModel() {

    private val _state = MutableStateFlow(PlacesUiState())
    val state: StateFlow<PlacesUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    init {
        load(_state.value.selectedCategory)
    }

    fun onCategorySelected(category: Category) {
        if (category == _state.value.selectedCategory) return
        load(category)
    }

    fun onRetry() {
        load(_state.value.selectedCategory)
    }

    private fun load(category: Category) {
        // Быстрое переключение чипов: отменяем прошлый запрос,
        // чтобы старый ответ не перезаписал список новой категории.
        loadJob?.cancel()
        _state.update { it.copy(selectedCategory = category, content = PlacesContent.Loading) }

        loadJob = viewModelScope.launch {
            val content = try {
                PlacesContent.Success(repository.getPlaces(cityId, category))
            } catch (e: CancellationException) {
                // Отмену нельзя «проглатывать», иначе корутина не завершится корректно.
                throw e
            } catch (e: Exception) {
                PlacesContent.Error(e.message ?: "Не удалось загрузить места")
            }
            _state.update { it.copy(content = content) }
        }
    }
}
