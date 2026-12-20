package com.ascoding.cityguide

import com.ascoding.cityguide.data.CitiesRepository
import com.ascoding.cityguide.data.PlacesRepository
import com.ascoding.cityguide.data.RemoteCitiesRepository
import com.ascoding.cityguide.data.RemotePlacesRepository
import com.ascoding.cityguide.data.createHttpClient

/**
 * Ручной DI на первое время: одна точка, где собираются зависимости.
 * Позже заменится на Koin.
 */
internal object AppContainer {
    private val httpClient by lazy { createHttpClient() }

    val placesRepository: PlacesRepository by lazy { RemotePlacesRepository(httpClient) }
    val citiesRepository: CitiesRepository by lazy { RemoteCitiesRepository(httpClient) }
}
