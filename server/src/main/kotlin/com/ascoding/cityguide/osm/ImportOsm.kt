package com.ascoding.cityguide.osm

import com.ascoding.cityguide.cities.CityImportSource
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
 * Импорт мест из OpenStreetMap в базу для городов из таблицы cities.
 *
 *   ./gradlew :server:importOsm                         — все города
 *   IMPORT_CITY=bangkok ./gradlew :server:importOsm     — один город
 *
 * Ошибка в одном городе не останавливает импорт остальных.
 */
fun main() = runBlocking {
    val database = DatabaseFactory.connect(DatabaseConfig.fromEnv())
    val cities = PostgresCitiesRepository(database)
    val places = PostgresPlacesRepository(database)

    val onlyCity = System.getenv("IMPORT_CITY")?.takeIf(String::isNotBlank)
    val sources = cities.getImportSources().filter { onlyCity == null || it.id == onlyCity }
    if (sources.isEmpty()) {
        log.error("Нет городов для импорта (IMPORT_CITY={})", onlyCity)
        exitProcess(1)
    }

    val failed = mutableListOf<String>()
    OverpassClient().use { overpass ->
        sources.forEachIndexed { index, city ->
            // Пауза между городами, чтобы не перегружать публичный Overpass
            if (index > 0) delay(PAUSE_BETWEEN_CITIES)
            runCatching { importCity(city, overpass, places) }
                .onSuccess { cities.markImported(city.id) }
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

private suspend fun importCity(
    city: CityImportSource,
    overpass: OverpassClient,
    repository: PostgresPlacesRepository,
) {
    log.info("{}: запрос к Overpass…", city.id)
    val elements = overpass.query(buildQuery(city.osmAreaId)).elements
    val places = elements
        .mapNotNull { OsmPlaceMapper.toPlace(it, city.nameLanguages) }
        .distinctBy { it.id }

    // Пустой ответ почти наверняка значит сбой Overpass. Без этой проверки
    // синхронизация удалила бы из базы все места города.
    check(places.isNotEmpty()) { "Overpass не вернул ни одного места" }

    val removed = repository.replaceCityPlaces(city.id, places)
    log.info(
        "{}: сохранено {}, удалено устаревших {}. По категориям: {}",
        city.id, places.size, removed, places.groupingBy { it.category }.eachCount(),
    )
}

private val PAUSE_BETWEEN_CITIES = 10.seconds

/**
 * nwr — node, way и relation: кафе бывает и точкой, и контуром здания.
 * `out center` возвращает для way и relation центральную точку.
 */
private fun buildQuery(areaId: Long): String {
    val selectors = OsmPlaceMapper.categories.entries.joinToString("\n") { (key, values) ->
        """  nwr["$key"~"^(${values.keys.joinToString("|")})$"]["name"](area.city);"""
    }
    return "[out:json][timeout:180];\narea(id:$areaId)->.city;\n(\n$selectors\n);\nout center tags;"
}
