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
    @SerialName("food")
    FOOD,

    @SerialName("cafe")
    CAFE,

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
