package com.ascoding.cityguide.osm

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place

/**
 * Соответствие тегов OSM нашим категориям.
 * Это единственное место, где описано, что считается «баром», «кафе» и т. д.
 */
object OsmPlaceMapper {

    /**
     * Ключ тега → его значения → категория. Если подходит несколько ключей, побеждает верхний:
     * кафе в историческом здании — это кафе, а парк-достопримечательность — достопримечательность.
     */
    val categories: Map<String, Map<String, Category>> = mapOf(
        "amenity" to mapOf(
            "restaurant" to Category.FOOD,
            "food_court" to Category.FOOD,
            "cafe" to Category.CAFE,
            "fast_food" to Category.FAST_FOOD,
            "bar" to Category.BAR,
            "pub" to Category.BAR,
            "spa" to Category.MASSAGE,
            "bank" to Category.BANK,
            "hospital" to Category.HOSPITAL,
            "clinic" to Category.HOSPITAL,
            "pharmacy" to Category.PHARMACY,
            "university" to Category.UNIVERSITY,
            "college" to Category.UNIVERSITY,
        ),
        "tourism" to mapOf(
            "attraction" to Category.SIGHT,
            "museum" to Category.SIGHT,
            "gallery" to Category.SIGHT,
            "viewpoint" to Category.SIGHT,
            "zoo" to Category.SIGHT,
            "aquarium" to Category.SIGHT,
            "theme_park" to Category.SIGHT,
            "hotel" to Category.HOTEL,
            "hostel" to Category.HOTEL,
            "guest_house" to Category.HOTEL,
        ),
        "historic" to mapOf(
            "monument" to Category.SIGHT,
            "castle" to Category.SIGHT,
        ),
        "shop" to mapOf(
            "massage" to Category.MASSAGE,
            "supermarket" to Category.SHOP,
            "mall" to Category.SHOP,
            "department_store" to Category.SHOP,
        ),
        "leisure" to mapOf(
            "spa" to Category.MASSAGE,
            "park" to Category.PARK,
            "fitness_centre" to Category.GYM,
        ),
    )

    /**
     * Возвращает null для объектов без названия, координат или с неподходящими тегами.
     *
     * @param nameLanguages языки названия по приоритету: для ["en", "ru"] берётся
     * name:en, затем name:ru, затем основное name (обычно на местном языке).
     */
    fun toPlace(element: OsmElement, nameLanguages: List<String> = listOf("ru")): Place? {
        val tags = element.tags
        val category = categories.firstNotNullOfOrNull { (key, values) -> values[tags[key]] } ?: return null
        val name = (nameLanguages.map { "name:$it" } + "name")
            .firstNotNullOfOrNull { key -> tags[key]?.trim()?.takeIf(String::isNotEmpty) }
            ?: return null
        val lat = element.lat ?: element.center?.lat ?: return null
        val lon = element.lon ?: element.center?.lon ?: return null

        return Place(
            id = "${element.type}/${element.id}",
            name = name,
            category = category,
            lat = lat,
            lon = lon,
            address = formatAddress(tags),
            openingHours = tags.first("opening_hours"),
            phone = tags.first("contact:phone", "phone")?.firstValue(),
            website = tags.first("contact:website", "website")?.firstValue()?.let(::normalizeWebsite),
            instagram = tags.first("contact:instagram")?.firstValue()?.let(::normalizeInstagram),
            cuisine = tags.first("cuisine"),
        )
    }

    private fun Map<String, String>.first(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> this[key]?.trim()?.takeIf(String::isNotEmpty) }

    /** В OSM несколько значений пишут через ";". */
    private fun String.firstValue(): String = substringBefore(';').trim()

    /**
     * OSM редактирует кто угодно, а клиент откроет эту ссылку,
     * поэтому пропускаем только http(s) с похожим на настоящий доменом.
     */
    private fun normalizeWebsite(value: String): String? =
        (if ("://" in value) value else "https://$value").takeIf(websiteRegex::matches)

    /** Указывают и ссылкой, и именем, и с @ — оставляем только имя аккаунта. */
    private fun normalizeInstagram(value: String): String? =
        instagramRegex.matchEntire(value)?.groupValues?.get(1)

    private val websiteRegex = Regex("""https?://[^\s/?#@:]+\.[^\s/?#@:]{2,}(:\d+)?([/?#]\S*)?""", RegexOption.IGNORE_CASE)
    private val instagramRegex =
        Regex("""(?:(?:https?://)?(?:www\.)?instagram\.com/|@)?([A-Za-z0-9._]+)(?:[/?]\S*)?""")

    private fun formatAddress(tags: Map<String, String>): String? {
        val street = tags["addr:street"] ?: return null
        val house = tags["addr:housenumber"]
        return if (house != null) "$street, $house" else street
    }
}
