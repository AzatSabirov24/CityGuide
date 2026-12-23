package com.ascoding.cityguide.places

import com.ascoding.cityguide.cities.CitiesRepository
import com.ascoding.cityguide.cities.CityImportSource
import com.ascoding.cityguide.cities.FoundCity
import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place

/** Репозитории в памяти для тестов маршрутов: проверяем HTTP-слой без базы. */
class FakePlacesRepository(
    private val placesByCity: MutableMap<String, List<Place>> = mutableMapOf("almaty" to samplePlaces),
) : PlacesRepository {

    override suspend fun getPlaces(query: PlacesQuery): List<Place> =
        placesByCity[query.cityId].orEmpty()
            .filter { query.categories?.contains(it.category) ?: true }
            .filter { it.name.contains(query.text.orEmpty(), ignoreCase = true) }
            .filter { place ->
                val bbox = query.bbox ?: return@filter true
                place.lon in bbox.minLon..bbox.maxLon && place.lat in bbox.minLat..bbox.maxLat
            }
            .filter { place ->
                val near = query.near ?: return@filter true
                near.center.distanceMetersTo(GeoPoint(place.lat, place.lon)) <= near.radiusMeters
            }
            .take(query.limit)

    override suspend fun findPlace(id: String): Place? = placesByCity.values.flatten().find { it.id == id }

    override suspend fun replaceCityPlaces(cityId: String, places: List<Place>): Int {
        val old = placesByCity[cityId].orEmpty()
        placesByCity[cityId] = places
        return old.count { o -> places.none { it.id == o.id } }
    }

    companion object {
        val samplePlaces = listOf(
            Place("node/1", "Кофейня", Category.CAFE, 43.238, 76.945, "пр. Абая, 1"),
            Place("node/2", "Чайхана", Category.FOOD, 43.240, 76.950),
            Place("node/3", "Аптека", Category.PHARMACY, 43.250, 76.930),
            Place("way/4", "Больница", Category.HOSPITAL, 43.220, 76.900),
            Place("way/5", "Университет", Category.UNIVERSITY, 43.225, 76.920),
        )
    }
}

class FakeCitiesRepository(
    private val cities: List<City> = sampleCities,
) : CitiesRepository {

    override suspend fun getCities(query: String?): List<City> =
        cities.filter { query.isNullOrBlank() || it.name.contains(query, ignoreCase = true) }

    override suspend fun findArea(cityId: String): BoundingBox? =
        cities.find { it.id == cityId }?.let { BoundingBox(it.lon, it.lat, it.lon, it.lat) }

    override suspend fun findImported(cityId: String): City? = cities.find { it.id == cityId }

    override suspend fun add(found: FoundCity, nameLanguages: List<String>) = Unit

    override suspend fun getImportSources(): List<CityImportSource> = emptyList()

    override suspend fun markImported(cityId: String) = Unit

    companion object {
        val sampleCities = listOf(
            City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897),
            City("bangkok", "Бангкок", "Таиланд", 13.7563, 100.5018),
        )
    }
}
