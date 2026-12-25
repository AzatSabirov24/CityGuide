package com.ascoding.cityguide.google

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
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.lessEq
import org.jetbrains.exposed.v1.core.plus
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import org.slf4j.LoggerFactory
import java.time.YearMonth
import java.time.ZoneId
import kotlin.time.Duration.Companion.seconds

fun interface Translator {
    /** null, если перевод сейчас недоступен: нет ключа или исчерпан бесплатный лимит. */
    suspend fun translate(text: String, from: String, to: String): String?
}

object TranslationUsageTable : Table("translation_usage") {
    val month = varchar("month", 7)
    val characters = integer("characters")
    override val primaryKey = PrimaryKey(month)
}

/** Не даёт выйти за бесплатный лимит Google: дальше перевод платный, а наш API открыт всем. */
class LimitedTranslator(
    private val database: Database,
    private val monthlyLimit: Int = MONTHLY_LIMIT,
    private val translator: Translator,
) : Translator {

    override suspend fun translate(text: String, from: String, to: String): String? {
        if (!reserve(text.length)) {
            log.warn("Бесплатный лимит перевода в Google исчерпан")
            return null
        }
        return translator.translate(text, from, to)
    }

    /** Условие и увеличение — один UPDATE, поэтому одновременные запросы лимит не превысят. */
    private suspend fun reserve(length: Int): Boolean = suspendTransaction(database) {
        // Месяц у Google начинается по тихоокеанскому времени
        val now = YearMonth.now(ZoneId.of("America/Los_Angeles")).toString()
        TranslationUsageTable.insertIgnore {
            it[month] = now
            it[characters] = 0
        }
        TranslationUsageTable.update({
            (TranslationUsageTable.month eq now) and (TranslationUsageTable.characters lessEq monthlyLimit - length)
        }) {
            it[characters] = characters + length
        } == 1
    }

    private companion object {
        val log = LoggerFactory.getLogger(LimitedTranslator::class.java)

        /** Бесплатно 500 000 символов в месяц. */
        const val MONTHLY_LIMIT = 450_000
    }
}

/** Cloud Translation API, Basic (v2). */
class GoogleTranslateClient(private val apiKey: String) : Translator {

    private val client = HttpClient(Java) {
        install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        install(HttpTimeout) { requestTimeoutMillis = 10.seconds.inWholeMilliseconds }
        expectSuccess = true
    }

    override suspend fun translate(text: String, from: String, to: String): String =
        client.post("https://translation.googleapis.com/language/translate/v2") {
            header("X-Goog-Api-Key", apiKey)
            contentType(ContentType.Application.Json)
            // Без format=text Google вернул бы HTML: &#39; вместо апострофа
            setBody(mapOf("q" to text, "source" to from, "target" to to, "format" to "text"))
        }.body<Response>().data.translations.first().translatedText

    @Serializable
    private data class Response(val data: Data)

    @Serializable
    private data class Data(val translations: List<Translation>)

    @Serializable
    private data class Translation(val translatedText: String)
}
