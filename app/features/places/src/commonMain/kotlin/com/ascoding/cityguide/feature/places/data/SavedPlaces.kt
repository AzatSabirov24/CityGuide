package com.ascoding.cityguide.feature.places.data

import com.ascoding.cityguide.model.Place
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json

/**
 * Места, сохранённые на устройстве, — у каждого города свои. Новые идут первыми.
 * [settings] — null, если хранилище недоступно, например в приватном окне браузера: тогда помним до закрытия.
 */
// ponytail: храним снимок места; если часы работы в избранном устареют, запрашивать место по id
class SavedPlaces(
    private val name: String,
    private val settings: Settings?,
    private val limit: Int = Int.MAX_VALUE,
) {
    private val cities = mutableMapOf<String, MutableStateFlow<List<Place>>>()

    fun places(cityId: String): StateFlow<List<Place>> = city(cityId).asStateFlow()

    /** Уже сохранённое место поднимается наверх. */
    fun add(cityId: String, place: Place) =
        save(cityId, (listOf(place) + city(cityId).value.filter { it.id != place.id }).take(limit))

    fun toggle(cityId: String, place: Place) {
        val places = city(cityId).value
        if (places.any { it.id == place.id }) save(cityId, places.filter { it.id != place.id }) else add(cityId, place)
    }

    fun clear(cityId: String) = save(cityId, emptyList())

    private fun city(cityId: String) = cities.getOrPut(cityId) { MutableStateFlow(load(cityId)) }

    // Каждое место под своим ключом: на компьютере значение не может быть длиннее 8 КБ
    private fun key(cityId: String, index: Int) = "${name}_${cityId}_$index"

    private fun load(cityId: String): List<Place> = try {
        generateSequence(0) { it + 1 }
            .map { settings?.getStringOrNull(key(cityId, it)) }
            .takeWhile { it != null }
            .mapNotNull { json -> runCatching { format.decodeFromString<Place>(json!!) }.getOrNull() }
            .toList()
    } catch (_: Exception) {
        emptyList()
    }

    private fun save(cityId: String, places: List<Place>) {
        city(cityId).value = places
        try {
            places.forEachIndexed { index, place -> settings?.putString(key(cityId, index), format.encodeToString(place)) }
            // Хвост прежнего, более длинного списка
            var index = places.size
            while (settings?.hasKey(key(cityId, index)) == true) settings.remove(key(cityId, index++))
        } catch (_: Exception) {
        }
    }

    private companion object {
        val format = Json { ignoreUnknownKeys = true }
    }
}
