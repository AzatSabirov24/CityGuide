package com.ascoding.cityguide.osm

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.cio.CIO
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.ResponseException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.forms.submitForm
import io.ktor.http.HttpHeaders
import io.ktor.http.parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.SocketException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.slf4j.LoggerFactory

/** Ответ Overpass API. Нужны только элементы, остальные поля игнорируются. */
@Serializable
data class OverpassResponse(val elements: List<OsmElement>)

/**
 * Объект OSM. У точек (node) координаты в lat/lon,
 * у зданий и территорий (way, relation) — в center (запрос с `out center`).
 */
@Serializable
data class OsmElement(
    val type: String,
    val id: Long,
    val lat: Double? = null,
    val lon: Double? = null,
    val center: OsmCenter? = null,
    val tags: Map<String, String> = emptyMap(),
)

@Serializable
data class OsmCenter(val lat: Double, val lon: Double)

class OverpassClient(
    private val endpoint: String = DEFAULT_ENDPOINT,
) : AutoCloseable {

    private val client = HttpClient(CIO) {
        install(ContentNegotiation) {
            // Overpass отвечает с Content-Type application/json, лишние поля пропускаем
            json(Json { ignoreUnknownKeys = true })
        }
        install(HttpTimeout) {
            requestTimeoutMillis = 3.minutes.inWholeMilliseconds
        }
        defaultRequest {
            // Правила публичных инстансов Overpass просят указывать, кто делает запросы
            headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1")
        }
        expectSuccess = true
    }

    /**
     * Публичный Overpass часто перегружен и отвечает 429/502/504, бывают и обрывы связи.
     * Повторяем с экспоненциальной задержкой: 15 с, 30 с, 60 с.
     */
    suspend fun query(overpassQl: String): OverpassResponse {
        var delayBetweenAttempts = INITIAL_RETRY_DELAY
        repeat(MAX_ATTEMPTS - 1) { attempt ->
            try {
                return execute(overpassQl)
            } catch (e: Exception) {
                val reason = when {
                    e is ResponseException && e.response.status.value in RETRYABLE_STATUSES -> e.response.status
                    e is SocketException -> "нет соединения"
                    else -> throw e
                }
                log.warn(
                    "Overpass: {}, попытка {} из {}, повтор через {}",
                    reason, attempt + 1, MAX_ATTEMPTS, delayBetweenAttempts,
                )
                delay(delayBetweenAttempts)
                delayBetweenAttempts *= 2
            }
        }
        return execute(overpassQl)
    }

    private suspend fun execute(overpassQl: String): OverpassResponse =
        client.submitForm(endpoint, parameters { append("data", overpassQl) }).body()

    override fun close() = client.close()

    companion object {
        const val DEFAULT_ENDPOINT = "https://overpass-api.de/api/interpreter"

        private const val MAX_ATTEMPTS = 4
        private val INITIAL_RETRY_DELAY = 15.seconds
        private val RETRYABLE_STATUSES = setOf(429, 502, 503, 504)
        private val log = LoggerFactory.getLogger(OverpassClient::class.java)
    }
}
