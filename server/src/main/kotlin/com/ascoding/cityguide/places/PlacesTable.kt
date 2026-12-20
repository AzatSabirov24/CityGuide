package com.ascoding.cityguide.places

import org.jetbrains.exposed.v1.core.Table
import org.jetbrains.exposed.v1.javatime.timestampWithTimeZone

/**
 * Описание таблицы для Exposed. Схему создаёт не Exposed, а миграция
 * V1__create_places.sql, поэтому здесь только нужные коду колонки.
 * Колонка location (геоточка) вычисляется базой и будет использоваться в геозапросах.
 */
object PlacesTable : Table("places") {
    val id = varchar("id", 64)
    val name = text("name")
    val category = varchar("category", 32)
    val lat = double("lat")
    val lon = double("lon")
    val address = text("address").nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    override val primaryKey = PrimaryKey(id)
}
