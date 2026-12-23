package com.ascoding.cityguide.overture

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.cuisineNames
import com.ascoding.cityguide.osm.normalizeInstagram
import com.ascoding.cityguide.osm.normalizeWebsite
import com.ascoding.cityguide.places.mobileNumber
import com.ascoding.cityguide.places.telegramAccount
import com.ascoding.cityguide.places.whatsappNumber

/** Соответствие таксономии Overture нашим категориям. */
object OverturePlaceMapper {

    /**
     * Здесь нет категорий, где Overture ошибается чаще, чем помогает:
     * historic_site — это жилые комплексы, среди банков много закрытых, park — что угодно,
     * среди храмов попадаются школы, а среди торговых центров — мелкие магазины.
     */
    private val categories = mapOf(
        "restaurant" to Category.FOOD,
        "diner" to Category.FOOD,
        "cafe" to Category.CAFE,
        "coffee_shop" to Category.CAFE,
        "tea_room" to Category.CAFE,
        "bubble_tea_shop" to Category.CAFE,
        "bakery" to Category.CAFE,
        "dessert_shop" to Category.CAFE,
        "ice_cream_shop" to Category.CAFE,
        "fast_food_restaurant" to Category.FAST_FOOD,
        "bar" to Category.BAR,
        "lounge" to Category.BAR,
        "dance_club" to Category.BAR,
        "massage_therapy" to Category.MASSAGE,
        "spa" to Category.MASSAGE,
        "museum" to Category.SIGHT,
        "art_gallery" to Category.SIGHT,
        "monument" to Category.SIGHT,
        "hotel" to Category.HOTEL,
        "hostel" to Category.HOTEL,
        "gym" to Category.GYM,
        "hospital" to Category.HOSPITAL,
        "pharmacy" to Category.PHARMACY,
        "college_university" to Category.UNIVERSITY,
    )

    /** Большинство «spa» в Overture — салоны красоты, поэтому смотрим ещё и на название. */
    private val massageName = Regex("""массаж|massage|mát xa|นวด|สปา|\bспа\b|\bspa\b""", RegexOption.IGNORE_CASE)

    fun toPlace(row: OvertureRow): Place? {
        val name = row.name.trim().ifEmpty { return null }
        // Самое точное значение — последнее
        val kind = row.taxonomy.lastOrNull(categories::containsKey) ?: return null
        val category = categories.getValue(kind)
        if (category == Category.MASSAGE && !massageName.containsMatchIn(name)) return null

        // Многие кафе указывают вместо сайта Instagram, WhatsApp или Telegram
        val instagramSite = row.website?.takeIf { "instagram.com/" in it }
        val whatsappSite = row.website?.takeIf { "wa.me/" in it || "whatsapp.com/" in it }
        val telegramSite = row.website?.takeIf { "://t.me/" in it || "://telegram.me/" in it }
        val website = row.website.takeIf { instagramSite == null && whatsappSite == null && telegramSite == null }

        return Place(
            id = "overture/${row.id}",
            name = name,
            category = category,
            lat = row.lat,
            lon = row.lon,
            address = row.address?.trim()?.takeIf(String::isNotEmpty),
            phone = row.phone,
            website = website?.let(::normalizeWebsite),
            instagram = (row.instagram ?: instagramSite)?.let(::normalizeInstagram),
            // pizza_restaurant → pizza, чтобы место находилось по запросу «пицца»
            kind = kind,
            whatsapp = whatsappSite?.let(::whatsappNumber) ?: row.phone?.let(::mobileNumber),
            telegram = telegramSite?.let(::telegramAccount),
            cuisine = row.taxonomy.last().removeSuffix("_restaurant").takeIf(cuisineNames::containsKey),
        )
    }
}
