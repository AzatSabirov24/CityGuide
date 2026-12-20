package com.ascoding.cityguide.cities

import com.ascoding.cityguide.db.UnaccentContains
import com.ascoding.cityguide.model.City
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone
import org.jetbrains.exposed.v1.jdbc.Database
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
    val osmAreaId = long("osm_area_id")
    val nameLanguages = text("name_languages")
    val importedAt = timestampWithTimeZone("imported_at").nullable()

    override val primaryKey = PrimaryKey(id)
}

/** Данные, которые нужны импорту, но не нужны клиенту. */
data class CityImportSource(
    val id: String,
    val osmAreaId: Long,
    val nameLanguages: List<String>,
)

interface CitiesRepository {
    /** Все города или найденные по названию (русскому, английскому, местному). */
    suspend fun getCities(query: String? = null): List<City>

    suspend fun exists(cityId: String): Boolean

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

    override suspend fun exists(cityId: String): Boolean = suspendTransaction(database) {
        !CitiesTable.selectAll().where { CitiesTable.id eq cityId }.empty()
    }

    override suspend fun getImportSources(): List<CityImportSource> = suspendTransaction(database) {
        CitiesTable.selectAll().orderBy(CitiesTable.id to SortOrder.ASC).map {
            CityImportSource(
                id = it[CitiesTable.id],
                osmAreaId = it[CitiesTable.osmAreaId],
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

    private fun ResultRow.toCity() = City(
        id = this[CitiesTable.id],
        name = this[CitiesTable.name],
        country = this[CitiesTable.country],
        lat = this[CitiesTable.lat],
        lon = this[CitiesTable.lon],
    )
}
