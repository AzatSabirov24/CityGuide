package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import java.text.Normalizer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot

/** На таком расстоянии одинаковые названия — одно и то же место: точки в источниках расходятся. */
private const val SAME_PLACE_METERS = 150.0

/** Безымянная точка OSM так близко к месту того же вида — скорее всего, оно и есть. */
private const val UNNAMED_PLACE_METERS = 40.0
private const val MIN_SIMILARITY = 0.75
private const val METERS_IN_DEGREE = 111_320.0

/** Чуть больше [SAME_PLACE_METERS] и по широте, и по долготе (до 60-й параллели). */
private const val CELL_DEGREES = 0.003

/**
 * Дополняет [base] местами из [extra]. Если место уже есть, берёт из [extra] только
 * недостающие контакты. Дубли внутри [extra] тоже склеиваются, важные должны идти первыми.
 */
internal fun mergePlaces(base: List<Place>, extra: List<Place>, isUnnamed: (Place) -> Boolean): List<Place> {
    val result = base.toMutableList()
    val names = base.mapTo(mutableListOf()) { nameKey(it.name) }
    val grid = HashMap<Pair<Int, Int>, MutableList<Int>>()
    result.forEachIndexed { index, place -> grid.getOrPut(place.cell()) { mutableListOf() } += index }
    val replaced = mutableSetOf<Int>()

    for (place in extra) {
        val name = nameKey(place.name)
        val (row, column) = place.cell()
        val nearby = (-1..1).flatMap { dr -> (-1..1).flatMap { dc -> grid[row + dr to column + dc].orEmpty() } }

        val same = nearby.firstOrNull {
            !isUnnamed(result[it]) && sameKind(result[it].category, place.category) &&
                distance(result[it], place) <= SAME_PLACE_METERS && similar(names[it], name)
        }
        if (same != null) {
            result[same] = result[same].withContactsOf(place)
            continue
        }
        nearby.filterTo(replaced) {
            isUnnamed(result[it]) && result[it].category == place.category &&
                distance(result[it], place) <= UNNAMED_PLACE_METERS
        }
        grid.getOrPut(row to column) { mutableListOf() } += result.size
        result += place
        names += name
    }
    return result.filterIndexed { index, _ -> index !in replaced }
}

private fun Place.cell() = floor(lat / CELL_DEGREES).toInt() to floor(lon / CELL_DEGREES).toInt()

private fun Place.withContactsOf(other: Place) = copy(
    address = address ?: other.address,
    phone = phone ?: other.phone,
    website = website ?: other.website,
    instagram = instagram ?: other.instagram,
    cuisine = cuisine ?: other.cuisine,
    whatsapp = whatsapp ?: other.whatsapp,
    telegram = telegram ?: other.telegram,
)

private fun distance(a: Place, b: Place): Double = hypot(
    (a.lat - b.lat) * METERS_IN_DEGREE,
    (a.lon - b.lon) * METERS_IN_DEGREE * cos(a.lat * PI / 180),
)

private val eating = setOf(Category.FOOD, Category.CAFE, Category.FAST_FOOD, Category.BAR)

/** Один источник зовёт место кафе, другой — рестораном. А кафе при отеле — отдельное место. */
private fun sameKind(a: Category, b: Category) = a == b || (a in eating && b in eating)

private const val CYRILLIC = "абвгдезийклмнопрстуфхыэқғңөұүһәі"
private const val LATIN = "abvgdeziiklmnoprstufhyekgnouuhai"
private val latinPairs = mapOf(
    'ж' to "zh", 'ц' to "ts", 'ч' to "ch", 'ш' to "sh", 'щ' to "sh", 'ю' to "yu", 'я' to "ya", 'ъ' to "", 'ь' to "", 'đ' to "d",
)
private val genericWords = setOf(
    "kafe", "cafe", "coffee", "kofe", "kofeinya", "restoran", "restaurant", "bar", "pab", "pub", "lounge",
    "pekarnya", "bakery", "hotel", "otel", "gostinitsa", "hostel", "apteka", "almaty",
    "bangkok", "hanoi", "quan", "nha", "hang", "ca", "phe",
)

private val diacritics = Regex("""\p{InCombiningDiacriticalMarks}+""")

/** Название без регистра, алфавита и общих слов: «Кафе Нават» и «Navat» дают navat. */
internal fun nameKey(name: String): String {
    // Диакритика латиницы и кириллицы отбрасывается: «Phở» → pho, «ё» → е; тайские знаки остаются
    val plain = Normalizer.normalize(name.lowercase(), Normalizer.Form.NFD).replace(diacritics, "")
    val latin = buildString {
        for (char in plain) {
            val index = CYRILLIC.indexOf(char)
            append(if (index >= 0) LATIN[index].toString() else latinPairs[char] ?: char.toString())
        }
    }
    val words = latin.split(Regex("""[^\p{L}\p{M}\p{N}]+""")).filter(String::isNotEmpty)
    return words.filterNot(genericWords::contains).ifEmpty { words }.joinToString("")
}

private fun similar(a: String, b: String): Boolean {
    if (a == b) return true
    val (short, long) = if (a.length <= b.length) a to b else b to a
    if (short.length < 4) return false
    return short in long || 1 - editDistance(short, long).toDouble() / long.length >= MIN_SIMILARITY
}

/** Расстояние Левенштейна. */
private fun editDistance(a: String, b: String): Int {
    var previous = IntArray(b.length + 1) { it }
    for (i in a.indices) {
        val current = IntArray(b.length + 1)
        current[0] = i + 1
        for (j in b.indices) {
            current[j + 1] = minOf(current[j] + 1, previous[j + 1] + 1, previous[j] + if (a[i] == b[j]) 0 else 1)
        }
        previous = current
    }
    return previous[b.length]
}
