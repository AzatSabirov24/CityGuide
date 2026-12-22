package com.ascoding.cityguide.routes

import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Route
import com.ascoding.cityguide.model.TravelMode
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

interface RouteService {
    /** null, если дороги между точками нет. */
    suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route?
}

/**
 * Маршруты OSRM на данных OpenStreetMap: публичный сервер FOSSGIS, ключ не нужен.
 * Запрос идёт через наш сервер, чтобы соблюдать правила сервиса (User-Agent, не чаще раза
 * в секунду) и менять поставщика, не обновляя приложения.
 *
 * ponytail: одна очередь на всех подходит для разработки; для публичного запуска
 * нужен свой OSRM или платный сервис.
 */
class OsrmRouteService : RouteService {

    // Не CIO: он не может установить TLS-соединение с этим сервером
    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 15.seconds.inWholeMilliseconds }
        defaultRequest { headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1") }
    }

    private val mutex = Mutex()
    private var nextRequestAt = TimeSource.Monotonic.markNow()

    override suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route? {
        mutex.withLock {
            delay(-nextRequestAt.elapsedNow())
            nextRequestAt = TimeSource.Monotonic.markNow() + 1.seconds
        }
        // Способ передвижения задаёт routed-foot/routed-car, а driving в пути — часть формата OSRM
        val response: OsrmResponse = client.get(
            "https://routing.openstreetmap.de/routed-${mode.apiName}/route/v1/driving/" +
                "${from.lon},${from.lat};${to.lon},${to.lat}?overview=full&geometries=geojson",
        ).body()
        return response.toRoute()
    }
}

/** На ошибку OSRM отвечает тем же JSON, но с другим [code]. */
@Serializable
internal data class OsrmResponse(val code: String, val routes: List<OsrmRoute> = emptyList()) {
    fun toRoute(): Route? = when (code) {
        "Ok" -> routes.firstOrNull()?.let { route ->
            Route(
                distanceMeters = route.distance.roundToInt(),
                durationSeconds = route.duration.roundToInt(),
                points = route.geometry.coordinates.map { (lon, lat) -> GeoPoint(lat, lon) },
            )
        }
        "NoRoute", "NoSegment" -> null
        else -> error("OSRM: $code")
    }
}

@Serializable
internal data class OsrmRoute(val distance: Double, val duration: Double, val geometry: OsrmGeometry)

@Serializable
internal data class OsrmGeometry(val coordinates: List<List<Double>>)
