package com.ascoding.cityguide.feature.places.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter

interface PlacesRepository {
    /**
     * [text] ищет по названию, виду места и кухне.
     * Если мест больше [LIMIT], вернутся не все: равномерная выборка по карте.
     */
    suspend fun getPlaces(
        cityId: String,
        categories: List<Category>?,
        text: String?,
        near: GeoCircle?,
        area: BoundingBox? = null,
    ): List<Place>

    companion object {
        /** Больше на карте не разглядеть, а ответ и так около 400 КБ. */
        const val LIMIT = 2000
    }
}

/** Фабрика: реализация скрыта внутри модуля фичи, наружу виден только интерфейс. */
fun PlacesRepository(client: HttpClient): PlacesRepository = RemotePlacesRepository(client)

internal class RemotePlacesRepository(
    private val client: HttpClient,
) : PlacesRepository {
    override suspend fun getPlaces(
        cityId: String,
        categories: List<Category>?,
        text: String?,
        near: GeoCircle?,
        area: BoundingBox?,
    ): List<Place> =
        client.get(ApiContract.PLACES_PATH) {
            parameter(ApiContract.PARAM_CITY_ID, cityId)
            parameter(ApiContract.PARAM_LIMIT, PlacesRepository.LIMIT)
            categories?.let { parameter(ApiContract.PARAM_CATEGORY, it.joinToString(",", transform = Category::apiName)) }
            text?.let { parameter(ApiContract.PARAM_QUERY, it) }
            area?.let { parameter(ApiContract.PARAM_BBOX, it.toQueryValue()) }
            near?.let { parameter(ApiContract.PARAM_NEAR, it.toQueryValue()) }
        }.body()
}
