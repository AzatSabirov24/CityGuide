package com.ascoding.cityguide.cities

import com.ascoding.cityguide.model.GeoPoint
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Nominatim, публичный сервис поиска OpenStreetMap. Его правила: не чаще раза в секунду
 * и никаких подсказок при наборе текста, поэтому клиент ищет только по кнопке,
 * а поиск городов и адресов делит один экземпляр.
 *
 * ponytail: одна очередь на всех подходит для разработки; для публичного запуска нужен свой Nominatim.
 */
class NominatimClient {

    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 15.seconds.inWholeMilliseconds }
        defaultRequest { headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1") }
        expectSuccess = true
    }

    private val mutex = Mutex()
    private var nextRequestAt = TimeSource.Monotonic.markNow()

    internal suspend fun request(path: String, vararg params: Pair<String, String>): List<NominatimPlace> =
        send(path, *params).body()

    /** Ближайший к точке дом, а если домов рядом нет — улица или район. */
    internal suspend fun reverse(point: GeoPoint): NominatimPlace =
        send("reverse", "lat" to "${point.lat}", "lon" to "${point.lon}", "layer" to "address").body()

    private suspend fun send(path: String, vararg params: Pair<String, String>): HttpResponse {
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
        }
    }
}
