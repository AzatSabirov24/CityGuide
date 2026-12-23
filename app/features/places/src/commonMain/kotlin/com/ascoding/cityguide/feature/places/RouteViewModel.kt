package com.ascoding.cityguide.feature.places

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.feature.places.data.RoutesRepository
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.Route
import com.ascoding.cityguide.model.TravelMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.seconds

data class RouteUiState(
    val place: Place,
    val mode: TravelMode,
    val content: RouteContent,
    /** Нажали «В путь»: карта следует за пользователем, пока её не сдвинут пальцем. */
    val following: Boolean = false,
)

sealed interface RouteContent {
    data object Loading : RouteContent
    /** [remaining] — сколько ещё идти; обновляется, пока пользователь движется. */
    data class Success(val route: Route, val remaining: Route = route) : RouteContent
    data class Error(val message: String) : RouteContent
}

/** Маршрут от пользователя до места; состояние null — маршрут не открыт. */
class RouteViewModel(private val repository: RoutesRepository) : ViewModel() {

    private val _state = MutableStateFlow<RouteUiState?>(null)
    val state: StateFlow<RouteUiState?> = _state.asStateFlow()

    private var mode = TravelMode.FOOT
    private var start: GeoPoint? = null
    private var waitingForLocation = false
    private var job: Job? = null

    /** Откуда построен показанный маршрут. */
    private var routeStart: GeoPoint? = null
    private var offRouteUpdates = 0

    /** После вызова экран запрашивает местоположение и передаёт его в [onLocation]. */
    fun onRouteClick(place: Place) {
        waitingForLocation = true
        _state.value = RouteUiState(place, mode, RouteContent.Loading)
        job?.cancel()
        job = viewModelScope.launch {
            delay(LOCATION_TIMEOUT)
            // Не дождались свежего местоположения — берём последнее известное. Если нет и его,
            // продолжаем ждать: пользователь мог надолго задуматься над разрешением
            waitingForLocation = start == null
            load()
        }
    }

    fun onLocation(location: GeoPoint?) {
        if (location != null) start = location
        if (!waitingForLocation) return
        waitingForLocation = false
        job?.cancel()
        load()
    }

    /** Пользователь переместился. Построение маршрута это не запускает: его начало уточняет [onLocation]. */
    fun onMove(location: GeoPoint) {
        start = location
        val current = _state.value ?: return
        val route = (current.content as? RouteContent.Success)?.route ?: return
        val remaining = route.remainingFrom(location)
        show(RouteContent.Success(route, remaining ?: route))
        if (remaining != null) {
            offRouteUpdates = 0
            return
        }
        // Одиночный скачок GPS — не повод перестраивать. А если дорога начинается далеко от дома,
        // новый маршрут будет таким же: ждём, пока пользователь куда-нибудь отойдёт
        offRouteUpdates++
        val moved = routeStart?.let { it.distanceMetersTo(location) > OFF_ROUTE_METERS } != false
        if (current.following && moved && offRouteUpdates >= OFF_ROUTE_UPDATES && job?.isActive != true) {
            reroute(current, location)
        }
    }

    fun onFollowingChanged(following: Boolean) = _state.update { it?.copy(following = following) }

    /** Прежний маршрут остаётся на карте, пока не придёт новый. */
    private fun reroute(current: RouteUiState, from: GeoPoint) {
        job = viewModelScope.launch {
            try {
                repository.findRoute(from, GeoPoint(current.place.lat, current.place.lon), current.mode)?.let {
                    routeStart = from
                    offRouteUpdates = 0
                    show(RouteContent.Success(it))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Нет сети: попробуем ещё раз после паузы
            }
            // Пока job активна, новый запрос не уйдёт: сервис маршрутов общий, часто его не дёргаем
            delay(REROUTE_PAUSE)
        }
    }

    fun onModeSelected(mode: TravelMode) {
        val current = _state.value ?: return
        if (mode == current.mode) return
        this.mode = mode
        _state.value = current.copy(mode = mode)
        // Пока ждём местоположение, запрос ещё не ушёл: он возьмёт новый способ сам
        if (!waitingForLocation) load()
    }

    fun onClose() {
        job?.cancel()
        waitingForLocation = false
        _state.value = null
    }

    private fun load() {
        val (place, mode) = _state.value ?: return
        val from = start ?: return show(RouteContent.Error("Не удалось определить, где вы. Проверьте, что геолокация включена и разрешена"))
        val to = GeoPoint(place.lat, place.lon)
        if (from.distanceMetersTo(to) > ApiContract.MAX_ROUTE_METERS) {
            return show(RouteContent.Error("Вы слишком далеко от этого места: похоже, вы в другом городе"))
        }

        routeStart = from
        offRouteUpdates = 0
        show(RouteContent.Loading)
        val previous = job
        job = viewModelScope.launch {
            show(
                try {
                    repository.findRoute(from, to, mode)?.let { RouteContent.Success(it) }
                        ?: RouteContent.Error("Сюда нет дороги для этого способа")
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    RouteContent.Error("Не удалось построить маршрут")
                },
            )
        }
        previous?.cancel()
    }

    private fun show(content: RouteContent) = _state.update { it?.copy(content = content) }

    private companion object {
        val LOCATION_TIMEOUT = 15.seconds
        val REROUTE_PAUSE = 10.seconds
        const val OFF_ROUTE_UPDATES = 3
    }
}
