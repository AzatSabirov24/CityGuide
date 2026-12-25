package com.ascoding.cityguide.places

import com.ascoding.cityguide.cities.NominatimClient
import com.ascoding.cityguide.cities.NominatimPlace
import com.ascoding.cityguide.cities.cityTypes
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import java.util.Collections

interface AddressFinder {
    /**
     * Дома, улицы, жилые комплексы и районы внутри [area]: места категории [Category.ADDRESS].
     * [withOrganizations] — ещё и организации с таким названием, если в нашей базе ничего нет.
     */
    suspend fun search(query: String, area: BoundingBox, withOrganizations: Boolean): List<Place>

    /** Здание, на которое нажали на карте. */
    suspend fun findBuilding(point: GeoPoint): Place
}

class NominatimAddressFinder(private val nominatim: NominatimClient) : AddressFinder {

    /** Смена радиуса повторяет тот же запрос, а правила Nominatim просят не спрашивать дважды. */
    private val cache = Collections.synchronizedMap(
        object : LinkedHashMap<Pair<String, BoundingBox>, List<NominatimPlace>>(16, 0.75f, true) {
            override fun removeEldestEntry(eldest: Map.Entry<Pair<String, BoundingBox>, List<NominatimPlace>>) =
                size > CACHE_SIZE
        },
    )

    override suspend fun search(query: String, area: BoundingBox, withOrganizations: Boolean): List<Place> {
        val text = normalizeAddress(query)
        if (text.isEmpty()) return emptyList()
        val found = cache[text to area] ?: nominatim.request(
            "search",
            "q" to text,
            "viewbox" to area.toQueryValue(),
            "bounded" to "1",
            // Максимум: первыми часто идут остановки и магазины, а их мы отбрасываем
            "limit" to "40",
        ).also { cache[text to area] = it }
        return toAddresses(found, text, withOrganizations)
    }

    override suspend fun findBuilding(point: GeoPoint): Place = nominatim.reverse(point).toBuilding(point)

    private companion object {
        const val CACHE_SIZE = 500
    }
}

/** Nominatim не понимает сокращений и слов «дом» и «микрорайон»: с ними не находится ничего. */
private val addressWords = listOf(
    "пр|просп|пр-т|пр-кт" to "проспект",
    "ул" to "улица",
    "пер" to "переулок",
    "б-р|бул" to "бульвар",
    """мкр|мкрн|м-н|микрорайон|г(?=\.)|(?:д|дом)(?=\.?\s*\d)""" to "",
).map { (words, full) ->
    // После точки пробела может не быть: «ул.Гоголя»
    Regex("""(?<![\p{L}\d-])(?:$words)(?:\.|(?![\p{L}\d-]))""", RegexOption.IGNORE_CASE) to full
}

internal fun normalizeAddress(query: String): String =
    addressWords.fold(query) { text, (pattern, word) -> pattern.replace(text, " $word ") }
        .replace(Regex("""\s+"""), " ").replace(" ,", ",").trim(' ', ',')

/** В одном доме десяток организаций, а улица разбита на куски: показываем их один раз. */
private const val SAME_HOUSE_METERS = 300

internal fun toAddresses(found: List<NominatimPlace>, query: String, withOrganizations: Boolean): List<Place> =
    found.mapNotNull { source -> source.toAddress(query, withOrganizations)?.let { (source.houseAddress ?: it.name) to it } }
        .fold(emptyList<Pair<String, Place>>()) { list, (key, place) ->
            val known = list.any { (otherKey, other) ->
                otherKey == key && (place.kind == "street" || other.distanceMetersTo(place) < SAME_HOUSE_METERS)
            }
            if (known) list else list + (key to place)
        }
        .map { it.second }

private fun Place.distanceMetersTo(other: Place) = GeoPoint(lat, lon).distanceMetersTo(GeoPoint(other.lat, other.lon))

private val NominatimPlace.district: String?
    get() = listOf("neighbourhood", "suburb", "village", "town").firstNotNullOfOrNull(address::get)

private val NominatimPlace.houseAddress: String?
    get() = address["house_number"]?.let { listOfNotNull(address["road"] ?: district, it).joinToString(", ") }

private fun NominatimPlace.toAddress(query: String, withOrganizations: Boolean): Place? {
    val district = district
    val houseAddress = houseAddress
    val road = address["road"]
    val house = address["house_number"]

    fun place(name: String, address: String?, kind: String) =
        Place("$osmType/$osmId", name, Category.ADDRESS, lat, lon, address = address?.takeIf { it != name }, kind = kind)

    return when {
        category == "building" || category == "place" && type == "house" ->
            (name.ifBlank { null } ?: houseAddress)?.let { place(it, if (name.isBlank()) district else houseAddress, "building") }
        category == "highway" -> if (name.isNotBlank() && name == road) place(name, district, "street") else null
        category == "landuse" -> if (name.isNotBlank()) place(name, houseAddress ?: road, type) else null
        category == "place" || category == "boundary" ->
            if (name.isNotBlank() && addresstype !in cityTypes) place(name, null, "district") else null
        // Самого дома в ответе может не быть, но у организации в нём есть адрес
        houseAddress != null && house.orEmpty().lowercase() in query.lowercase().split(' ', ',') ->
            place(houseAddress, district, "building")
        withOrganizations && name.contains(query, ignoreCase = true) -> place(name, houseAddress ?: road, "building")
        else -> null
    }
}

/** Адрес бывает не контуром дома, а отдельной точкой внутри него или у входа. */
private const val ADDRESS_NODE_METERS = 30

/**
 * Nominatim знает только здания с адресом или названием, а вместо остальных отдаёт соседние:
 * чужой адрес за свой не выдаём.
 */
internal fun NominatimPlace.toBuilding(point: GeoPoint): Place {
    val isNode = osmType == "node"
    // У точки внутри дома может быть название магазина, а нажали на дом
    val ownName = name.takeIf { it.isNotBlank() && !isNode }
    val isHere = when {
        houseAddress == null && (category != "building" || ownName == null) -> false
        isNode -> point.distanceMetersTo(GeoPoint(lat, lon)) <= ADDRESS_NODE_METERS
        else -> {
            val (south, north, west, east) = boundingbox
            point.lat in south..north && point.lon in west..east
        }
    }
    if (isHere) {
        return Place(
            "$osmType/$osmId", ownName ?: houseAddress!!, Category.ADDRESS, lat, lon,
            address = if (ownName != null) houseAddress else district, kind = "building",
        )
    }
    val nearest = houseAddress ?: address["road"]
    return Place(
        "point/${point.toQueryValue()}", "Здание без адреса", Category.ADDRESS, point.lat, point.lon,
        address = nearest?.let { "рядом: $it" } ?: district, kind = "building",
    )
}
