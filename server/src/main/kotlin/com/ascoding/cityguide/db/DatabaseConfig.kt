package com.ascoding.cityguide.db

/**
 * Настройки подключения к базе. Читаются из переменных окружения,
 * значения по умолчанию совпадают с docker-compose.yml для локальной разработки.
 * На проде те же переменные задаются окружением сервера, код не меняется.
 */
data class DatabaseConfig(
    val url: String,
    val user: String,
    val password: String,
    val maxPoolSize: Int = 10,
) {
    companion object {
        fun fromEnv(env: Map<String, String> = System.getenv()): DatabaseConfig = DatabaseConfig(
            url = env["DB_URL"] ?: "jdbc:postgresql://localhost:5432/cityguide",
            user = env["DB_USER"] ?: "cityguide",
            password = env["DB_PASSWORD"] ?: "cityguide",
            maxPoolSize = env["DB_POOL_SIZE"]?.toIntOrNull() ?: 10,
        )
    }
}
