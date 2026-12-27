package com.ascoding.cityguide.cities

import com.ascoding.cityguide.db.UnaccentContains
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.City
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.core.isNotNull
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.insertIgnore
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.suspendTransaction
import org.jetbrains.exposed.v1.jdbc.update
import java.time.OffsetDateTime

object CitiesTable : Table("cities") {
    val id = varchar("id", 32)
    val name = text("name")
    val nameEn = text("name_en")
    val nameLocal = text("name_local")
    val country = text("country")
    val lat = double("lat")
    val lon = double("lon")
    val minLon = double("min_lon")
    val minLat = double("min_lat")
    val maxLon = double("max_lon")
    val maxLat = double("max_lat")
    val nameLanguages = text("name_languages")
    val importedAt = timestampWithTimeZone("imported_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

/** Данные, которые нужны импорту, но не нужны клиенту. */
data class CityImportSource(
    val id: String,
    /** Прямоугольник, из которого берём места. */
    val area: BoundingBox,
    val nameLanguages: List<String>,
)

interface CitiesRepository {
    /** Все города или найденные по названию (русскому, английскому, местному). */
    suspend fun getCities(query: String? = null): List<City>

    /** Границы города; null, если такого города нет. */
    suspend fun findArea(cityId: String): BoundingBox?

    /** null, если города нет или его места ещё не загружены. */
    suspend fun findImported(cityId: String): City?

    /** Уже существующий город не меняется. */
    suspend fun add(found: FoundCity, nameLanguages: List<String>)

    suspend fun getImportSources(): List<CityImportSource>

    suspend fun markImported(cityId: String)
}

class PostgresCitiesRepository(
    private val database: Database,
) : CitiesRepository {

    override suspend fun getCities(query: String?): List<City> = suspendTransaction(database) {
        val search = query?.trim()?.takeIf { it.isNotEmpty() }
        CitiesTable.selectAll()
            .where {
                if (search == null) Op.TRUE
                else UnaccentContains(listOf(CitiesTable.name, CitiesTable.nameEn, CitiesTable.nameLocal), search)
            }
            .orderBy(CitiesTable.name to SortOrder.ASC)
            .map { it.toCity() }
    }

    override suspend fun findArea(cityId: String): BoundingBox? = suspendTransaction(database) {
        CitiesTable.selectAll().where { CitiesTable.id eq cityId }.singleOrNull()?.toArea()
    }

    override suspend fun findImported(cityId: String): City? = suspendTransaction(database) {
        CitiesTable.selectAll()
            .where { (CitiesTable.id eq cityId) and CitiesTable.importedAt.isNotNull() }
            .singleOrNull()?.toCity()
    }

    override suspend fun add(found: FoundCity, nameLanguages: List<String>) {
        suspendTransaction(database) {
            CitiesTable.insertIgnore {
                it[id] = found.city.id
                it[name] = found.city.name
                it[nameEn] = found.nameEn
                it[nameLocal] = found.nameLocal
                it[country] = found.city.country
                it[lat] = found.city.lat
                it[lon] = found.city.lon
                it[minLon] = found.area.minLon
                it[minLat] = found.area.minLat
                it[maxLon] = found.area.maxLon
                it[maxLat] = found.area.maxLat
                it[CitiesTable.nameLanguages] = nameLanguages.joinToString(",")
            }
        }
    }

    override suspend fun getImportSources(): List<CityImportSource> = suspendTransaction(database) {
        CitiesTable.selectAll().orderBy(CitiesTable.id to SortOrder.ASC).map {
            CityImportSource(
                id = it[CitiesTable.id],
                area = it.toArea(),
                nameLanguages = it[CitiesTable.nameLanguages].split(",").map(String::trim).filter(String::isNotEmpty),
            )
        }
    }

    override suspend fun markImported(cityId: String) {
        suspendTransaction(database) {
            CitiesTable.update({ CitiesTable.id eq cityId }) {
                it[importedAt] = OffsetDateTime.now()
            }
        }
    }

    private fun ResultRow.toArea() = BoundingBox(
        this[CitiesTable.minLon], this[CitiesTable.minLat], this[CitiesTable.maxLon], this[CitiesTable.maxLat],
    )

    private fun ResultRow.toCity() = City(
        id = this[CitiesTable.id],
        name = this[CitiesTable.name],
        nameLocal = this[CitiesTable.nameLocal],
        country = this[CitiesTable.country],
        lat = this[CitiesTable.lat],
        lon = this[CitiesTable.lon],
    )
}
