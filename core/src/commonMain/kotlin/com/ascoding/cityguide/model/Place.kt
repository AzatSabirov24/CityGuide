package com.ascoding.cityguide.model

import kotlinx.serialization.Serializable

@Serializable
data class Place(
    val id: String,
    val name: String,
    val category: Category,
    val lat: Double,
    val lon: Double,
    val address: String? = null,
    /** В формате OSM: `Mo-Fr 09:00-18:00; Sa 10:00-16:00`. */
    val openingHours: String? = null,
    val phone: String? = null,
    /** Всегда http(s): проверяется при импорте. */
    val website: String? = null,
    /** Имя аккаунта без @. */
    val instagram: String? = null,
    /** Значения OSM через `;`: `pizza;italian`. */
    val cuisine: String? = null,
    /** Точнее категории: тег OSM или вид из Overture (`bakery`, `atm`, `museum`). */
    val kind: String? = null,
    /** Мобильный номер одними цифрами с кодом страны. */
    val whatsapp: String? = null,
    /** Имя аккаунта без @. */
    val telegram: String? = null,
    val photo: Photo? = null,
)

@Serializable
data class Photo(
    val url: String,
    /** Страница с автором и лицензией: ссылка на неё — условие лицензии. */
    val page: String,
    val credit: String,
)
