package com.ascoding.cityguide.places

import com.ascoding.cityguide.cities.CitiesTable
import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/**
 * Описание таблицы для Exposed. Схему создают миграции Flyway
 * (resources/db/migration), поэтому здесь только нужные коду колонки.
 * Колонка location (геоточка) вычисляется базой и используется в геозапросах.
 */
object PlacesTable : Table("places") {
    val id = varchar("id", 64)
    val cityId = varchar("city_id", 32).references(CitiesTable.id)
    val name = text("name")
    val category = varchar("category", 32)
    val lat = double("lat")
    val lon = double("lon")
    val address = text("address").nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    /** Имя вычисляемой колонки geography(Point) из миграции V1. */
    const val LOCATION_COLUMN = "location"

    override val primaryKey = PrimaryKey(id)
}
