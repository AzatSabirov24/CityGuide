package com.ascoding.cityguide.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

interface PlacesRepository {
    suspend fun getPlaces(cityId: String, category: Category?): List<Place>
}

internal class RemotePlacesRepository(
    private val client: HttpClient,
) : PlacesRepository {
    override suspend fun getPlaces(cityId: String, category: Category?): List<Place> =
        client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, cityId)
            category?.let { parameter(ApiContract.PARAM_CATEGORY, it.apiName) }
        }.body()
}
