package com.ascoding.cityguide.google

import com.ascoding.cityguide.model.Place
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.greater
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.upsert
import org.slf4j.LoggerFactory
import java.time.OffsetDateTime
import kotlin.math.cos
import kotlin.time.Duration.Companion.seconds

fun interface GooglePlaceFinder {
    /** ID места в Google для карточки с рейтингом и фото; null, если его там нет или узнать не удалось. */
    suspend fun findId(place: Place): String?
}

object GooglePlacesTable : Table("google_places") {
    val placeId = varchar("place_id", 64)
    val googleId = text("google_id").nullable()
    val checkedAt = timestampWithTimeZone("checked_at")
    override val primaryKey = PrimaryKey(placeId)
}

/** Каждое место ищем в Google один раз и запоминаем ответ: поиск с названием платный. */
class CachedGooglePlaceFinder(
    private val database: Database,
    private val monthlyLimit: Int = MONTHLY_LIMIT,
    private val search: suspend (Place) -> List<GooglePlace>,
) : GooglePlaceFinder {

    override suspend fun findId(place: Place): String? {
        val now = OffsetDateTime.now()
        val (known, spent) = suspendTransaction(database) {
            val known = GooglePlacesTable.selectAll()
                .where { (GooglePlacesTable.placeId eq place.id) and (GooglePlacesTable.checkedAt greater now.minusMonths(6)) }
                .firstOrNull()?.let { Known(it[GooglePlacesTable.googleId]) }
            known to GooglePlacesTable.selectAll().where { GooglePlacesTable.checkedAt greater now.minusDays(31) }.count()
        }
        if (known != null) return known.googleId
        if (spent >= monthlyLimit) {
            log.warn("Бесплатный лимит поиска в Google исчерпан, новые места без карточки")
            return null
        }
        val found = try {
            search(place).matching(place)?.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Не запоминаем: в следующий раз Google может ответить
            log.warn("Google не ответил: {}", e.toString())
            return null
        }
        suspendTransaction(database) {
            GooglePlacesTable.upsert {
                it[placeId] = place.id
                it[googleId] = found
                it[checkedAt] = now
            }
        }
        return found
    }

    private class Known(val googleId: String?)

    private companion object {
        val log = LoggerFactory.getLogger(CachedGooglePlaceFinder::class.java)

        /** Бесплатно 5000 запросов в месяц, дальше Google берёт деньги. */
        const val MONTHLY_LIMIT = 4500
    }
}

/** Places API (New), Text Search. */
class GooglePlacesClient(private val apiKey: String) {

    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 5.seconds.inWholeMilliseconds }
        expectSuccess = true
    }

    suspend fun search(place: Place): List<GooglePlace> {
        val dLat = MAX_METERS / 111_320.0
        val dLon = dLat / cos(Math.toRadians(place.lat))
        return client.post("https://places.googleapis.com/v1/places:searchText") {
            header("X-Goog-Api-Key", apiKey)
            // От списка полей зависит цена: с этими первые 5000 запросов в месяц бесплатны
            header("X-Goog-FieldMask", "places.id,places.displayName,places.location")
            contentType(ContentType.Application.Json)
            setBody(
                SearchRequest(
                    textQuery = place.name,
                    locationRestriction = Restriction(
                        Rectangle(
                            low = LatLng(place.lat - dLat, place.lon - dLon),
                            high = LatLng(place.lat + dLat, place.lon + dLon),
                        ),
                    ),
                ),
            )
        }.body<SearchResponse>().places
    }

    @Serializable
    private data class SearchRequest(val textQuery: String, val locationRestriction: Restriction)

    @Serializable
    private data class Restriction(val rectangle: Rectangle)

    @Serializable
    private data class Rectangle(val low: LatLng, val high: LatLng)

    @Serializable
    private data class SearchResponse(val places: List<GooglePlace> = emptyList())
}

@Serializable
data class GooglePlace(val id: String, val displayName: DisplayName, val location: LatLng)

@Serializable
data class DisplayName(val text: String)

@Serializable
data class LatLng(val latitude: Double, val longitude: Double)
