package com.ascoding.cityguide.core.network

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

/** Сборка для разработки: она ходит на локальный сервер, даже если задан SERVER_URL. */
internal expect val isDebugBuild: Boolean

/** Release — облачный сервер из SERVER_URL; debug или пустой SERVER_URL — сервер на машине разработчика. */
internal val serverUrl: String =
    CONFIGURED_SERVER_URL.takeUnless { isDebugBuild || it.isEmpty() }
        ?: "http://$serverHost:${ApiContract.SERVER_PORT}"

/**
 * Движок (OkHttp, Darwin, Js) не указан явно: Ktor берёт тот,
 * что подключён в зависимостях соответствующего source set.
 */
fun createHttpClient(): HttpClient = HttpClient {
    expectSuccess = true
    install(ContentNegotiation) {
        json(Json { ignoreUnknownKeys = true })
    }
    defaultRequest {
        url(serverUrl)
    }
}
