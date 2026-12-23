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
    val openingHours = text("opening_hours").nullable()
    val phone = text("phone").nullable()
    val website = text("website").nullable()
    val instagram = text("instagram").nullable()
    val cuisine = text("cuisine").nullable()
    val kind = text("kind").nullable()
    val whatsapp = text("whatsapp").nullable()
    val telegram = text("telegram").nullable()
    val photoUrl = text("photo_url").nullable()
    val photoPage = text("photo_page").nullable()
    val photoCredit = text("photo_credit").nullable()
    val updatedAt = timestampWithTimeZone("updated_at")

    /** Имя вычисляемой колонки geography(Point) из миграции V1. */
    const val LOCATION_COLUMN = "location"

    override val primaryKey = PrimaryKey(cityId, id)
}
