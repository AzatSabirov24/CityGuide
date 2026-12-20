package com.ascoding.cityguide.data

import com.ascoding.cityguide.api.ApiContract
import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

/**
 * Адрес машины разработчика с точки зрения конкретной платформы.
 * Например, эмулятор Android видит компьютер по 10.0.2.2, а не по localhost.
 */
internal expect val serverHost: String

/**
 * Движок (OkHttp, Darwin, Js) не указан явно: Ktor берёт тот,
 * что подключён в зависимостях соответствующего source set.
 */
internal fun createHttpClient(): HttpClient = HttpClient {
    expectSuccess = true
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    defaultRequest {
        url("http://$serverHost:${ApiContract.SERVER_PORT}")
    }
}
