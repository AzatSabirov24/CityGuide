package com.ascoding.cityguide.osm

import com.ascoding.cityguide.model.Photo
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.java.Java
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.forms.submitForm
import io.ktor.http.HttpHeaders
import io.ktor.http.parameters
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Свободные фото из Wikimedia Commons по тегам OSM wikimedia_commons и wikidata.
 * Тег image не берём: там ссылки на чужие сайты, фото с которых нельзя использовать.
 */
class WikimediaPhotos(
    private val wikidata: String = "https://www.wikidata.org/w/api.php",
    private val requestTimeout: Duration = 30.seconds,
    private val retryDelay: Duration = 10.seconds,
) : AutoCloseable {

    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        defaultRequest { headers.append(HttpHeaders.UserAgent, "CityGuide-pet-project/0.1") }
        install(HttpRequestRetry) {
            retryIf(maxRetries = 5) { _, response -> response.status.value == 429 || response.status.value >= 500 }
            // Учитывает Retry-After, иначе 10, 20, 40 с…
            exponentialDelay(base = 2.0, baseDelayMs = retryDelay.inWholeMilliseconds, maxDelayMs = 60_000)
        }
        // Обязательно после HttpRequestRetry: иначе паузы между повторами съедают таймаут запроса
        install(HttpTimeout) { requestTimeoutMillis = requestTimeout.inWholeMilliseconds }
        expectSuccess = true
    }

    /** Фото по id места (`node/42`). */
    suspend fun find(elements: List<OsmElement>): Map<String, Photo> {
        val files = elements.mapNotNull { e -> commonsFile(e.tags)?.let { "${e.type}/${e.id}" to it } }.toMap()
        val items = elements.mapNotNull { e ->
            val id = "${e.type}/${e.id}"
            e.tags["wikidata"]?.takeIf { id !in files && wikidataId.matches(it) }?.let { id to it }
        }.toMap()

        val itemFiles = items.values.distinct().chunked(MAX_TITLES).flatMap { ids ->
            query<WikidataResponse>(wikidata, "action" to "wbgetentities", "ids" to ids.joinToString("|"), "props" to "claims")
                .entities.mapNotNull { (id, entity) -> entity.image()?.let { id to it } }
        }.toMap()
        val allFiles = files + items.mapNotNull { (id, item) -> itemFiles[item]?.let { id to it } }

        val photos = allFiles.values.distinct().chunked(MAX_TITLES).flatMap { names ->
            query<CommonsResponse>(
                COMMONS, "action" to "query", "titles" to names.joinToString("|") { "File:$it" },
                "prop" to "imageinfo", "iiprop" to "url|extmetadata", "iiurlwidth" to "960",
                "iiextmetadatafilter" to "Artist|LicenseShortName",
            ).query?.pages.orEmpty().mapNotNull { page -> page.toPhoto()?.let { page.title.removePrefix("File:") to it } }
        }.toMap()
        return allFiles.mapNotNull { (id, file) -> photos[file]?.let { id to it } }.toMap()
    }

    /** Не чаще раза в секунду, а если просят подождать (429) — ждём и повторяем. */
    private suspend inline fun <reified T> query(url: String, vararg params: Pair<String, String>): T {
        delay(1.seconds)
        return client.submitForm(url, parameters {
            params.forEach { (name, value) -> append(name, value) }
            append("format", "json")
            append("formatversion", "2")
        }).body()
    }

    override fun close() = client.close()

    private companion object {
        const val COMMONS = "https://commons.wikimedia.org/w/api.php"
        const val MAX_TITLES = 50
        val wikidataId = Regex("Q[0-9]+")
    }
}

/** Имя файла так, как его пишет Commons: с пробелами и большой буквы. `Category:…` — не файл. */
internal fun commonsFile(tags: Map<String, String>): String? =
    tags["wikimedia_commons"]?.takeIf { it.startsWith("File:", ignoreCase = true) && '|' !in it }
        ?.substring("File:".length)?.replace('_', ' ')?.trim()?.replaceFirstChar(Char::uppercase)?.ifEmpty { null }

@Serializable
internal data class WikidataResponse(val entities: Map<String, WikidataEntity> = emptyMap())

@Serializable
internal data class WikidataEntity(val claims: Map<String, List<Claim>> = emptyMap()) {
    /** P18 — «изображение». */
    fun image(): String? = (claims["P18"]?.firstOrNull()?.mainsnak?.datavalue?.value as? JsonPrimitive)?.content

    @Serializable
    data class Claim(val mainsnak: Snak)

    @Serializable
    data class Snak(val datavalue: DataValue? = null)

    @Serializable
    data class DataValue(val value: JsonElement)
}

@Serializable
internal data class CommonsResponse(val query: Query? = null) {
    @Serializable
    data class Query(val pages: List<CommonsPage> = emptyList())
}

@Serializable
internal data class CommonsPage(val title: String, val imageinfo: List<Info> = emptyList()) {

    @Serializable
    data class Info(val thumburl: String? = null, val descriptionurl: String, val extmetadata: Map<String, Meta> = emptyMap())

    @Serializable
    data class Meta(val value: JsonElement)

    fun toPhoto(): Photo? {
        val info = imageinfo.firstOrNull() ?: return null
        // Автор приходит кусочком HTML
        fun text(key: String) = (info.extmetadata[key]?.value as? JsonPrimitive)?.content
            ?.replace(Regex("<[^>]*>"), "")?.replace("&amp;", "&")?.replace("&#039;", "'")?.replace("&quot;", "\"")
            ?.replace(Regex("""\s+"""), " ")?.trim()?.take(80)?.ifEmpty { null }
        return Photo(
            url = info.thumburl?.substringBefore('?') ?: return null,
            page = info.descriptionurl,
            credit = listOfNotNull(text("Artist"), text("LicenseShortName"), "Wikimedia Commons").joinToString(", "),
        )
    }
}
