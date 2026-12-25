package com.ascoding.cityguide.feature.cities

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.model.City
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

data class CityPickerUiState(
    val query: String = "",
    val content: CitiesContent = CitiesContent.Loading,
    val world: WorldState = WorldState(),
)

/** Города, которых на сервере ещё нет. */
data class WorldState(
    /** Найденное в мире; null, пока не искали. */
    val search: CitiesContent? = null,
    /** Город, который загружается на сервер. */
    val downloading: City? = null,
    /** Город загрузился при открытой шторке: сразу открываем его. */
    val downloaded: City? = null,
    val downloadFailed: Boolean = false,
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

    private val world = MutableStateFlow(WorldState())
    private var worldSearchJob: Job? = null
    private var isOpen = false

    val state: StateFlow<CityPickerUiState> =
        combine(query, content, world, ::CityPickerUiState)
            .stateIn(
                scope = viewModelScope,
                // Держим подписку 5 с после ухода с экрана: переживает поворот без нового запроса
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = CityPickerUiState(),
            )

    /** ViewModel переживает шторку: старый запрос в новой не нужен, а идущая загрузка остаётся. */
    fun onOpen() {
        isOpen = true
        onQueryChange("")
        world.update { it.copy(downloadFailed = false) }
    }

    fun onClose() {
        isOpen = false
        world.update { it.copy(downloaded = null) }
    }

    fun onQueryChange(text: String) {
        query.value = text
        worldSearchJob?.cancel()
        world.update { it.copy(search = null) }
    }

    fun onSearchWorld() {
        val text = query.value.trim()
        if (text.isEmpty()) return
        worldSearchJob?.cancel()
        world.update { it.copy(search = CitiesContent.Loading) }
        worldSearchJob = viewModelScope.launch {
            val result = try {
                CitiesContent.Success(repository.searchWorld(text))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                CitiesContent.Error("Не удалось найти город. Попробуйте ещё раз")
            }
            world.update { it.copy(search = result) }
        }
    }

    fun onDownload(city: City) {
        if (world.value.downloading != null) return
        world.update { it.copy(downloading = city, downloadFailed = false) }
        viewModelScope.launch {
            val ready = try {
                awaitCity(city.id)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
            world.update { it.copy(downloading = null, downloaded = ready.takeIf { isOpen }, downloadFailed = ready == null) }
            if (ready != null) onRetry() // город появился в общем списке
        }
    }

    private suspend fun awaitCity(id: String): City {
        while (true) {
            repository.download(id)?.let { return it }
            delay(POLL_INTERVAL)
        }
    }

    fun onRetry() {
        retryTrigger.value++
    }

    private fun search(text: String) = flow<CitiesContent> {
        val result = try {
            CitiesContent.Success(repository.searchCities(text))
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            CitiesContent.Error("Не удалось загрузить города. Попробуйте ещё раз")
        }
        emit(result)
    }.onStart { emit(CitiesContent.Loading) }

    private companion object {
        val SEARCH_DEBOUNCE = 300.milliseconds

        /** Сервер и сам держит запрос несколько секунд. */
        val POLL_INTERVAL = 1.seconds
    }
}
