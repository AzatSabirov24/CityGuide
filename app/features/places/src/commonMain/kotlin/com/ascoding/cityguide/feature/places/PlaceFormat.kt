package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.cuisineNames

/*
 * Перевод значений OSM в текст для пользователя.
 * ponytail: замена обозначений, а не разбор формата; полноценный парсер opening_hours
 * понадобится, если делать «открыто сейчас».
 */

private val hourWords = mapOf(
    "mo" to "Пн", "tu" to "Вт", "we" to "Ср", "th" to "Чт", "fr" to "Пт", "sa" to "Сб", "su" to "Вс",
    "ph" to "праздники", "off" to "выходной", "closed" to "закрыто", "24/7" to "Круглосуточно",
)
private val hourWordRegex = Regex("""24/7|\b(?:Mo|Tu|We|Th|Fr|Sa|Su|PH|off|closed)\b""", RegexOption.IGNORE_CASE)

/** `Mo-Fr 09:00-18:00; Su off` → две строки: «Пн-Пт 09:00-18:00» и «Вс выходной». */
internal fun formatOpeningHours(value: String): String =
    value.split(';').map(String::trim).filter(String::isNotEmpty).joinToString("\n") { rule ->
        hourWordRegex.replace(rule) { hourWords.getValue(it.value.lowercase()) }
    }

/** Незнакомые значения показываем как есть: их в OSM сотни. */
internal fun formatCuisine(value: String): String =
    value.split(';').map(String::trim).filter(String::isNotEmpty)
        .map { cuisineNames[it.lowercase()] ?: it.replace('_', ' ') }
        .distinct()
        .joinToString(", ")
        .replaceFirstChar(Char::uppercase)

/** Округляем вверх: лучше прийти раньше. */
fun formatDuration(seconds: Int): String {
    val minutes = ((seconds + 59) / 60).coerceAtLeast(1)
    val hours = minutes / 60
    return when {
        hours == 0 -> "$minutes мин"
        minutes % 60 == 0 -> "$hours ч"
        else -> "$hours ч ${minutes % 60} мин"
    }
}

fun formatDistance(meters: Int): String {
    val tens = (meters + 5) / 10 * 10
    if (tens < 1000) return "$tens м"
    val hundreds = (meters + 50) / 100
    return "${hundreds / 10},${hundreds % 10} км"
}

/** Виды мест, которые точнее категории: ключи — теги OSM и виды из Overture. */
private val kindTitles = mapOf(
    "food_court" to "Фуд-корт",
    "diner" to "Закусочная",
    "coffee" to "Кофейня",
    "coffee_shop" to "Кофейня",
    "tea_room" to "Чайная",
    "bubble_tea_shop" to "Бабл-ти",
    "bakery" to "Пекарня",
    "pastry" to "Кондитерская",
    "confectionery" to "Кондитерская",
    "dessert_shop" to "Десерты",
    "ice_cream" to "Мороженое",
    "ice_cream_shop" to "Мороженое",
    "pub" to "Паб",
    "lounge" to "Лаундж",
    "nightclub" to "Ночной клуб",
    "dance_club" to "Ночной клуб",
    "museum" to "Музей",
    "gallery" to "Галерея",
    "art_gallery" to "Галерея",
    "monument" to "Памятник",
    "castle" to "Замок",
    "viewpoint" to "Смотровая площадка",
    "zoo" to "Зоопарк",
    "aquarium" to "Аквариум",
    "theme_park" to "Парк развлечений",
    "place_of_worship" to "Храм или мечеть",
    "atm" to "Банкомат",
    "bureau_de_change" to "Обмен валюты",
    "supermarket" to "Супермаркет",
    "mall" to "Торговый центр",
    "department_store" to "Универмаг",
    "convenience" to "Магазин у дома",
    "marketplace" to "Рынок",
    "spa" to "Спа",
    "hostel" to "Хостел",
    "guest_house" to "Гостевой дом",
    "clinic" to "Клиника",
    "college" to "Колледж",
    "cinema" to "Кинотеатр",
    "theatre" to "Театр",
    "bowling_alley" to "Боулинг",
    "amusement_arcade" to "Игровые автоматы",
    "escape_game" to "Квест",
    "shoes" to "Обувь",
    "mobile_phone" to "Телефоны",
    "computer" to "Компьютеры",
    "florist" to "Цветы",
    "gift" to "Подарки",
    "hairdresser" to "Парикмахерская",
    "dry_cleaning" to "Химчистка",
    "veterinary" to "Ветклиника",
    "pet" to "Зоомагазин",
    "charging_station" to "Зарядка для электромобилей",
    "tyres" to "Шиномонтаж",
    "car_wash" to "Автомойка",
    "kindergarten" to "Детский сад",
    "building" to "Здание",
    "street" to "Улица",
    "residential" to "Жилой комплекс",
    "district" to "Район",
)

/** Что это за место: «Пекарня», «Ресторан». */
internal val Place.kindTitle: String
    get() = kindTitles[kind] ?: when (category) {
        Category.FOOD -> "Ресторан"
        Category.CAFE -> "Кафе"
        Category.FAST_FOOD -> "Фастфуд"
        Category.BAR -> "Бар"
        Category.SIGHT -> "Интересное место"
        Category.MASSAGE -> "Массаж"
        Category.HOTEL -> "Отель"
        Category.SHOP -> "Магазин"
        Category.BANK -> "Банк"
        Category.PARK -> "Парк"
        Category.GYM -> "Фитнес"
        Category.HOSPITAL -> "Больница"
        Category.PHARMACY -> "Аптека"
        Category.UNIVERSITY -> "Вуз"
        Category.ENTERTAINMENT -> "Развлечения"
        Category.PLAYGROUND -> "Детская площадка"
        Category.CLOTHES -> "Магазин одежды"
        Category.ELECTRONICS -> "Магазин электроники"
        Category.GIFTS -> "Цветы и подарки"
        Category.BEAUTY -> "Салон красоты"
        Category.LAUNDRY -> "Прачечная"
        Category.POST -> "Почта"
        Category.PETS -> "Для животных"
        Category.DENTIST -> "Стоматология"
        Category.FUEL -> "Заправка"
        Category.CAR_SERVICE -> "Автосервис"
        Category.TOILET -> "Туалет"
        Category.SCHOOL -> "Школа"
        Category.LIBRARY -> "Библиотека"
        Category.ADDRESS -> "Адрес"
    }

/** «Кафе · проспект Абая, 10» */
val Place.summary: String
    get() = listOfNotNull(kindTitle, address).joinToString(" · ")

/** Откуда место: название и страница источника. У адресов и мест без известного источника — null. */
internal fun placeSource(id: String): Pair<String, String>? = when (id.substringBefore('/')) {
    "node", "way", "relation" -> "OpenStreetMap" to "https://www.openstreetmap.org/$id"
    "overture" -> "Overture Maps" to "https://overturemaps.org"
    "foursquare" -> "Foursquare Open Source Places" to "https://opensource.foursquare.com/os-places/"
    else -> null
}
