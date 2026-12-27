package com.ascoding.cityguide.model

import kotlinx.serialization.Serializable

@Serializable
data class City(
    val id: String,
    val name: String,
    val country: String,
    /** Центр города: начальное положение карты. */
    val lat: Double,
    val lon: Double,
    /** false — найден в OpenStreetMap, но его места ещё не загружены на сервер. */
    val available: Boolean = true,
    val nameLocal: String? = null,
)
