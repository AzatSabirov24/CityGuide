package com.ascoding.cityguide

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.places.InMemoryPlacesRepository
import com.ascoding.cityguide.places.PlacesRepository
import com.ascoding.cityguide.places.placesRoutes
import io.ktor.serialization.kotlinx.json.json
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
    embeddedServer(Netty, port = ApiContract.SERVER_PORT, host = "0.0.0.0", module = Application::module)
        .start(wait = true)
}

fun Application.module(
    placesRepository: PlacesRepository = InMemoryPlacesRepository(),
) {
    install(ContentNegotiation) {
        json()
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
        placesRoutes(placesRepository)
    }
}
