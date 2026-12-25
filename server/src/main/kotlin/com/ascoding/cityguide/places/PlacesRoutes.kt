package com.ascoding.cityguide.places

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.cities.CitiesRepository
import com.ascoding.cityguide.google.GooglePlaceFinder
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import org.slf4j.LoggerFactory
import kotlin.time.Duration.Companion.seconds

private val log = LoggerFactory.getLogger("PlacesRoutes")

/** Места из базы уже готовы: дольше ждать адреса не стоит. */
private val ADDRESS_TIMEOUT = 7.seconds

/**
 * GET /places?cityId=almaty&category=cafe&query=больница&bbox=minLon,minLat,maxLon,maxLat&near=lon,lat,radiusMeters&limit=200
 * cityId обязателен, остальные параметры — нет. По query ищем ещё и адреса, если это не вид места.
 */
fun Route.placesRoutes(places: PlacesRepository, cities: CitiesRepository, addresses: AddressFinder, google: GooglePlaceFinder) {
    get(ApiContract.GOOGLE_PLACE_PATH) {
        val id = call.request.queryParameters[ApiContract.PARAM_ID]
            ?: return@get call.respond(HttpStatusCode.BadRequest, "Parameter ${ApiContract.PARAM_ID} is required")
        // Ищем только места из своей базы: иначе через нас могли бы бесплатно искать что угодно
        when (val googleId = places.findPlace(id)?.let { google.findId(it) }) {
            null -> call.respond(HttpStatusCode.NoContent)
            else -> call.respondText(googleId)
        }
    }

    get(ApiContract.BUILDING_PATH) {
        val point = call.request.queryParameters[ApiContract.PARAM_AT]?.let(GeoPoint::parseOrNull)
            ?: return@get call.respond(HttpStatusCode.BadRequest, "Invalid ${ApiContract.PARAM_AT}, expected lon,lat")
        when (val building = addressesOrNull { addresses.findBuilding(point) }) {
            null -> call.respond(HttpStatusCode.BadGateway, "Address search is unavailable")
            else -> call.respond(building)
        }
    }

    get(ApiContract.PLACES_PATH) {
        val params = call.request.queryParameters

        val cityId = params[ApiContract.PARAM_CITY_ID]
        if (cityId.isNullOrBlank()) {
            return@get call.respond(HttpStatusCode.BadRequest, "Parameter ${ApiContract.PARAM_CITY_ID} is required")
        }

        val rawCategory = params[ApiContract.PARAM_CATEGORY]
        val categories = rawCategory?.split(',')?.map(Category::fromApiName)
        if (categories != null && null in categories) {
            return@get call.respond(HttpStatusCode.BadRequest, "Unknown category: $rawCategory")
        }

        val text = params[ApiContract.PARAM_QUERY]?.trim()?.takeIf(String::isNotEmpty)
        if (text != null && text.length > ApiContract.MAX_QUERY_LENGTH) {
            return@get call.respond(HttpStatusCode.BadRequest, "query is longer than ${ApiContract.MAX_QUERY_LENGTH}")
        }

        val rawBbox = params[ApiContract.PARAM_BBOX]
        val bbox = rawBbox?.let(BoundingBox::parseOrNull)
        if (rawBbox != null && bbox == null) {
            return@get call.respond(HttpStatusCode.BadRequest, "Invalid bbox, expected minLon,minLat,maxLon,maxLat")
        }

        val rawNear = params[ApiContract.PARAM_NEAR]
        val near = rawNear?.let(GeoCircle::parseOrNull)
        if (rawNear != null && near == null) {
            return@get call.respond(HttpStatusCode.BadRequest, "Invalid near, expected lon,lat,radiusMeters")
        }

        val rawLimit = params[ApiContract.PARAM_LIMIT]
        val limit = rawLimit?.toIntOrNull()
        if (rawLimit != null && (limit == null || limit !in 1..ApiContract.MAX_PLACES_LIMIT)) {
            return@get call.respond(HttpStatusCode.BadRequest, "limit must be in 1..${ApiContract.MAX_PLACES_LIMIT}")
        }

        val area = cities.findArea(cityId)
            ?: return@get call.respond(HttpStatusCode.NotFound, "Unknown city: $cityId")

        val query = PlacesQuery(
            cityId = cityId,
            categories = categories?.filterNotNull(),
            text = text,
            bbox = bbox,
            near = near,
            limit = limit ?: ApiContract.DEFAULT_PLACES_LIMIT,
        )
        val found = places.getPlaces(query)
        // С bbox клиент догружает карту по кускам: адреса он уже получил первым запросом
        if (text == null || categories != null || bbox != null || isPlaceType(text)) return@get call.respond(found)

        val foundAddresses = addressesOrNull { addresses.search(text, area, withOrganizations = found.isEmpty()) }
            ?.filter { address -> found.none { it.id == address.id } }
            ?.filter { near == null || near.center.distanceMetersTo(GeoPoint(it.lat, it.lon)) <= near.radiusMeters }
        when {
            foundAddresses != null -> {
                // Номер дома в запросе — ищут именно адрес
                val all = if (text.any(Char::isDigit)) foundAddresses + found else found + foundAddresses
                call.respond(all.take(query.limit))
            }
            found.isEmpty() -> call.respond(HttpStatusCode.BadGateway, "Address search is unavailable")
            else -> call.respond(found)
        }
    }
}

/** null, если сервис адресов не ответил: места из базы показываем и без него. */
private suspend fun <T : Any> addressesOrNull(request: suspend () -> T): T? =
    try {
        withTimeoutOrNull(ADDRESS_TIMEOUT) { request() }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("Поиск адресов недоступен", e)
        null
    }
