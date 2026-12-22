package com.ascoding.cityguide.routes

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.TravelMode
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respond
import io.ktor.server.routing.Route
import io.ktor.server.routing.get
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("RouteRoutes")

/** GET /route?from=lon,lat&to=lon,lat&mode=foot — все параметры обязательны. */
fun Route.routeRoutes(service: RouteService) {
    get(ApiContract.ROUTE_PATH) {
        val params = call.request.queryParameters
        val from = params[ApiContract.PARAM_FROM]?.let(GeoPoint::parseOrNull)
        val to = params[ApiContract.PARAM_TO]?.let(GeoPoint::parseOrNull)
        val mode = params[ApiContract.PARAM_MODE]?.let(TravelMode::fromApiName)
        if (from == null || to == null || mode == null) {
            return@get call.respond(HttpStatusCode.BadRequest, "Expected from=lon,lat, to=lon,lat and mode=foot|car")
        }
        if (from.distanceMetersTo(to) > ApiContract.MAX_ROUTE_METERS) {
            return@get call.respond(HttpStatusCode.BadRequest, "Points are too far apart")
        }

        val route = try {
            service.findRoute(from, to, mode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Без координат: в сообщении об ошибке может быть URL с местоположением пользователя
            log.warn("Сервис маршрутов недоступен: {}", e::class.simpleName)
            return@get call.respond(HttpStatusCode.BadGateway, "Routing service is unavailable")
        }
        if (route == null) call.respond(HttpStatusCode.NotFound, "No route") else call.respond(route)
    }
}
