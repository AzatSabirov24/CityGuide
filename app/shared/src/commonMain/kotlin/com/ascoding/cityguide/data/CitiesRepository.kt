package com.ascoding.cityguide.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.City
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

interface CitiesRepository {
    /** Все города, если [query] пустой, иначе найденные по названию. */
    suspend fun searchCities(query: String): List<City>
}

internal class RemoteCitiesRepository(
    private val client: HttpClient,
) : CitiesRepository {
    override suspend fun searchCities(query: String): List<City> =
        client.get(ApiContract.CITIES_PATH) {
            if (query.isNotBlank()) parameter(ApiContract.PARAM_QUERY, query.trim())
        }.body()
}
