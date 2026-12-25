package com.ascoding.cityguide.feature.places.data

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlin.coroutines.cancellation.CancellationException

interface PlacesRepository {
    /**
     * [text] ищет по названию, виду места, кухне и адресу.
     * Если мест больше [LIMIT], вернутся не все: равномерная выборка по карте.
     */
    suspend fun getPlaces(
        cityId: String,
        categories: List<Category>?,
        text: String?,
        near: GeoCircle?,
        area: BoundingBox? = null,
    ): List<Place>

    /** ID места в Google для карточки с рейтингом и фото; null, если его там нет или сервер не ответил. */
    suspend fun findGoogleId(place: Place): String? = null

    /** Здание с адресом в точке карты; null, если узнать адрес не удалось. */
    suspend fun findBuilding(point: GeoPoint): Place? = null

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

    override suspend fun findGoogleId(place: Place): String? = try {
        client.get(ApiContract.GOOGLE_PLACE_PATH) { parameter(ApiContract.PARAM_ID, place.id) }
            .bodyAsText().ifEmpty { null }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Карточка — дополнение: без неё показываем свои данные
        null
    }

    override suspend fun findBuilding(point: GeoPoint): Place? = try {
        client.get(ApiContract.BUILDING_PATH) { parameter(ApiContract.PARAM_AT, point.toQueryValue()) }.body<Place>()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        // Маршрут можно построить и без адреса
        null
    }
}
