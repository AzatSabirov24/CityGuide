package com.ascoding.cityguide.wear

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface SearchState {
    data object Idle : SearchState
    data class Loading(val query: String) : SearchState
    /** Пустой список — ничего не нашлось. */
    data class Found(val query: String, val places: List<FoundPlace>) : SearchState
    data class Error(val query: String) : SearchState
}

/** [distanceMeters] по прямой; null, пока местоположение не известно. */
data class FoundPlace(val place: Place, val distanceMeters: Int?)

class SearchViewModel(private val repository: PlacesRepository) : ViewModel() {

    private val _state = MutableStateFlow<SearchState>(SearchState.Idle)
    val state: StateFlow<SearchState> = _state.asStateFlow()

    private var here: GeoPoint? = null
    private var job: Job? = null

    fun onLocation(location: GeoPoint?) {
        if (location != null) here = location
    }

    fun search(text: String) {
        val query = text.trim().take(ApiContract.MAX_QUERY_LENGTH)
        if (query.isEmpty()) return
        job?.cancel()
        _state.value = SearchState.Loading(query)
        job = viewModelScope.launch {
            _state.value = try {
                val places = repository.getPlaces(CITY_ID, categories = null, text = query, near = null)
                SearchState.Found(query, arrange(places, query))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                SearchState.Error(query)
            }
        }
    }

    /** Ближайшие первыми. Но если искали дом по номеру, сервер уже поставил вперёд сам адрес. */
    private fun arrange(places: List<Place>, query: String): List<FoundPlace> {
        val found = places.map { place ->
            FoundPlace(place, here?.distanceMetersTo(GeoPoint(place.lat, place.lon))?.toInt())
        }
        val sorted = if (query.any(Char::isDigit)) found else found.sortedBy { it.distanceMeters ?: 0 }
        return sorted.take(MAX_RESULTS)
    }

    private companion object {
        // ponytail: пока в базе только Алматы; с другими городами брать ближайший к пользователю
        const val CITY_ID = "almaty"
        const val MAX_RESULTS = 20
    }
}
