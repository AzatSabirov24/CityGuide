package com.ascoding.cityguide

import com.ascoding.cityguide.model.City
import com.russhwolf.settings.Settings
import kotlinx.serialization.json.Json

/** Последний выбранный город: с него открывается приложение. */
internal object LastCity {
    private const val KEY = "last_city"

    // Хранилище может быть недоступно, например в приватном окне браузера: тогда просто не запоминаем
    fun load(): City = cityFromJson(runCatching { Settings().getStringOrNull(KEY) }.getOrNull())

    fun save(city: City) {
        try {
            Settings().putString(KEY, Json.encodeToString(city))
        } catch (_: Exception) {
        }
    }
}

/** Город для первого запуска; данные те же, что на сервере. */
internal val DefaultCity = City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897)

internal fun cityFromJson(json: String?): City =
    json?.let { runCatching { Json.decodeFromString<City>(it) }.getOrNull() } ?: DefaultCity
