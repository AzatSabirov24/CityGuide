package com.ascoding.cityguide.cities

import com.ascoding.cityguide.api.ApiContract
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get

/** GET /cities?query=алм — без query отдаются все города. */
fun Route.citiesRoutes(cities: CitiesRepository) {
    get(ApiContract.CITIES_PATH) {
        val query = call.request.queryParameters[ApiContract.PARAM_QUERY]
        call.respond(cities.getCities(query))
    }
}
