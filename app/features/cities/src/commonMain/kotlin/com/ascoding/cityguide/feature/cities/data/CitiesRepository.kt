package com.ascoding.cityguide.feature.cities.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.City
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.http.HttpStatusCode

interface CitiesRepository {
    /** Все города, если [query] пустой, иначе найденные по названию. */
    suspend fun searchCities(query: String): List<City>

    /** Города всего мира. Только по кнопке: сервис OpenStreetMap не разрешает подсказки при наборе. */
    suspend fun searchWorld(query: String): List<City>

    /** Просит сервер загрузить город; null — ещё загружается, запрос нужно повторить. */
    suspend fun download(cityId: String): City?
}

/** Фабрика: реализация скрыта внутри модуля фичи, наружу виден только интерфейс. */
fun CitiesRepository(client: HttpClient): CitiesRepository = RemoteCitiesRepository(client)

internal class RemoteCitiesRepository(
    private val client: HttpClient,
) : CitiesRepository {
    override suspend fun searchCities(query: String): List<City> =
        client.get(ApiContract.CITIES_PATH) {
            if (query.isNotBlank()) parameter(ApiContract.PARAM_QUERY, query.trim())
        }.body()

    override suspend fun searchWorld(query: String): List<City> =
        client.get(ApiContract.CITY_SEARCH_PATH) { parameter(ApiContract.PARAM_QUERY, query.trim()) }.body()

    override suspend fun download(cityId: String): City? {
        val response = client.post(ApiContract.cityPath(cityId))
        return if (response.status == HttpStatusCode.Accepted) null else response.body()
    }
}
