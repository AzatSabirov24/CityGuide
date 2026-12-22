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

    @SerialName("bar")
    BAR,

    /** Достопримечательности и музеи. */
    @SerialName("sight")
    SIGHT,

    /** Массаж и спа. */
    @SerialName("massage")
    MASSAGE,

    @SerialName("hotel")
    HOTEL,

    /** Супермаркеты и торговые центры. */
    @SerialName("shop")
    SHOP,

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
    UNIVERSITY;

    /** Значение из [SerialName]: единый источник имени для JSON и URL. */
    val apiName: String
        get() = serializer().descriptor.getElementName(ordinal)

    companion object {
        fun fromApiName(value: String): Category? = entries.firstOrNull { it.apiName == value }
    }
}
