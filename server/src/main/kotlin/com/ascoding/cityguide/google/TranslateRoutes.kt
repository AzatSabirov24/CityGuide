package com.ascoding.cityguide.google

import com.ascoding.cityguide.api.ApiContract
import io.ktor.http.HttpStatusCode
import io.ktor.server.request.contentLength
import io.ktor.server.request.receiveText
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.Route
import io.ktor.server.routing.post
import kotlinx.coroutines.CancellationException
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("TranslateRoutes")
private val languageCode = Regex("[a-z]{2,3}(-[A-Za-z]{2,4})?")

/** Символ String занимает в UTF-8 не больше трёх байт. */
private const val MAX_BODY_BYTES = ApiContract.MAX_TRANSLATE_LENGTH * 3L

/** POST /translate?from=ru&to=en — текст в теле запроса, перевод в теле ответа. */
fun Route.translateRoutes(translator: Translator) {
    post(ApiContract.TRANSLATE_PATH) {
        val from = call.request.queryParameters[ApiContract.PARAM_FROM]?.takeIf(languageCode::matches)
        val to = call.request.queryParameters[ApiContract.PARAM_TO]?.takeIf(languageCode::matches)
        // Проверяем до чтения: иначе огромное тело целиком попало бы в память
        val length = call.request.contentLength()
        if (length == null || length > MAX_BODY_BYTES) {
            return@post call.respond(HttpStatusCode.PayloadTooLarge, "Text is too long")
        }
        val text = call.receiveText()
        if (from == null || to == null || text.isBlank() || text.length > ApiContract.MAX_TRANSLATE_LENGTH) {
            return@post call.respond(
                HttpStatusCode.BadRequest,
                "Expected from=ru, to=en and a text of up to ${ApiContract.MAX_TRANSLATE_LENGTH} characters",
            )
        }

        val translated = try {
            translator.translate(text, from, to)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Без самого текста: он может быть личным
            log.warn("Google не перевёл: {}", e.toString())
            return@post call.respond(HttpStatusCode.BadGateway, "Translation service is unavailable")
        }
        if (translated == null) {
            call.respond(HttpStatusCode.ServiceUnavailable, "Translation is off or over the limit")
        } else {
            call.respondText(translated)
        }
    }
}
