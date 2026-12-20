package com.ascoding.cityguide.db

import com.zaxxer.hikari.HikariConfig
import com.zaxxer.hikari.HikariDataSource
import org.flywaydb.core.Flyway
import org.jetbrains.exposed.v1.jdbc.Database

object DatabaseFactory {

    /**
     * 1. Создаёт пул соединений (HikariCP).
     * 2. Применяет новые миграции из resources/db/migration (Flyway).
     * 3. Подключает Exposed к этому пулу.
     */
    fun connect(config: DatabaseConfig): Database {
        val dataSource = HikariDataSource(
            HikariConfig().apply {
                jdbcUrl = config.url
                username = config.user
                password = config.password
                maximumPoolSize = config.maxPoolSize
                poolName = "cityguide-db"
            },
        )

        Flyway.configure()
            .dataSource(dataSource)
            .load()
            .migrate()

        return Database.connect(dataSource)
    }
}
