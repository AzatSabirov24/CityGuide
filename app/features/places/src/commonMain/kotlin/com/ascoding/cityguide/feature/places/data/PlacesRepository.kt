package com.ascoding.cityguide.feature.places.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

interface PlacesRepository {
    /** [text] ищет по названию, виду места и кухне. */
    suspend fun getPlaces(cityId: String, category: Category?, text: String?, near: GeoCircle?): List<Place>
}

/** Фабрика: реализация скрыта внутри модуля фичи, наружу виден только интерфейс. */
fun PlacesRepository(client: HttpClient): PlacesRepository = RemotePlacesRepository(client)

internal class RemotePlacesRepository(
    private val client: HttpClient,
) : PlacesRepository {
    override suspend fun getPlaces(cityId: String, category: Category?, text: String?, near: GeoCircle?): List<Place> =
        client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, cityId)
            parameter(ApiContract.PARAM_LIMIT, ApiContract.MAX_PLACES_LIMIT)
            category?.let { parameter(ApiContract.PARAM_CATEGORY, it.apiName) }
            text?.let { parameter(ApiContract.PARAM_QUERY, it) }
            near?.let { parameter(ApiContract.PARAM_NEAR, it.toQueryValue()) }
        }.body()
}
