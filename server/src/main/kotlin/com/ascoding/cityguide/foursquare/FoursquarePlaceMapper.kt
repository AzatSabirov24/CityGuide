package com.ascoding.cityguide.foursquare

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.cuisineNames
import com.ascoding.cityguide.osm.normalizeInstagram
import com.ascoding.cityguide.osm.normalizeWebsite
import com.ascoding.cityguide.places.mobileNumber
import com.ascoding.cityguide.places.telegramAccount
import com.ascoding.cityguide.places.whatsappNumber

/** Соответствие категорий Foursquare нашим. */
object FoursquarePlaceMapper {

    /**
     * Название категории Foursquare → наша категория и вид места в терминах OSM:
     * по виду места работает поиск («аптека» находит pharmacy).
     * Нет категорий, где Foursquare путается: «Structure», «Office», «Medical Center»
     * (это и поликлиники, и кабинеты врачей).
     */
    private val categories: Map<String, Pair<Category, String>> = mapOf(
        "Restaurant" to (Category.FOOD to "restaurant"),
        "Cafeteria" to (Category.FOOD to "restaurant"),
        "Food Court" to (Category.FOOD to "food_court"),
        "Café" to (Category.CAFE to "cafe"),
        "Cafe, Coffee, and Tea House" to (Category.CAFE to "cafe"),
        "Coffee Shop" to (Category.CAFE to "cafe"),
        "Tea Room" to (Category.CAFE to "cafe"),
        "Bubble Tea Shop" to (Category.CAFE to "cafe"),
        "Bakery" to (Category.CAFE to "bakery"),
        "Dessert Shop" to (Category.CAFE to "cafe"),
        "Pastry Shop" to (Category.CAFE to "pastry"),
        "Ice Cream Parlor" to (Category.CAFE to "ice_cream"),
        "Breakfast Spot" to (Category.CAFE to "cafe"),
        "Fast Food Restaurant" to (Category.FAST_FOOD to "fast_food"),
        "Burger Joint" to (Category.FAST_FOOD to "fast_food"),
        "Fried Chicken Joint" to (Category.FAST_FOOD to "fast_food"),
        "Doner Restaurant" to (Category.FAST_FOOD to "fast_food"),
        "Hot Dog Joint" to (Category.FAST_FOOD to "fast_food"),
        "Sandwich Spot" to (Category.FAST_FOOD to "fast_food"),
        "Snack Place" to (Category.FAST_FOOD to "fast_food"),
        "Bar" to (Category.BAR to "bar"),
        "Pub" to (Category.BAR to "pub"),
        "Gastropub" to (Category.BAR to "pub"),
        "Brewery" to (Category.BAR to "pub"),
        "Night Club" to (Category.BAR to "nightclub"),
        "Massage Clinic" to (Category.MASSAGE to "massage"),
        "Spa" to (Category.MASSAGE to "spa"),
        "Museum" to (Category.SIGHT to "museum"),
        "Art Gallery" to (Category.SIGHT to "gallery"),
        "Monument" to (Category.SIGHT to "monument"),
        "Hotel" to (Category.HOTEL to "hotel"),
        "Hostel" to (Category.HOTEL to "hostel"),
        "Gym" to (Category.GYM to "fitness_centre"),
        "Gym and Studio" to (Category.GYM to "fitness_centre"),
        "Hospital" to (Category.HOSPITAL to "hospital"),
        "Pharmacy" to (Category.PHARMACY to "pharmacy"),
        "Drugstore" to (Category.PHARMACY to "pharmacy"),
        "University" to (Category.UNIVERSITY to "university"),
        "College and University" to (Category.UNIVERSITY to "university"),
        "Dentist" to (Category.DENTIST to "dentist"),
        "Veterinarian" to (Category.PETS to "veterinary"),
        "Pet Supplies Store" to (Category.PETS to "pet"),
        "Supermarket" to (Category.SHOP to "supermarket"),
        "Grocery Store" to (Category.SHOP to "convenience"),
        "Convenience Store" to (Category.SHOP to "convenience"),
        "Shopping Mall" to (Category.SHOP to "mall"),
        "Market" to (Category.SHOP to "marketplace"),
        "Farmers Market" to (Category.SHOP to "marketplace"),
        "Department Store" to (Category.SHOP to "department_store"),
        "Clothing Store" to (Category.CLOTHES to "clothes"),
        "Shoe Store" to (Category.CLOTHES to "shoes"),
        "Electronics Store" to (Category.ELECTRONICS to "electronics"),
        "Mobile Phone Store" to (Category.ELECTRONICS to "mobile_phone"),
        "Computers and Electronics Retail" to (Category.ELECTRONICS to "electronics"),
        "Flower Store" to (Category.GIFTS to "florist"),
        "Gift Store" to (Category.GIFTS to "gift"),
        "Hair Salon" to (Category.BEAUTY to "hairdresser"),
        "Barbershop" to (Category.BEAUTY to "hairdresser"),
        "Beauty Salon" to (Category.BEAUTY to "beauty"),
        "Nail Salon" to (Category.BEAUTY to "beauty"),
        "Laundry Service" to (Category.LAUNDRY to "laundry"),
        "Laundromat" to (Category.LAUNDRY to "laundry"),
        "Dry Cleaner" to (Category.LAUNDRY to "dry_cleaning"),
        "Post Office" to (Category.POST to "post_office"),
        "Fuel Station" to (Category.FUEL to "fuel"),
        "Automotive Repair Shop" to (Category.CAR_SERVICE to "car_repair"),
        "Car Wash and Detail" to (Category.CAR_SERVICE to "car_wash"),
        "Library" to (Category.LIBRARY to "library"),
        "Movie Theater" to (Category.ENTERTAINMENT to "cinema"),
        "Theater" to (Category.ENTERTAINMENT to "theatre"),
        "Bowling Alley" to (Category.ENTERTAINMENT to "bowling_alley"),
        "Escape Room" to (Category.ENTERTAINMENT to "escape_game"),
        "Bank" to (Category.BANK to "bank"),
        "ATM" to (Category.BANK to "atm"),
        "Currency Exchange" to (Category.BANK to "bureau_de_change"),
    )

    /** Кухни, которые не выводятся из названия «<Кухня> Restaurant». */
    private val cuisines = mapOf(
        "Pizzeria" to "pizza", "Sushi Restaurant" to "sushi", "Doner Restaurant" to "kebab",
        "Burger Joint" to "burger", "Fried Chicken Joint" to "chicken", "Steakhouse" to "steak_house",
        "BBQ Joint" to "barbecue", "Noodle Restaurant" to "noodle", "Bakery" to "bakery",
        "Ice Cream Parlor" to "ice_cream", "Dessert Shop" to "dessert", "Breakfast Spot" to "breakfast",
        "Coffee Shop" to "coffee_shop", "Tea Room" to "tea", "Sandwich Spot" to "sandwich",
        "Vegan and Vegetarian Restaurant" to "vegetarian",
    )

    /** Как у Overture: большинство «Spa» — салоны красоты, поэтому смотрим ещё и на название. */
    private val massageName = Regex("""массаж|massage|mát xa|นวด|สปา|\bспа\b|\bspa\b""", RegexOption.IGNORE_CASE)

    fun toPlace(row: FoursquareRow): Place? {
        val name = row.name.trim().ifEmpty { return null }
        // У места бывает несколько категорий: первая — главная. Внутри пути точнее последнее звено
        val path = row.categories.firstNotNullOfOrNull { label ->
            label.split(" > ").takeIf { segments -> segments.any(categories::containsKey) }
        } ?: return null
        // Корпуса, библиотеки и столовые вузов — части университета, а не отдельные университеты
        if (path.last().startsWith("College ") && path.last() != "College and University") return null
        val (category, kind) = categories.getValue(path.last(categories::containsKey))
        if (category == Category.MASSAGE && kind == "spa" && !massageName.containsMatchIn(name)) return null

        val instagramSite = row.website?.takeIf { "instagram.com/" in it }
        val whatsappSite = row.website?.takeIf { "wa.me/" in it || "whatsapp.com/" in it }
        val telegramSite = row.website?.takeIf { "://t.me/" in it || "://telegram.me/" in it }
        val website = row.website.takeIf { instagramSite == null && whatsappSite == null && telegramSite == null }

        return Place(
            id = "foursquare/${row.id}",
            name = name,
            category = category,
            lat = row.lat,
            lon = row.lon,
            address = row.address?.trim()?.takeIf(String::isNotEmpty),
            phone = row.phone?.trim()?.takeIf(String::isNotEmpty),
            website = website?.let(::normalizeWebsite),
            instagram = (row.instagram ?: instagramSite)?.let(::normalizeInstagram),
            kind = kind,
            whatsapp = whatsappSite?.let(::whatsappNumber) ?: row.phone?.let(::mobileNumber),
            telegram = telegramSite?.let(::telegramAccount),
            cuisine = cuisine(path.last()),
        )
    }

    /** «Italian Restaurant» → italian, «Pizzeria» → pizza. */
    private fun cuisine(label: String): String? =
        cuisines[label] ?: label.removeSuffix(" Restaurant").lowercase().takeIf { it != label.lowercase() && it in cuisineNames }
}
