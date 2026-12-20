package com.ascoding.cityguide.feature.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.model.City
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlin.time.Duration.Companion.milliseconds

data class CityPickerUiState(
    val query: String = "",
    val content: CitiesContent = CitiesContent.Loading,
)

sealed interface CitiesContent {
    data object Loading : CitiesContent
    data class Success(val cities: List<City>) : CitiesContent
    data class Error(val message: String) : CitiesContent
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class CityPickerViewModel(
    private val repository: CitiesRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    /** Увеличивается при нажатии «Повторить», чтобы перезапустить поиск с тем же текстом. */
    private val retryTrigger = MutableStateFlow(0)

    private val content = combine(
        query
            .map { it.trim() }
            // Не отправляем запрос на каждую букву: ждём паузу в наборе
            .debounce(SEARCH_DEBOUNCE)
            .distinctUntilChanged(),
        retryTrigger,
    ) { text, _ -> text }
        // flatMapLatest отменяет предыдущий запрос, если пользователь продолжил печатать
        .flatMapLatest { text -> search(text) }

    val state: StateFlow<CityPickerUiState> =
        combine(query, content) { text, content -> CityPickerUiState(text, content) }
            .stateIn(
                scope = viewModelScope,
                // Держим подписку 5 с после ухода с экрана: переживает поворот без нового запроса
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CityPickerUiState(),
            )

    fun onQueryChange(text: String) {
        query.value = text
    }

    fun onRetry() {
        retryTrigger.value++
    }

    private fun search(text: String) = flow<CitiesContent> {
        val result = try {
            CitiesContent.Success(repository.searchCities(text))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            CitiesContent.Error(e.message ?: "Не удалось загрузить города")
        }
        emit(result)
    }.onStart { emit(CitiesContent.Loading) }

    private companion object {
        val SEARCH_DEBOUNCE = 300.milliseconds
    }
}
