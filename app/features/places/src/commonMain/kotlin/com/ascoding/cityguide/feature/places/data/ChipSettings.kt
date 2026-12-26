package com.ascoding.cityguide.feature.places.data

import com.ascoding.cityguide.feature.places.PlaceFilter
import com.russhwolf.settings.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Какие чипсы показывать на карте; хранится на устройстве, общее для всех городов.
 * [settings] — null, если хранилище недоступно: тогда помним до закрытия.
 */
class ChipSettings(private val settings: Settings?) {

    private val _chips = MutableStateFlow(load())

    /** Всегда хотя бы один, в порядке [PlaceFilter]. */
    val chips: StateFlow<List<PlaceFilter>> = _chips.asStateFlow()

    /** Последний оставшийся чипс не убираем: карте нужно что-то показывать. */
    fun toggle(filter: PlaceFilter) {
        val current = _chips.value
        val changed = if (filter in current) current - filter else current + filter
        if (changed.isNotEmpty()) save(changed.sorted())
    }

    fun reset() = save(DEFAULT)

    private fun load(): List<PlaceFilter> {
        val names = runCatching { settings?.getStringOrNull(KEY) }.getOrNull()?.split(',') ?: return DEFAULT
        return PlaceFilter.entries.filter { it.group != null && it.name in names }.ifEmpty { DEFAULT }
    }

    private fun save(chips: List<PlaceFilter>) {
        _chips.value = chips
        try {
            settings?.putString(KEY, chips.joinToString(",") { it.name })
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val KEY = "map_chips"

        val DEFAULT = listOf(
            PlaceFilter.EAT, PlaceFilter.BAR, PlaceFilter.SIGHT, PlaceFilter.SHOP,
            PlaceFilter.MONEY, PlaceFilter.PHARMACY, PlaceFilter.MASSAGE,
        )
    }
}
