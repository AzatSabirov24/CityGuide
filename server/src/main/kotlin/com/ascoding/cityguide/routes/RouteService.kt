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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.slf4j.LoggerFactory
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

interface RouteService {
    /** null, если дороги между точками нет. */
    suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route?
}

/**
 * Маршруты OSRM на данных OpenStreetMap.
 *
 * Пешком — свой OSRM из docker-compose: он переходит дороги по переходам (routing/foot-crossings.lua).
 * На машине, вне его карты и когда он не запущен — публичный сервер FOSSGIS, ключ не нужен.
 * Запрос идёт через наш сервер, чтобы соблюдать правила сервиса (User-Agent, не чаще раза
 * в секунду) и менять поставщика, не обновляя приложения.
 *
 * ponytail: одна очередь на всех подходит для разработки; для публичного запуска
 * и машине нужен свой OSRM или платный сервис.
 */
class OsrmRouteService(
    private val ownFootUrl: String = System.getenv("ROUTING_URL") ?: "http://localhost:5001",
) : RouteService {

    // Не CIO: он не может установить TLS-соединение с этим сервером
    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 15.seconds.inWholeMilliseconds }
        defaultRequest { headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1") }
    }

    private val mutex = Mutex()
    private var nextRequestAt = TimeSource.Monotonic.markNow()

    override suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route? {
        if (mode == TravelMode.FOOT) findOwnRoute(from, to)?.let { return it }
        mutex.withLock {
            delay(-nextRequestAt.elapsedNow())
            nextRequestAt = TimeSource.Monotonic.markNow() + 1.seconds
        }
        return request("https://routing.openstreetmap.de/routed-${mode.apiName}", from, to).toRoute()
    }

    /** null, если этих мест нет на нашей карте или свой OSRM недоступен. */
    private suspend fun findOwnRoute(from: GeoPoint, to: GeoPoint): Route? = try {
        withTimeoutOrNull(OWN_TIMEOUT) { request(ownFootUrl, from, to) }?.takeIf { it.isOnMap }?.toRoute()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("Свой сервер маршрутов недоступен, переходы через дорогу не проверяются: {}", e.toString())
        null
    }

    /** Способ передвижения задаёт сервер, а driving в пути — часть формата OSRM. */
    private suspend fun request(baseUrl: String, from: GeoPoint, to: GeoPoint): OsrmResponse = client.get(
        "$baseUrl/route/v1/driving/${from.lon},${from.lat};${to.lon},${to.lat}?overview=full&geometries=geojson",
    ).body()

    private companion object {
        val log = LoggerFactory.getLogger(OsrmRouteService::class.java)
        val OWN_TIMEOUT = 3.seconds
    }
}

/** На ошибку OSRM отвечает тем же JSON, но с другим [code]. */
@Serializable
internal data class OsrmResponse(
    val code: String,
    val routes: List<OsrmRoute> = emptyList(),
    val waypoints: List<OsrmWaypoint> = emptyList(),
) {
    /** Точку вне своей карты OSRM молча переносит на ближайшую дорогу, хоть за тысячу километров. */
    val isOnMap: Boolean get() = waypoints.all { it.distance <= MAX_METERS_TO_ROAD }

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

/** [distance] — метры от запрошенной точки до дороги, к которой её привязали. */
@Serializable
internal data class OsrmWaypoint(val distance: Double)

private const val MAX_METERS_TO_ROAD = 500
