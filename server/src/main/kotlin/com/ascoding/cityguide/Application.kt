package com.ascoding.cityguide

import com.ascoding.cityguide.api.ApiContract
import com.ascoding.cityguide.cities.CitiesRepository
import com.ascoding.cityguide.cities.CityDownloads
import com.ascoding.cityguide.cities.CityFinder
import com.ascoding.cityguide.cities.NominatimCityFinder
import com.ascoding.cityguide.cities.NominatimClient
import com.ascoding.cityguide.cities.PostgresCitiesRepository
import com.ascoding.cityguide.cities.citiesRoutes
import com.ascoding.cityguide.db.DatabaseConfig
import com.ascoding.cityguide.db.DatabaseFactory
import com.ascoding.cityguide.google.CachedGooglePlaceFinder
import com.ascoding.cityguide.google.GooglePlaceFinder
import com.ascoding.cityguide.google.GooglePlacesClient
import com.ascoding.cityguide.google.GoogleTranslateClient
import com.ascoding.cityguide.google.LimitedTranslator
import com.ascoding.cityguide.google.Translator
import com.ascoding.cityguide.google.translateRoutes
import com.ascoding.cityguide.osm.CityImporter
import com.ascoding.cityguide.places.AddressFinder
import com.ascoding.cityguide.places.NominatimAddressFinder
import com.ascoding.cityguide.places.PlacesRepository
import com.ascoding.cityguide.places.PostgresPlacesRepository
import com.ascoding.cityguide.places.placesRoutes
import com.ascoding.cityguide.routes.OsrmRouteService
import com.ascoding.cityguide.routes.RouteService
import com.ascoding.cityguide.routes.routeRoutes
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

    val nominatim = NominatimClient()
    val cityFinder = NominatimCityFinder(nominatim)
    val addressFinder = NominatimAddressFinder(nominatim)
    val importer = CityImporter(citiesRepository, placesRepository)
    // Импорт не должен прерываться, когда клиент закрыл приложение, или падать из-за соседнего
    val downloads = CityDownloads(CoroutineScope(SupervisorJob() + Dispatchers.IO)) { importer.add(it, cityFinder) }

    // Без ключа сервер работает, просто у мест нет карточек Google
    val google = System.getenv("GOOGLE_PLACES_KEY")?.takeIf(String::isNotBlank)
        ?.let { key -> CachedGooglePlaceFinder(database, search = GooglePlacesClient(key)::search) }
        ?: GooglePlaceFinder { null }

    // Отдельный ключ: GOOGLE_PLACES_KEY лежит внутри APK, и с ним любой переводил бы за наш счёт
    val translator = System.getenv("GOOGLE_TRANSLATE_KEY")?.takeIf(String::isNotBlank)
        ?.let { key -> LimitedTranslator(database, translator = GoogleTranslateClient(key)) }
        ?: Translator { _, _, _ -> null }

    embeddedServer(Netty, port = ApiContract.SERVER_PORT, host = "0.0.0.0") {
        module(placesRepository, citiesRepository, OsrmRouteService(), cityFinder, addressFinder, downloads, google, translator)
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
    cityFinder: CityFinder,
    addressFinder: AddressFinder,
    downloads: CityDownloads,
    google: GooglePlaceFinder,
    translator: Translator,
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
        citiesRoutes(citiesRepository, cityFinder, downloads)
        placesRoutes(placesRepository, citiesRepository, addressFinder, google)
        routeRoutes(routeService)
        translateRoutes(translator)
    }
}
