package com.ascoding.cityguide.osm

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.places.mobileNumber
import com.ascoding.cityguide.places.telegramAccount
import com.ascoding.cityguide.places.whatsappNumber

private val websiteRegex = Regex("""https?://[^\s/?#@:]+\.[^\s/?#@:]{2,}(:\d+)?([/?#]\S*)?""", RegexOption.IGNORE_CASE)
private val instagramRegex =
    Regex("""(?:(?:https?://)?(?:www\.)?instagram\.com/|@)?([A-Za-z0-9._]+)(?:[/?]\S*)?""")

/**
 * Открытые данные редактирует кто угодно, а клиент откроет эту ссылку,
 * поэтому пропускаем только http(s) с похожим на настоящий доменом.
 */
internal fun normalizeWebsite(value: String): String? =
    (if ("://" in value) value else "https://$value").takeIf(websiteRegex::matches)

/** Указывают и ссылкой, и именем, и с @ — оставляем только имя аккаунта. */
internal fun normalizeInstagram(value: String): String? =
    instagramRegex.matchEntire(value)?.groupValues?.get(1)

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
            "ice_cream" to Category.CAFE,
            "fast_food" to Category.FAST_FOOD,
            "bar" to Category.BAR,
            "pub" to Category.BAR,
            "nightclub" to Category.BAR,
            "spa" to Category.MASSAGE,
            "bank" to Category.BANK,
            "atm" to Category.BANK,
            "bureau_de_change" to Category.BANK,
            "marketplace" to Category.SHOP,
            // Храмы и мечети
            "place_of_worship" to Category.SIGHT,
            "hospital" to Category.HOSPITAL,
            "clinic" to Category.HOSPITAL,
            "pharmacy" to Category.PHARMACY,
            "university" to Category.UNIVERSITY,
            "college" to Category.UNIVERSITY,
            "cinema" to Category.ENTERTAINMENT,
            "theatre" to Category.ENTERTAINMENT,
            "post_office" to Category.POST,
            "veterinary" to Category.PETS,
            "dentist" to Category.DENTIST,
            "fuel" to Category.FUEL,
            "charging_station" to Category.FUEL,
            "car_wash" to Category.CAR_SERVICE,
            "toilets" to Category.TOILET,
            "school" to Category.SCHOOL,
            "kindergarten" to Category.SCHOOL,
            "library" to Category.LIBRARY,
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
            "coffee" to Category.CAFE,
            "bakery" to Category.CAFE,
            "pastry" to Category.CAFE,
            "confectionery" to Category.CAFE,
            "supermarket" to Category.SHOP,
            "mall" to Category.SHOP,
            "department_store" to Category.SHOP,
            "convenience" to Category.SHOP,
            "clothes" to Category.CLOTHES,
            "shoes" to Category.CLOTHES,
            "electronics" to Category.ELECTRONICS,
            "mobile_phone" to Category.ELECTRONICS,
            "computer" to Category.ELECTRONICS,
            "florist" to Category.GIFTS,
            "gift" to Category.GIFTS,
            "beauty" to Category.BEAUTY,
            "hairdresser" to Category.BEAUTY,
            "laundry" to Category.LAUNDRY,
            "dry_cleaning" to Category.LAUNDRY,
            "pet" to Category.PETS,
            "car_repair" to Category.CAR_SERVICE,
            "tyres" to Category.CAR_SERVICE,
        ),
        "leisure" to mapOf(
            "spa" to Category.MASSAGE,
            "park" to Category.PARK,
            "fitness_centre" to Category.GYM,
            "bowling_alley" to Category.ENTERTAINMENT,
            "amusement_arcade" to Category.ENTERTAINMENT,
            "escape_game" to Category.ENTERTAINMENT,
            "playground" to Category.PLAYGROUND,
        ),
    )

    /**
     * Что показываем и без названия: кафе рядом полезно, даже если его имя в OSM не записали.
     * Ресторанов здесь нет: в Бангкоке с ними не хватило бы лимита в 5000 мест.
     */
    val unnamed: Map<Category, String> = mapOf(
        Category.CAFE to "Кафе без названия",
        Category.FAST_FOOD to "Фастфуд без названия",
        Category.BAR to "Бар без названия",
        Category.PHARMACY to "Аптека",
    )

    /** То же для отдельных значений тегов: банк без названия бесполезен, а банкомат — нет. */
    private val unnamedKinds = mapOf(
        "atm" to "Банкомат",
        "bureau_de_change" to "Обмен валюты",
        "convenience" to "Магазин без названия",
        "marketplace" to "Рынок без названия",
        "toilets" to "Туалет",
        "playground" to "Детская площадка",
        "charging_station" to "Зарядка для электромобилей",
    )

    /** Запасные теги названия, если нет ни нужного языка, ни основного name. */
    private val nameTags = listOf("name", "name:ru", "name:en", "brand")

    /**
     * Возвращает null для объектов без названия (кроме [unnamed]), координат или с неподходящими тегами.
     *
     * @param nameLanguages языки названия по приоритету: для ["en", "ru"] берётся
     * name:en, затем name:ru, затем основное name (обычно на местном языке).
     */
    fun toPlace(element: OsmElement, nameLanguages: List<String> = listOf("ru")): Place? {
        val tags = element.tags
        val (kind, category) = categories.firstNotNullOfOrNull { (key, values) ->
            tags[key]?.let { kind -> values[kind]?.let { kind to it } }
        } ?: return null
        val name = (nameLanguages.map { "name:$it" } + nameTags)
            .firstNotNullOfOrNull { key -> tags[key]?.trim()?.takeIf(String::isNotEmpty) }
            // На банкомате обычно указан только банк
            ?: tags["operator"]?.trim()?.takeIf { kind == "atm" && it.isNotEmpty() }
            ?: unnamedKinds[kind]
            ?: unnamed[category]
            ?: return null
        val lat = element.lat ?: element.center?.lat ?: return null
        val lon = element.lon ?: element.center?.lon ?: return null

        val phone = tags.first("contact:phone", "phone")?.firstValue()
        return Place(
            id = "${element.type}/${element.id}",
            // Иначе в списке банкомат не отличить от отделения банка
            name = if (kind == "atm" && !atmName.containsMatchIn(name)) "Банкомат $name" else name,
            category = category,
            lat = lat,
            lon = lon,
            address = formatAddress(tags),
            openingHours = tags.first("opening_hours"),
            phone = phone,
            website = tags.first("contact:website", "website")?.firstValue()?.let(::normalizeWebsite),
            instagram = tags.first("contact:instagram")?.firstValue()?.let(::normalizeInstagram),
            cuisine = tags.first("cuisine"),
            kind = kind,
            whatsapp = tags.first("contact:whatsapp", "whatsapp")?.firstValue()?.let(::whatsappNumber)
                ?: phone?.let(::mobileNumber),
            telegram = tags.first("contact:telegram", "telegram")?.firstValue()?.let(::telegramAccount),
        )
    }

    private val atmName = Regex("банкомат|\\batm\\b", RegexOption.IGNORE_CASE)

    private fun Map<String, String>.first(vararg keys: String): String? =
        keys.firstNotNullOfOrNull { key -> this[key]?.trim()?.takeIf(String::isNotEmpty) }

    /** В OSM несколько значений пишут через ";". */
    private fun String.firstValue(): String = substringBefore(';').trim()

    private fun formatAddress(tags: Map<String, String>): String? {
        val street = tags["addr:street"] ?: return null
        val house = tags["addr:housenumber"]
        return if (house != null) "$street, $house" else street
    }
}
