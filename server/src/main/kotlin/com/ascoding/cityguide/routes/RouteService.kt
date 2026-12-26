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
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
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
 * Маршруты по данным OpenStreetMap.
 *
 * Пешком — Valhalla: он ведёт по тротуарам, переходам и пешеходным дорожкам. Сначала свой из
 * docker-compose (карта одного города, routing/build.sh), вне его карты и когда он не запущен — публичный
 * сервер FOSSGIS. На машине — публичный OSRM того же FOSSGIS. Ключи не нужны.
 * Запрос идёт через наш сервер, чтобы соблюдать правила публичных сервисов (User-Agent, не чаще раза
 * в секунду) и менять поставщика, не обновляя приложения.
 *
 * ponytail: одна очередь на всех подходит для разработки; для публичного запуска
 * нужны свои серверы на все города или платный сервис.
 */
class OsmRouteService(
    private val ownFootUrl: String = System.getenv("ROUTING_URL") ?: "http://localhost:5001",
) : RouteService {

    // Не CIO: он не может установить TLS-соединение с серверами FOSSGIS
    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 15.seconds.inWholeMilliseconds }
        defaultRequest { headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1") }
    }

    private val mutex = Mutex()
    private var nextRequestAt = TimeSource.Monotonic.markNow()

    override suspend fun findRoute(from: GeoPoint, to: GeoPoint, mode: TravelMode): Route? = when (mode) {
        TravelMode.FOOT -> findOwnFootRoute(from, to) ?: publicService {
            requestValhalla("https://valhalla1.openstreetmap.de", from, to).toRoute()
        }
        TravelMode.CAR -> publicService {
            requestOsrm("https://routing.openstreetmap.de/routed-car", from, to).toRoute()
        }
    }

    /** Публичные серверы просят не чаще запроса в секунду. */
    private suspend fun <T> publicService(request: suspend () -> T): T {
        mutex.withLock {
            delay(-nextRequestAt.elapsedNow())
            nextRequestAt = TimeSource.Monotonic.markNow() + 1.seconds
        }
        return request()
    }

    /** null, если этих мест нет на нашей карте или свой Valhalla недоступен: тогда спросим публичный. */
    private suspend fun findOwnFootRoute(from: GeoPoint, to: GeoPoint): Route? = try {
        withTimeoutOrNull(OWN_TIMEOUT) { requestValhalla(ownFootUrl, from, to) }?.toRoute()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        log.warn("Свой сервер маршрутов недоступен, берём публичный: {}", e.toString())
        null
    }

    /** На ошибки Valhalla отвечает кодом 400 и JSON с [ValhallaResponse.errorCode]. */
    private suspend fun requestValhalla(baseUrl: String, from: GeoPoint, to: GeoPoint): ValhallaResponse =
        client.post("$baseUrl/route") {
            contentType(ContentType.Application.Json)
            setBody(ValhallaRequest.pedestrian(from, to))
        }.body()

    /** Способ передвижения задаёт сервер, а driving в пути — часть формата OSRM. */
    private suspend fun requestOsrm(baseUrl: String, from: GeoPoint, to: GeoPoint): OsrmResponse = client.get(
        "$baseUrl/route/v1/driving/${from.lon},${from.lat};${to.lon},${to.lat}?overview=full&geometries=geojson",
    ).body()

    private companion object {
        val log = LoggerFactory.getLogger(OsmRouteService::class.java)
        val OWN_TIMEOUT = 3.seconds
    }
}

/** На ошибку OSRM отвечает тем же JSON, но с другим [code]. */
@Serializable
internal data class OsrmResponse(
    val code: String,
    val routes: List<OsrmRoute> = emptyList(),
) {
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
