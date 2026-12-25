package com.ascoding.cityguide.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.model.BoundingBox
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

/** Чипсы на карте; остальные категории находятся через поиск. */
enum class PlaceFilter(val title: String, val categories: List<Category>) {
    /** Места с устройства, а не с сервера. */
    FAVORITES("Избранное", emptyList()),
    EAT("Еда", listOf(Category.CAFE, Category.FOOD, Category.FAST_FOOD)),
    BAR("Бары", listOf(Category.BAR)),
    SIGHT("Интересное", listOf(Category.SIGHT)),
    SHOP("Магазины", listOf(Category.SHOP)),
    MONEY("Деньги", listOf(Category.BANK)),
    PHARMACY("Аптеки", listOf(Category.PHARMACY)),
    MASSAGE("Массаж", listOf(Category.MASSAGE)),
}

data class PlacesUiState(
    val selectedFilter: PlaceFilter = PlaceFilter.EAT,
    /** Что ищем вместо [selectedFilter]; null — поиск не открыт. */
    val searchText: String? = null,
    /** Нашли места по запросу — показать их все на карте; сбрасывается в [PlacesViewModel.onResultsShown]. */
    val showResults: Boolean = false,
    /** null — весь город. */
    val radiusKm: Int? = null,
    /** null, пока местоположение определяется или радиус не выбран. */
    val radiusCenter: RadiusCenter? = null,
    /** Последнее известное местоположение; null, пока не определено. */
    val userLocation: GeoPoint? = null,
    /** Нажали «Моё местоположение» и ждём ответа. */
    val locating: Boolean = false,
    /** Куда перевести карту; сбрасывается в [PlacesViewModel.onFocused]. */
    val focusTarget: GeoPoint? = null,
    val locationFailed: Boolean = false,
    val content: PlacesContent = PlacesContent.Loading,
    /** Место с открытой карточкой; его может не быть в [content], если карту сдвинули или оно из недавних. */
    val selected: Place? = null,
    /** Нажали на здание и ждём его адрес. */
    val findingAddress: Boolean = false,
    val favorites: List<Place> = emptyList(),
    /** Что недавно искали в этом городе. */
    val recent: List<Place> = emptyList(),
)

sealed interface PlacesContent {
    data object Loading : PlacesContent
    /** [truncated] — в видимой области мест больше, чем показано. */
    data class Success(val places: List<Place>, val truncated: Boolean = false) : PlacesContent
    data class Error(val message: String) : PlacesContent
}

class PlacesViewModel(
    private val city: City,
    private val repository: PlacesRepository,
    private val favorites: SavedPlaces,
    private val recent: SavedPlaces,
) : ViewModel() {

    private val _state = MutableStateFlow(PlacesUiState())
    val state: StateFlow<PlacesUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var locationTimeoutJob: Job? = null
    private var focusTimeoutJob: Job? = null
    private var addressJob: Job? = null
    private var focusWhenFound = false

    /** Что сейчас видно на карте; null, пока карты нет. */
    private var visibleArea: BoundingBox? = null

    /** Места не поместились в один ответ, поэтому загружаем их по видимой области. */
    private var loadByArea = false

    /** Область, где загружены все места. */
    private var completeArea: BoundingBox? = null

    init {
        load()
        viewModelScope.launch {
            recent.places(city.id).collect { places -> _state.update { it.copy(recent = places) } }
        }
        viewModelScope.launch {
            favorites.places(city.id).collect { places ->
                _state.update {
                    // Не load(): карта не должна мигать и сдвигаться
                    val shown = it.searchText == null && it.selectedFilter == PlaceFilter.FAVORITES &&
                        it.content is PlacesContent.Success
                    it.copy(favorites = places, content = if (shown) PlacesContent.Success(favoritePlaces(nearCircle())) else it.content)
                }
            }
        }
    }

    /** null — карточку закрыли. */
    fun onPlaceSelected(place: Place?) {
        if (place != null && _state.value.searchText != null) recent.add(city.id, place)
        addressJob?.cancel()
        _state.update { it.copy(selected = place, findingAddress = false) }
    }

    fun onBuildingClick(point: GeoPoint) {
        addressJob?.cancel()
        _state.update { it.copy(selected = null, findingAddress = true) }
        addressJob = viewModelScope.launch {
            val building = repository.findBuilding(point) ?: Place(
                "point/${point.toQueryValue()}", "Здание", Category.ADDRESS, point.lat, point.lon,
                address = "не удалось узнать адрес", kind = "building",
            )
            _state.update { it.copy(selected = building, findingAddress = false) }
        }
    }

    /** Место из подсказок поиска. */
    fun onRecentSelected(place: Place) {
        addressJob?.cancel()
        recent.add(city.id, place)
        _state.update {
            // К новому месту карта переходит сама, а к уже открытому её надо вернуть
            val opened = it.selected?.id == place.id
            it.copy(selected = place, findingAddress = false, focusTarget = if (opened) GeoPoint(place.lat, place.lon) else it.focusTarget)
        }
    }

    fun onRouteRequested(place: Place) = recent.add(city.id, place)

    fun onRecentClear() = recent.clear(city.id)

    fun onFavoriteToggle(place: Place) = favorites.toggle(city.id, place)

    fun onFilterSelected(filter: PlaceFilter) {
        val current = _state.value
        if (filter == current.selectedFilter && current.searchText == null) return
        _state.update { it.copy(selectedFilter = filter, searchText = null, selected = null) }
        load()
    }

    fun onSearch(text: String) {
        val query = text.trim().take(ApiContract.MAX_QUERY_LENGTH)
        if (query.isEmpty()) return
        _state.update { it.copy(searchText = query, selected = null) }
        load()
    }

    /** Возвращаемся к категории, которая была до поиска. */
    fun onSearchClear() {
        _state.update { it.copy(searchText = null, selected = null) }
        load()
    }

    fun onResultsShown() {
        _state.update { it.copy(showResults = false) }
    }

    /** После выбора радиуса экран запрашивает местоположение и передаёт его в [onLocationResult]. */
    fun onRadiusSelected(radiusKm: Int?) {
        locationTimeoutJob?.cancel()
        _state.update { it.copy(radiusKm = radiusKm, radiusCenter = null, selected = null) }
        load()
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
        if (location != null) _state.update { it.copy(userLocation = location) }
        if (_state.value.radiusKm == null) return
        _state.update { it.copy(radiusCenter = radiusCenter(location, city)) }
        load()
    }

    /** После нажатия экран запрашивает местоположение и передаёт его в [onUserLocation]. */
    fun onMyLocationClick() {
        focusWhenFound = true
        _state.update { it.copy(locating = true, locationFailed = false) }
        focusTimeoutJob?.cancel()
        focusTimeoutJob = viewModelScope.launch {
            delay(LOCATION_TIMEOUT)
            _state.update { it.copy(locating = false, locationFailed = true) }
        }
    }

    /**
     * Местоположение для точки на карте. Карту двигаем, только если пользователь нажал кнопку, —
     * в том числе когда ответ пришёл после таймаута.
     */
    fun onUserLocation(location: GeoPoint?) {
        focusTimeoutJob?.cancel()
        val focus = focusWhenFound
        focusWhenFound = false
        _state.update {
            it.copy(
                userLocation = location ?: it.userLocation,
                locating = false,
                focusTarget = if (focus && location != null) location else it.focusTarget,
                locationFailed = focus && location == null,
            )
        }
    }

    /** Сравниваем цель, чтобы завершение прошлой анимации не отменило новую. */
    fun onFocused(target: GeoPoint) {
        _state.update { if (it.focusTarget == target) it.copy(focusTarget = null) else it }
    }

    fun onLocationFailedShown() {
        _state.update { it.copy(locationFailed = false) }
    }

    fun onRetry() {
        load()
    }

    /** Карта остановилась. Если весь город уже загружен, ничего не делаем. */
    fun onAreaVisible(area: BoundingBox) {
        visibleArea = area
        if (!loadByArea || completeArea?.contains(area) == true) return
        val near = nearCircle()
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                val content = getArea(area, near)
                _state.update { it.copy(content = content) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Оставляем прежние места: следующее движение карты повторит запрос
            }
        }
    }

    private suspend fun getArea(area: BoundingBox, near: GeoCircle?): PlacesContent.Success {
        val places = getPlaces(near, area)
        val truncated = places.size >= PlacesRepository.LIMIT
        completeArea = area.takeIf { !truncated }
        return PlacesContent.Success(places, truncated)
    }

    private suspend fun getPlaces(near: GeoCircle?, area: BoundingBox? = null): List<Place> {
        val text = _state.value.searchText
        if (text == null && _state.value.selectedFilter == PlaceFilter.FAVORITES) return favoritePlaces(near)
        val categories = _state.value.selectedFilter.categories.takeIf { text == null }
        return repository.getPlaces(city.id, categories, text, near, area)
    }

    private fun favoritePlaces(near: GeoCircle?): List<Place> = favorites.places(city.id).value.filter {
        near == null || near.center.distanceMetersTo(GeoPoint(it.lat, it.lon)) <= near.radiusMeters
    }

    /** null — радиус не выбран или местоположение ещё не известно. */
    private fun nearCircle(): GeoCircle? {
        val radiusKm = _state.value.radiusKm ?: return null
        return _state.value.radiusCenter?.let { GeoCircle(it.point, radiusKm * 1000) }
    }

    private fun load() {
        // Быстрое переключение чипов: отменяем прошлый запрос,
        // чтобы старый ответ не перезаписал список новой категории.
        loadJob?.cancel()
        loadByArea = false
        completeArea = null
        _state.update { it.copy(content = PlacesContent.Loading, showResults = false) }

        val text = _state.value.searchText
        val radiusKm = _state.value.radiusKm
        val near = nearCircle()
        // Ждём местоположение: загрузку продолжит onLocationResult
        if (radiusKm != null && near == null) return

        loadJob = viewModelScope.launch {
            val content = try {
                val places = getPlaces(near)
                loadByArea = places.size >= PlacesRepository.LIMIT
                val area = visibleArea
                if (loadByArea && area != null) getArea(area, near) else PlacesContent.Success(places, loadByArea)
            } catch (e: CancellationException) {
                // Отмену нельзя «проглатывать», иначе корутина не завершится корректно.
                throw e
            } catch (e: Exception) {
                PlacesContent.Error(e.message ?: "Не удалось загрузить места")
            }
            // Больниц в городе сотни, и часть всегда на экране: карту двигаем, только если нашлось немного.
            // С радиусом она и так показывает весь круг
            val found = (content as? PlacesContent.Success)?.places.orEmpty()
            val isFavorites = text == null && _state.value.selectedFilter == PlaceFilter.FAVORITES
            val showResults = radiusKm == null && !loadByArea && found.isNotEmpty() &&
                (isFavorites || text != null && found.size <= MAX_RESULTS_TO_SHOW)
            // Нашёлся ровно тот адрес — нажимать на него уже незачем
            if (text != null) found.singleOrNull()?.let { recent.add(city.id, it) }
            _state.update { it.copy(content = content, showResults = showResults) }
        }
    }

    private companion object {
        val LOCATION_TIMEOUT = 15.seconds
        const val MAX_RESULTS_TO_SHOW = 20
    }
}

private fun BoundingBox.contains(other: BoundingBox) =
    minLon <= other.minLon && minLat <= other.minLat && maxLon >= other.maxLon && maxLat >= other.maxLat
