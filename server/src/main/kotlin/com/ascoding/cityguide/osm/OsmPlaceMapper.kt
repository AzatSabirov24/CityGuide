package com.ascoding.cityguide.osm

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place

/**
 * Соответствие значений тега `amenity` в OSM нашим категориям.
 * Это единственное место, где описано, что считается «едой», «кафе» и т. д.
 */
object OsmPlaceMapper {

    private val amenityToCategory: Map<String, Category> = mapOf(
        "restaurant" to Category.FOOD,
        "fast_food" to Category.FOOD,
        "food_court" to Category.FOOD,
        "cafe" to Category.CAFE,
        "hospital" to Category.HOSPITAL,
        "clinic" to Category.HOSPITAL,
        "pharmacy" to Category.PHARMACY,
        "university" to Category.UNIVERSITY,
        "college" to Category.UNIVERSITY,
    )

    val supportedAmenities: Set<String> get() = amenityToCategory.keys

    /** Возвращает null для объектов без названия, координат или с неподходящим amenity. */
    fun toPlace(element: OsmElement): Place? {
        val tags = element.tags
        val category = tags["amenity"]?.let(amenityToCategory::get) ?: return null
        // Предпочитаем русское название, если оно указано отдельно
        val name = (tags["name:ru"] ?: tags["name"])?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val lat = element.lat ?: element.center?.lat ?: return null
        val lon = element.lon ?: element.center?.lon ?: return null

        return Place(
            id = "${element.type}/${element.id}",
            name = name,
            category = category,
            lat = lat,
            lon = lon,
            address = formatAddress(tags),
        )
    }

    private fun formatAddress(tags: Map<String, String>): String? {
        val street = tags["addr:street"] ?: return null
        val house = tags["addr:housenumber"]
        return if (house != null) "$street, $house" else street
    }
}
