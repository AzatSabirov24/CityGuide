package com.ascoding.cityguide.feature.places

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

private val cuisineNames = mapOf(
    "american" to "американская", "arab" to "арабская", "asian" to "азиатская", "bakery" to "выпечка",
    "barbecue" to "барбекю", "breakfast" to "завтраки", "burger" to "бургеры", "cake" to "торты",
    "chicken" to "курица", "chinese" to "китайская", "coffee_shop" to "кофейня", "dessert" to "десерты",
    "fish" to "рыба", "french" to "французская", "georgian" to "грузинская", "grill" to "гриль",
    "ice_cream" to "мороженое", "indian" to "индийская", "international" to "интернациональная",
    "italian" to "итальянская", "japanese" to "японская", "kazakh" to "казахская", "kebab" to "кебаб",
    "korean" to "корейская", "local" to "местная", "noodle" to "лапша", "pizza" to "пицца",
    "regional" to "местная", "russian" to "русская", "sandwich" to "сэндвичи", "seafood" to "морепродукты",
    "steak_house" to "стейки", "sushi" to "суши", "tea" to "чай", "thai" to "тайская",
    "turkish" to "турецкая", "uyghur" to "уйгурская", "uzbek" to "узбекская",
    "vegetarian" to "вегетарианская", "vietnamese" to "вьетнамская",
)

/** Незнакомые значения показываем как есть: их в OSM сотни. */
internal fun formatCuisine(value: String): String =
    value.split(';').map(String::trim).filter(String::isNotEmpty)
        .map { cuisineNames[it.lowercase()] ?: it.replace('_', ' ') }
        .distinct()
        .joinToString(", ")
        .replaceFirstChar(Char::uppercase)

/** Округляем вверх: лучше прийти раньше. */
internal fun formatDuration(seconds: Int): String {
    val minutes = ((seconds + 59) / 60).coerceAtLeast(1)
    val hours = minutes / 60
    return when {
        hours == 0 -> "$minutes мин"
        minutes % 60 == 0 -> "$hours ч"
        else -> "$hours ч ${minutes % 60} мин"
    }
}

internal fun formatDistance(meters: Int): String {
    val tens = (meters + 5) / 10 * 10
    if (tens < 1000) return "$tens м"
    val hundreds = (meters + 50) / 100
    return "${hundreds / 10},${hundreds % 10} км"
}
