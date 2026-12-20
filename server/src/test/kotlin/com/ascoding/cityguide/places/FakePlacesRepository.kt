package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place

/** Репозиторий в памяти для тестов маршрутов: проверяем HTTP-слой без базы. */
class FakePlacesRepository(
    private var places: List<Place> = samplePlaces,
) : PlacesRepository {

    override suspend fun getPlaces(category: Category?, limit: Int): List<Place> =
        places.filter { category == null || it.category == category }.take(limit)

    override suspend fun replaceAll(places: List<Place>): Int {
        val removed = this.places.count { old -> places.none { it.id == old.id } }
        this.places = places
        return removed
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
