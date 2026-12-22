package com.ascoding.cityguide

import com.ascoding.cityguide.core.network.createHttpClient
import com.ascoding.cityguide.feature.cities.data.CitiesRepository
import com.ascoding.cityguide.feature.places.data.PlacesRepository
import com.ascoding.cityguide.feature.places.data.RoutesRepository

/**
 * Ручной DI на первое время: одна точка, где собираются зависимости.
 * Позже заменится на Koin.
 */
internal object AppContainer {
    private val httpClient by lazy { createHttpClient() }

    val citiesRepository: CitiesRepository by lazy { CitiesRepository(httpClient) }
    val placesRepository: PlacesRepository by lazy { PlacesRepository(httpClient) }
    val routesRepository: RoutesRepository by lazy { RoutesRepository(httpClient) }
}
