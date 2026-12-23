package com.ascoding.cityguide.osm

import com.ascoding.cityguide.cities.PostgresCitiesRepository
import com.ascoding.cityguide.db.DatabaseConfig
import com.ascoding.cityguide.db.DatabaseFactory
import com.ascoding.cityguide.places.PostgresPlacesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import kotlin.system.exitProcess
import kotlin.time.Duration.Companion.seconds

private val log = LoggerFactory.getLogger("ImportOsm")

/**
 * Импорт мест из OpenStreetMap и Overture Maps в базу для городов из таблицы cities.
 *
 *   ./gradlew :server:importOsm                         — все города
 *   IMPORT_CITY=bangkok ./gradlew :server:importOsm     — один город
 *
 * Ошибка в одном городе не останавливает импорт остальных.
 */
fun main() = runBlocking {
    val database = DatabaseFactory.connect(DatabaseConfig.fromEnv())
    val cities = PostgresCitiesRepository(database)

    val onlyCity = System.getenv("IMPORT_CITY")?.takeIf(String::isNotBlank)
    val sources = cities.getImportSources().filter { onlyCity == null || it.id == onlyCity }
    if (sources.isEmpty()) {
        log.error("Нет городов для импорта (IMPORT_CITY={})", onlyCity)
        exitProcess(1)
    }

    val failed = mutableListOf<String>()
    CityImporter(cities, PostgresPlacesRepository(database)).use { importer ->
        sources.forEachIndexed { index, city ->
            // Пауза между городами, чтобы не перегружать публичный Overpass
            if (index > 0) delay(PAUSE_BETWEEN_CITIES)
            runCatching { importer.update(city) }
                .onFailure { error ->
                    log.error("Импорт города {} не удался", city.id, error)
                    failed += city.id
                }
        }
    }

    if (failed.isNotEmpty()) {
        log.error("Импорт завершён с ошибками, не импортированы: {}", failed)
        exitProcess(1)
    }
}

private val PAUSE_BETWEEN_CITIES = 10.seconds
