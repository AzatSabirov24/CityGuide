package com.ascoding.cityguide.cities

import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.City
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.cos

/** Город из OpenStreetMap со всем, что нужно для импорта. */
data class FoundCity(
    /** [City.id] — объект OSM: R71525 или N1882099475. */
    val city: City,
    val nameEn: String,
    val nameLocal: String,
    val area: BoundingBox,
)

interface CityFinder {
    suspend fun search(query: String): List<FoundCity>

    /** null, если такого города нет. */
    suspend fun find(id: String): FoundCity?
}

/** Поиск городов всего мира. */
class NominatimCityFinder(private val nominatim: NominatimClient) : CityFinder {

    override suspend fun search(query: String): List<FoundCity> =
        nominatim.request("search", "q" to query, "featureType" to "city", "limit" to "10").mapNotNull { it.toCity() }

    override suspend fun find(id: String): FoundCity? =
        nominatim.request("lookup", "osm_ids" to id).firstNotNullOfOrNull { it.toCity() }
}

/** province и state — для городов-регионов вроде Токио. */
internal val cityTypes = setOf("city", "town", "municipality", "province", "state", "village")

/** Токио в OSM — это префектура с островами за тысячу километров: берём только окрестности центра. */
private const val MAX_KM_FROM_CENTER = 25.0
private const val KM_IN_DEGREE = 111.32

@Serializable
internal data class NominatimPlace(
    @SerialName("osm_type") val osmType: String,
    @SerialName("osm_id") val osmId: Long,
    val category: String,
    val type: String,
    val addresstype: String,
    val name: String,
    val lat: Double,
    val lon: Double,
    /** Юг, север, запад, восток. */
    val boundingbox: List<Double>,
    val namedetails: Map<String, String>? = null,
    val address: Map<String, String> = emptyMap(),
) {
    /** null для районов и всего, что не населённый пункт. */
    fun toCity(): FoundCity? {
        val country = address["country"]
        if (category !in setOf("place", "boundary") || addresstype !in cityTypes) return null
        if (name.isBlank() || country == null || boundingbox.size != 4) return null

        // Область отличает Лондон в Онтарио от столицы
        val region = address["state"]?.takeIf { it != name }
        val (south, north, west, east) = boundingbox
        val latMargin = MAX_KM_FROM_CENTER / KM_IN_DEGREE
        val lonMargin = latMargin / cos(lat * PI / 180)
        return FoundCity(
            city = City(
                id = "${osmType.first().uppercase()}$osmId",
                name = name,
                country = listOfNotNull(region, country).joinToString(", "),
                lat = lat,
                lon = lon,
                available = false,
            ),
            nameEn = namedetails?.get("name:en") ?: name,
            nameLocal = namedetails?.get("name") ?: name,
            area = BoundingBox(
                minLon = maxOf(west, lon - lonMargin, -180.0),
                minLat = maxOf(south, lat - latMargin),
                maxLon = minOf(east, lon + lonMargin, 180.0),
                maxLat = minOf(north, lat + latMargin),
            ),
        )
    }
}
