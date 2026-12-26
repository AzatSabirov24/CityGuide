package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.cuisineNames

/** Основы слов, по которым узнаём вид места в запросе: «больница», «больницы», «вузы». */
private val categoryStems: Map<Category, List<String>> = mapOf(
    Category.FOOD to listOf("ресторан", "еда", "поесть", "restaurant"),
    Category.CAFE to listOf("кафе", "кофе", "кофейн", "cafe", "coffee"),
    Category.FAST_FOOD to listOf("фастфуд", "фаст фуд", "фаст-фуд", "fast food"),
    Category.BAR to listOf("бар", "паб", "bar", "pub"),
    Category.SIGHT to listOf("достопримечательност", "интересно", "музе", "памятник", "галере", "museum", "sight"),
    Category.MASSAGE to listOf("массаж", "спа", "massage", "spa"),
    Category.HOTEL to listOf("отел", "гостиниц", "хостел", "hotel", "hostel"),
    Category.SHOP to listOf("супермаркет", "магазин", "продукт", "торговый центр", "торговые центры", "тц", "трц", "mall"),
    Category.BANK to listOf("банк", "bank"),
    Category.PARK to listOf("парк", "сквер", "park"),
    Category.GYM to listOf("фитнес", "спортзал", "тренажерн", "gym", "fitness"),
    Category.HOSPITAL to listOf("больниц", "клиник", "поликлиник", "госпитал", "врач", "hospital", "clinic"),
    Category.PHARMACY to listOf("аптек", "лекарств", "pharmacy"),
    Category.UNIVERSITY to listOf("вуз", "университет", "институт", "колледж", "академи", "university", "college"),
    Category.ENTERTAINMENT to listOf("развлечени", "кино", "кинотеатр", "театр", "боулинг", "квест", "cinema", "theatre"),
    Category.PLAYGROUND to listOf("детская площадк", "детские площадк", "playground"),
    Category.CLOTHES to listOf("одежд", "обув", "clothes", "shoes"),
    Category.ELECTRONICS to listOf("электроник", "electronics"),
    Category.GIFTS to listOf("цвет", "подар", "flowers", "gifts"),
    Category.BEAUTY to listOf("салон красоты", "салоны красоты", "парикмахерск", "барбершоп", "beauty"),
    Category.LAUNDRY to listOf("прачечн", "химчистк", "laundry"),
    Category.POST to listOf("почт", "post office"),
    Category.PETS to listOf("ветклиник", "ветеринар", "зоомагазин", "vet"),
    Category.DENTIST to listOf("стоматолог", "зубн", "dentist"),
    Category.FUEL to listOf("заправк", "азс", "бензин", "gas station"),
    Category.CAR_SERVICE to listOf("автосервис", "шиномонтаж", "автомойк", "car wash"),
    Category.TOILET to listOf("туалет", "toilet", "wc"),
    Category.SCHOOL to listOf("школ", "детский сад", "детские сады", "school"),
    Category.LIBRARY to listOf("библиотек", "library"),
)

/** Самые длинные русские окончания: «больниц-ами», «парк-ами». Дальше уже другое слово: «бар-бершоп». */
private const val MAX_ENDING = 3

private fun normalize(text: String) = text.trim().lowercase().replace('ё', 'е')

/** Виды мест, которые назвал пользователь; пусто, если он ищет что-то по названию. */
internal fun categoriesFor(query: String): List<Category> {
    val text = normalize(query)
    return categoryStems.filterValues { stems ->
        stems.any { stem ->
            val ending = text.removePrefix(stem)
            text.startsWith(stem) && ending.length <= MAX_ENDING && ending.all(Char::isLetter)
        }
    }.keys.toList()
}

/** Кухни в обозначениях OSM: «пицца» → pizza. */
internal fun cuisinesFor(query: String): List<String> {
    val text = normalize(query)
    return cuisineNames.filterValues { normalize(it) == text }.keys.toList()
}

/** «Аптеки», «пицца»: ищут не адрес. */
internal fun isPlaceType(query: String) = categoriesFor(query).isNotEmpty() || cuisinesFor(query).isNotEmpty()
