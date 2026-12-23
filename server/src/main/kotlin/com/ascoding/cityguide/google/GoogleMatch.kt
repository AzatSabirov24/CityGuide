package com.ascoding.cityguide.google

import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place

/** Дальше — уже соседний филиал или однофамилец. */
internal const val MAX_METERS = 200

/** Ближайшее место с тем же названием; null, если такого нет: чужой рейтинг хуже, чем никакого. */
internal fun List<GooglePlace>.matching(place: Place): GooglePlace? {
    val point = GeoPoint(place.lat, place.lon)
    return filter { isSameName(place.name, it.displayName.text) }
        .map { it to point.distanceMetersTo(GeoPoint(it.location.latitude, it.location.longitude)) }
        .filter { (_, meters) -> meters <= MAX_METERS }
        .minByOrNull { (_, meters) -> meters }?.first
}

/**
 * Каждому слову короткого названия нужна пара в длинном: «Halyk Bank» и «Халык банк» — одно место,
 * «Аптека» и «Аптека Садыхан» — нет, потому что общие слова не считаются.
 */
internal fun isSameName(a: String, b: String): Boolean {
    val (short, long) = listOf(words(a), words(b)).sortedBy { it.size }
    if (short.isEmpty()) return false
    // «Do.Star» и «DOSTAR»
    if (short.joinToString("") == long.joinToString("")) return true
    return short.all { word -> long.any { isSimilar(word, it) } }
}

private fun words(name: String): List<String> =
    name.lowercase().map { latin[it] ?: it.toString() }.joinToString("")
        .split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() && it !in commonWords }

/** В длинных словах прощаем опечатки и разную транслитерацию, а «15» и «51» — разные школы. */
private fun isSimilar(a: String, b: String): Boolean =
    a == b || minOf(a.length, b.length) > 3 && a.none(Char::isDigit) &&
        distance(a, b) <= maxOf(a.length, b.length) / 4

/** Расстояние Левенштейна. */
private fun distance(a: String, b: String): Int {
    var row = IntArray(b.length + 1) { it }
    a.forEachIndexed { i, char ->
        val next = IntArray(b.length + 1)
        next[0] = i + 1
        for (j in b.indices) {
            next[j + 1] = minOf(next[j] + 1, row[j + 1] + 1, row[j] + if (char == b[j]) 0 else 1)
        }
        row = next
    }
    return row.last()
}

private val latin: Map<Char, String> =
    ("а a б b в v г g д d е e ё e ж zh з z и i й i к k л l м m н n о o п p р r с s т t у u ф f х h ц c ч ch ш sh щ sh " +
        "ы y э e ю u я a қ k ғ g ң n ө o ұ u ү u һ h і i ә a ñ n é e š s ş s ı i ö o ü u ä a")
        .split(' ').chunked(2).associate { (from, to) -> from.single() to to } + mapOf('ь' to "", 'ъ' to "")

/** После транслитерации. Что это за место, а не как называется. */
private val commonWords = (
    "apteka pharmacy kafe cafe kofe coffee kofeina restoran restaurant bar pub grill bank bankomat atm magazin market " +
        "supermarket minimarket otel hotel hostel gostinica salon spa massazh massage fitnes fitness gym klinika clinic " +
        "bolnica centr center centre park shkola universitet university almaty the and i v na"
    ).split(' ').toSet()
