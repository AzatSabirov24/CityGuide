package com.ascoding.cityguide.places

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.Category
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

fun Route.placesRoutes(repository: PlacesRepository) {
    // GET /places?category=cafe — без параметра отдаются все места
    get(ApiContract.PLACES_PATH) {
        val rawCategory = call.request.queryParameters[ApiContract.PARAM_CATEGORY]
        val category = rawCategory?.let(Category::fromApiName)

        if (rawCategory != null && category == null) {
            call.respond(HttpStatusCode.BadRequest, "Unknown category: $rawCategory")
            return@get
        }

        call.respond(repository.getPlaces(category))
    }
}
