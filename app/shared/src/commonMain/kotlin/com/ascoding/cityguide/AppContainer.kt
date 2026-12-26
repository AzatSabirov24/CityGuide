package com.ascoding.cityguide

import com.ascoding.cityguide.core.network.createHttpClient
import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.feature.places.data.ChipSettings
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.RoutesRepository
import com.ascoding.cityguide.feature.places.data.SavedPlaces
import com.ascoding.cityguide.feature.translator.data.TranslatorRepository
import com.russhwolf.settings.Settings

/**
 * Ручной DI на первое время: одна точка, где собираются зависимости.
 * Позже заменится на Koin.
 */
internal object AppContainer {
    private val httpClient by lazy { createHttpClient() }

    val citiesRepository: CitiesRepository by lazy { CitiesRepository(httpClient) }
    val placesRepository: PlacesRepository by lazy { PlacesRepository(httpClient) }
    val routesRepository: RoutesRepository by lazy { RoutesRepository(httpClient) }
    val translatorRepository: TranslatorRepository by lazy { TranslatorRepository(httpClient) }

    private val settings by lazy { runCatching { Settings() }.getOrNull() }
    val favorites by lazy { SavedPlaces("favorites", settings) }
    val recentPlaces by lazy { SavedPlaces("recent", settings, limit = 10) }
    val chipSettings by lazy { ChipSettings(settings) }
}
