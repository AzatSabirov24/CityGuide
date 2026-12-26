package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.Category

/** Разделы на экране выбора категорий. */
enum class FilterGroup(val title: String) {
    EAT("Еда и напитки"),
    LEISURE("Досуг"),
    SHOPPING("Покупки"),
    SERVICES("Услуги"),
    HEALTH("Здоровье"),
    TRANSPORT("Авто"),
    STUDY("Учёба"),
}

/**
 * Чипсы на карте: какие из них видны, пользователь выбирает в профиле.
 * Порядок здесь — это порядок на экране, а имена хранятся на устройстве, поэтому их нельзя менять.
 */
enum class PlaceFilter(val title: String, val group: FilterGroup?, vararg categories: Category) {
    /** Места с устройства, а не с сервера: это звёздочка в строке поиска, а не чипс. */
    FAVORITES("Избранное", null),
    EAT("Еда", FilterGroup.EAT, Category.CAFE, Category.FOOD, Category.FAST_FOOD),
    CAFE("Кафе", FilterGroup.EAT, Category.CAFE),
    RESTAURANT("Рестораны", FilterGroup.EAT, Category.FOOD),
    FAST_FOOD("Фастфуд", FilterGroup.EAT, Category.FAST_FOOD),
    BAR("Бары", FilterGroup.EAT, Category.BAR),
    SIGHT("Интересное", FilterGroup.LEISURE, Category.SIGHT),
    ENTERTAINMENT("Развлечения", FilterGroup.LEISURE, Category.ENTERTAINMENT),
    PARK("Парки", FilterGroup.LEISURE, Category.PARK),
    PLAYGROUND("Детские площадки", FilterGroup.LEISURE, Category.PLAYGROUND),
    GYM("Фитнес", FilterGroup.LEISURE, Category.GYM),
    SHOP("Магазины", FilterGroup.SHOPPING, Category.SHOP),
    CLOTHES("Одежда", FilterGroup.SHOPPING, Category.CLOTHES),
    ELECTRONICS("Электроника", FilterGroup.SHOPPING, Category.ELECTRONICS),
    GIFTS("Цветы и подарки", FilterGroup.SHOPPING, Category.GIFTS),
    MONEY("Деньги", FilterGroup.SERVICES, Category.BANK),
    HOTEL("Отели", FilterGroup.SERVICES, Category.HOTEL),
    BEAUTY("Красота", FilterGroup.SERVICES, Category.BEAUTY),
    LAUNDRY("Прачечные", FilterGroup.SERVICES, Category.LAUNDRY),
    POST("Почта", FilterGroup.SERVICES, Category.POST),
    PETS("Для животных", FilterGroup.SERVICES, Category.PETS),
    TOILET("Туалеты", FilterGroup.SERVICES, Category.TOILET),
    PHARMACY("Аптеки", FilterGroup.HEALTH, Category.PHARMACY),
    HOSPITAL("Больницы", FilterGroup.HEALTH, Category.HOSPITAL),
    DENTIST("Стоматологии", FilterGroup.HEALTH, Category.DENTIST),
    MASSAGE("Массаж", FilterGroup.HEALTH, Category.MASSAGE),
    FUEL("Заправки", FilterGroup.TRANSPORT, Category.FUEL),
    CAR_SERVICE("Автосервисы", FilterGroup.TRANSPORT, Category.CAR_SERVICE),
    SCHOOL("Школы и сады", FilterGroup.STUDY, Category.SCHOOL),
    UNIVERSITY("Вузы", FilterGroup.STUDY, Category.UNIVERSITY),
    LIBRARY("Библиотеки", FilterGroup.STUDY, Category.LIBRARY);

    val categories: List<Category> = categories.toList()
}
