package com.ascoding.cityguide.places

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.cities.CitiesRepository
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/**
 * GET /places?cityId=almaty&category=cafe&bbox=minLon,minLat,maxLon,maxLat&limit=200
 * cityId обязателен, остальные параметры — нет.
 */
fun Route.placesRoutes(places: PlacesRepository, cities: CitiesRepository) {
    get(ApiContract.PLACES_PATH) {
        val params = call.request.queryParameters

        val cityId = params[ApiContract.PARAM_CITY_ID]
        if (cityId.isNullOrBlank()) {
            return@get call.respond(HttpStatusCode.BadRequest, "Parameter ${ApiContract.PARAM_CITY_ID} is required")
        }

        val rawCategory = params[ApiContract.PARAM_CATEGORY]
        val category = rawCategory?.let(Category::fromApiName)
        if (rawCategory != null && category == null) {
            return@get call.respond(HttpStatusCode.BadRequest, "Unknown category: $rawCategory")
        }

        val rawBbox = params[ApiContract.PARAM_BBOX]
        val bbox = rawBbox?.let(BoundingBox::parseOrNull)
        if (rawBbox != null && bbox == null) {
            return@get call.respond(HttpStatusCode.BadRequest, "Invalid bbox, expected minLon,minLat,maxLon,maxLat")
        }

        val rawLimit = params[ApiContract.PARAM_LIMIT]
        val limit = rawLimit?.toIntOrNull()
        if (rawLimit != null && (limit == null || limit !in 1..ApiContract.MAX_PLACES_LIMIT)) {
            return@get call.respond(HttpStatusCode.BadRequest, "limit must be in 1..${ApiContract.MAX_PLACES_LIMIT}")
        }

        if (!cities.exists(cityId)) {
            return@get call.respond(HttpStatusCode.NotFound, "Unknown city: $cityId")
        }

        val query = PlacesQuery(
            cityId = cityId,
            category = category,
            bbox = bbox,
            limit = limit ?: ApiContract.DEFAULT_PLACES_LIMIT,
        )
        call.respond(places.getPlaces(query))
    }
}
