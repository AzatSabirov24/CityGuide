package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place

interface PlacesRepository {
    fun getPlaces(category: Category?): List<Place>
}

/**
 * Тестовые данные в памяти. Позже заменится реализацией
 * на PostgreSQL + PostGIS с импортом мест из OpenStreetMap.
 */
class InMemoryPlacesRepository(
    private val places: List<Place> = samplePlaces,
) : PlacesRepository {
    override fun getPlaces(category: Category?): List<Place> =
        if (category == null) places else places.filter { it.category == category }
}

private val samplePlaces = listOf(
    Place("food-1", "Столовая №1", Category.FOOD, 55.7539, 37.6208, "ул. Тверская, 1"),
    Place("food-2", "Пельменная на Арбате", Category.FOOD, 55.7494, 37.5912, "ул. Арбат, 25"),
    Place("cafe-1", "Кофейня «Зерно»", Category.CAFE, 55.7601, 37.6186, "Камергерский пер., 5"),
    Place("cafe-2", "Чайная «Самовар»", Category.CAFE, 55.7570, 37.6337, "ул. Маросейка, 7"),
    Place("cafe-3", "Блинная у парка", Category.CAFE, 55.7314, 37.6033, "ул. Крымский Вал, 9"),
    Place("hospital-1", "Городская больница №1", Category.HOSPITAL, 55.7260, 37.6130, "Ленинский пр., 8"),
    Place("hospital-2", "Детская поликлиника", Category.HOSPITAL, 55.7702, 37.6050, "ул. Садовая, 12"),
    Place("pharmacy-1", "Аптека 24", Category.PHARMACY, 55.7580, 37.6150, "ул. Тверская, 10"),
    Place("pharmacy-2", "Аптека у метро", Category.PHARMACY, 55.7425, 37.6290, "ул. Пятницкая, 3"),
    Place("university-1", "Государственный университет", Category.UNIVERSITY, 55.7033, 37.5302, "Ленинские горы, 1"),
    Place("university-2", "Технический институт", Category.UNIVERSITY, 55.7655, 37.6857, "2-я Бауманская, 5"),
)
