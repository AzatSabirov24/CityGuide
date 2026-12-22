package com.ascoding.cityguide.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Маршрут между двумя точками; [points] — линия от начала до конца. */
@Serializable
data class Route(
    val distanceMeters: Int,
    val durationSeconds: Int,
    val points: List<GeoPoint>,
)

@Serializable
enum class TravelMode {
    @SerialName("foot")
    FOOT,

    @SerialName("car")
    CAR;

    val apiName: String
        get() = serializer().descriptor.getElementName(ordinal)

    companion object {
        fun fromApiName(value: String): TravelMode? = entries.firstOrNull { it.apiName == value }
    }
}
