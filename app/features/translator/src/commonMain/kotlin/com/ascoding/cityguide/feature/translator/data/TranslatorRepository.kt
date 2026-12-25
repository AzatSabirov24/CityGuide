package com.ascoding.cityguide.feature.translator.data

import com.ascoding.cityguide.api.ApiContract
import io.ktor.client.HttpClient
import io.ktor.client.plugins.ServerResponseException
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode

fun interface TranslatorRepository {
    /** null, если переводчик на сервере выключен или исчерпал лимит. */
    suspend fun translate(text: String, from: String, to: String): String?
}

fun TranslatorRepository(client: HttpClient) = TranslatorRepository { text, from, to ->
    try {
        client.post(ApiContract.TRANSLATE_PATH) {
            parameter(ApiContract.PARAM_FROM, from)
            parameter(ApiContract.PARAM_TO, to)
            setBody(text)
        }.bodyAsText()
    } catch (e: ServerResponseException) {
        if (e.response.status == HttpStatusCode.ServiceUnavailable) null else throw e
    }
}
