package com.ascoding.cityguide.cities

import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.City
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.PI
import kotlin.math.cos
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Город из OpenStreetMap со всем, что нужно для импорта. */
data class FoundCity(
    /** [City.id] — объект OSM: R71525 или N1882099475. */
    val city: City,
    val nameEn: String,
    val nameLocal: String,
    val area: BoundingBox,
)

interface CityFinder {
    suspend fun search(query: String): List<FoundCity>

    /** null, если такого города нет. */
    suspend fun find(id: String): FoundCity?
}

/**
 * Поиск городов всего мира в Nominatim, публичном сервисе OpenStreetMap.
 * Его правила: не чаще раза в секунду и никаких подсказок при наборе текста,
 * поэтому клиент ищет только по кнопке.
 *
 * ponytail: одна очередь на всех подходит для разработки; для публичного запуска нужен свой Nominatim.
 */
class NominatimCityFinder : CityFinder {

    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 15.seconds.inWholeMilliseconds }
        defaultRequest { headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1") }
        expectSuccess = true
    }

    private val mutex = Mutex()
    private var nextRequestAt = TimeSource.Monotonic.markNow()

    override suspend fun search(query: String): List<FoundCity> =
        request("search", "q" to query, "featureType" to "city", "limit" to "10")

    override suspend fun find(id: String): FoundCity? = request("lookup", "osm_ids" to id).firstOrNull()

    private suspend fun request(path: String, vararg params: Pair<String, String>): List<FoundCity> {
        mutex.withLock {
            delay(-nextRequestAt.elapsedNow())
            nextRequestAt = TimeSource.Monotonic.markNow() + 1.seconds
        }
        return client.get("https://nominatim.openstreetmap.org/$path") {
            params.forEach { (name, value) -> parameter(name, value) }
            parameter("format", "jsonv2")
            parameter("accept-language", "ru")
            parameter("namedetails", 1)
            parameter("addressdetails", 1)
        }.body<List<NominatimPlace>>().mapNotNull { it.toCity() }
    }
}

/** province и state — для городов-регионов вроде Токио. */
private val cityTypes = setOf("city", "town", "municipality", "province", "state", "village")

/** Токио в OSM — это префектура с островами за тысячу километров: берём только окрестности центра. */
private const val MAX_KM_FROM_CENTER = 25.0
private const val KM_IN_DEGREE = 111.32

@Serializable
internal data class NominatimPlace(
    @SerialName("osm_type") val osmType: String,
    @SerialName("osm_id") val osmId: Long,
    val category: String,
    val addresstype: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    /** Юг, север, запад, восток. */
    val boundingbox: List<Double>,
    val namedetails: Map<String, String>? = null,
    val address: Map<String, String> = emptyMap(),
) {
    /** null для районов и всего, что не населённый пункт. */
    fun toCity(): FoundCity? {
        val country = address["country"]
        if (category !in setOf("place", "boundary") || addresstype !in cityTypes) return null
        if (name.isBlank() || country == null || boundingbox.size != 4) return null

        // Область отличает Лондон в Онтарио от столицы
        val region = address["state"]?.takeIf { it != name }
        val (south, north, west, east) = boundingbox
        val latMargin = MAX_KM_FROM_CENTER / KM_IN_DEGREE
        val lonMargin = latMargin / cos(lat * PI / 180)
        return FoundCity(
            city = City(
                id = "${osmType.first().uppercase()}$osmId",
                name = name,
                country = listOfNotNull(region, country).joinToString(", "),
                lat = lat,
                lon = lon,
                available = false,
            ),
            nameEn = namedetails?.get("name:en") ?: name,
            nameLocal = namedetails?.get("name") ?: name,
            area = BoundingBox(
                minLon = maxOf(west, lon - lonMargin, -180.0),
                minLat = maxOf(south, lat - latMargin),
                maxLon = minOf(east, lon + lonMargin, 180.0),
                maxLat = minOf(north, lat + latMargin),
            ),
        )
    }
}
