package com.ascoding.cityguide.cities

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoPoint
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("CitiesRoutes")
private val osmIdRegex = Regex("[NWR][0-9]{1,15}")

/** Один и тот же город в OSM бывает и точкой, и границей. */
private const val SAME_CITY_METERS = 10_000

/**
 * GET /cities?query=алм — без query отдаются все загруженные города.
 * GET /cities/search?query=стамбул — города всего мира.
 * POST /cities/{id} — загрузить найденный город.
 */
fun Route.citiesRoutes(cities: CitiesRepository, finder: CityFinder, downloads: CityDownloads) {
    get(ApiContract.CITIES_PATH) {
        val query = call.request.queryParameters[ApiContract.PARAM_QUERY]
        call.respond(cities.getCities(query))
    }

    get(ApiContract.CITY_SEARCH_PATH) {
        val query = call.request.queryParameters[ApiContract.PARAM_QUERY]?.trim().orEmpty()
        if (query.isEmpty() || query.length > ApiContract.MAX_QUERY_LENGTH) {
            return@get call.respond(HttpStatusCode.BadRequest, "query must be 1..${ApiContract.MAX_QUERY_LENGTH} characters")
        }
        call.respondOrBadGateway {
            val known = cities.getCities()
            // Загруженный город отдаём как есть, а из нескольких объектов одного города — первый
            val found = finder.search(query).map { it.city }
                .map { city -> known.firstOrNull { it.isSameAs(city) } ?: city }
                .fold(emptyList<City>()) { list, city -> if (list.any { it.isSameAs(city) }) list else list + city }
            respond(found)
        }
    }

    post(ApiContract.cityPath("{id}")) {
        val id = call.parameters["id"].orEmpty()
        cities.findImported(id)?.let { return@post call.respond(it) }
        if (!osmIdRegex.matches(id)) return@post call.respond(HttpStatusCode.BadRequest, "Invalid city id")
        call.respondOrBadGateway {
            when (val status = downloads.download(id)) {
                is CityDownloads.Status.Ready -> respond(status.city)
                CityDownloads.Status.InProgress -> respond(HttpStatusCode.Accepted, "In progress")
                CityDownloads.Status.NotFound -> respond(HttpStatusCode.NotFound, "Unknown city: $id")
                CityDownloads.Status.Busy -> respond(HttpStatusCode.ServiceUnavailable, "Too many downloads")
            }
        }
    }
}

private fun City.isSameAs(other: City) =
    GeoPoint(lat, lon).distanceMetersTo(GeoPoint(other.lat, other.lon)) < SAME_CITY_METERS

/** Поиск и импорт зависят от чужих серверов: их сбой — не ошибка клиента и не наша. */
private suspend fun ApplicationCall.respondOrBadGateway(block: suspend ApplicationCall.() -> Unit) {
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("Источник данных о городах недоступен", e)
        respond(HttpStatusCode.BadGateway, "City data source is unavailable")
    }
}
