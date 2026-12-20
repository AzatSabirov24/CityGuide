package com.ascoding.cityguide.osm

import com.ascoding.cityguide.db.DatabaseConfig
import com.ascoding.cityguide.db.DatabaseFactory
import com.ascoding.cityguide.places.PostgresPlacesRepository
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory

private val log = LoggerFactory.getLogger("ImportOsm")

/**
 * Импорт мест города из OpenStreetMap в базу.
 * Запуск: ./gradlew :server:importOsm
 *
 * Город задаётся id области в Overpass. Для административной границы
 * area id = 3_600_000_000 + id relation в OSM.
 * Алматы: relation 2465058 → area 3602465058.
 */
fun main() = runBlocking {
    val areaId = System.getenv("OSM_AREA_ID")?.toLongOrNull() ?: ALMATY_AREA_ID

    val elements = OverpassClient().use { it.query(buildQuery(areaId)).elements }
    val places = elements.mapNotNull(OsmPlaceMapper::toPlace).distinctBy { it.id }
    log.info("Overpass: {} объектов, подходят {}", elements.size, places.size)

    // Пустой ответ почти наверняка значит сбой Overpass. Без этой проверки
    // синхронизация удалила бы из базы все места.
    check(places.isNotEmpty()) { "Overpass не вернул ни одного места, импорт отменён" }

    val repository = PostgresPlacesRepository(DatabaseFactory.connect(DatabaseConfig.fromEnv()))
    val removed = repository.replaceAll(places)

    log.info(
        "Импорт завершён: сохранено {}, удалено устаревших {}. По категориям: {}",
        places.size,
        removed,
        places.groupingBy { it.category }.eachCount(),
    )
}

private const val ALMATY_AREA_ID = 3_602_465_058L

/**
 * nwr — node, way и relation: кафе бывает и точкой, и контуром здания.
 * `out center` возвращает для way и relation центральную точку.
 */
private fun buildQuery(areaId: Long): String {
    val amenities = OsmPlaceMapper.supportedAmenities.joinToString("|")
    return """
        [out:json][timeout:180];
        area(id:$areaId)->.city;
        nwr["amenity"~"^($amenities)$"]["name"](area.city);
        out center tags;
    """.trimIndent()
}
