package com.ascoding.cityguide

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.cities.CitiesRepository
import com.ascoding.cityguide.cities.PostgresCitiesRepository
import com.ascoding.cityguide.cities.citiesRoutes
import com.ascoding.cityguide.db.DatabaseConfig
import com.ascoding.cityguide.db.DatabaseFactory
import com.ascoding.cityguide.places.PlacesRepository
import com.ascoding.cityguide.places.PostgresPlacesRepository
import com.ascoding.cityguide.places.placesRoutes
import com.ascoding.cityguide.routes.OsrmRouteService
import com.ascoding.cityguide.routes.RouteService
import com.ascoding.cityguide.routes.routeRoutes
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing

fun main() {
    val database = DatabaseFactory.connect(DatabaseConfig.fromEnv())
    val placesRepository = PostgresPlacesRepository(database)
    val citiesRepository = PostgresCitiesRepository(database)

    embeddedServer(Netty, port = ApiContract.SERVER_PORT, host = "0.0.0.0") {
        module(placesRepository, citiesRepository, OsrmRouteService())
    }.start(wait = true)
}

/**
 * Зависимости передаются параметрами, а не создаются внутри:
 * в тестах сюда подставляется фейковый репозиторий без базы.
 */
fun Application.module(
    placesRepository: PlacesRepository,
    citiesRepository: CitiesRepository,
    routeService: RouteService,
) {
    install(ContentNegotiation) {
        // Подробности есть не у всех мест: пустые поля не отправляем
        json(Json { explicitNulls = false })
    }
    // Веб-клиент открывается с другого порта (dev-сервер webpack),
    // поэтому браузеру нужен CORS. Для разработки разрешаем любой origin.
    install(CORS) {
        anyHost()
    }

    routing {
        get("/") {
            call.respondText("CityGuide API")
        }
        citiesRoutes(citiesRepository)
        placesRoutes(placesRepository, citiesRepository)
        routeRoutes(routeService)
    }
}
