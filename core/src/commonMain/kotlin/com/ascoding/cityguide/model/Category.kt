package com.ascoding.cityguide.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Категория места. Общая для клиента и сервера.
 *
 * [SerialName] фиксирует значение в JSON и в query-параметрах,
 * чтобы переименование enum-константы не ломало API.
 */
@Serializable
enum class Category {
    /** Рестораны и фуд-корты. */
    @SerialName("food")
    FOOD,

    @SerialName("cafe")
    CAFE,

    @SerialName("fast_food")
    FAST_FOOD,

    /** Бары, пабы и ночные клубы. */
    @SerialName("bar")
    BAR,

    /** Достопримечательности, музеи и храмы. */
    @SerialName("sight")
    SIGHT,

    /** Массаж и спа. */
    @SerialName("massage")
    MASSAGE,

    @SerialName("hotel")
    HOTEL,

    /** Супермаркеты, магазины у дома, рынки и торговые центры. */
    @SerialName("shop")
    SHOP,

    /** Банки, банкоматы и обмен валюты. */
    @SerialName("bank")
    BANK,

    @SerialName("park")
    PARK,

    @SerialName("gym")
    GYM,

    @SerialName("hospital")
    HOSPITAL,

    @SerialName("pharmacy")
    PHARMACY,

    @SerialName("university")
    UNIVERSITY,

    /** Кинотеатры, театры, боулинг и квесты. */
    @SerialName("entertainment")
    ENTERTAINMENT,

    @SerialName("playground")
    PLAYGROUND,

    /** Одежда и обувь. */
    @SerialName("clothes")
    CLOTHES,

    /** Электроника, телефоны и компьютеры. */
    @SerialName("electronics")
    ELECTRONICS,

    /** Цветы и подарки. */
    @SerialName("gifts")
    GIFTS,

    /** Парикмахерские и салоны красоты. */
    @SerialName("beauty")
    BEAUTY,

    /** Прачечные и химчистки. */
    @SerialName("laundry")
    LAUNDRY,

    @SerialName("post")
    POST,

    /** Ветклиники и зоомагазины. */
    @SerialName("pets")
    PETS,

    @SerialName("dentist")
    DENTIST,

    /** Заправки и зарядки для электромобилей. */
    @SerialName("fuel")
    FUEL,

    /** Автосервисы, шиномонтаж и мойки. */
    @SerialName("car_service")
    CAR_SERVICE,

    @SerialName("toilet")
    TOILET,

    /** Школы и детские сады. */
    @SerialName("school")
    SCHOOL,

    @SerialName("library")
    LIBRARY,

    /** Дома, улицы и районы: в базе их нет, они приходят только из поиска. */
    @SerialName("address")
    ADDRESS;

    /** Значение из [SerialName]: единый источник имени для JSON и URL. */
    val apiName: String
        get() = serializer().descriptor.getElementName(ordinal)

    companion object {
        fun fromApiName(value: String): Category? = entries.firstOrNull { it.apiName == value }
    }
}
