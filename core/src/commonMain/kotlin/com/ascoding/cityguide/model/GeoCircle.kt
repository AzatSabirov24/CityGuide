package com.ascoding.cityguide.model

import kotlinx.serialization.Serializable
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Serializable
data class GeoPoint(val lat: Double, val lon: Double) {
    init {
        require(lon in -180.0..180.0) { "Longitude must be in -180..180" }
        require(lat in -90.0..90.0) { "Latitude must be in -90..90" }
    }

    /** Расстояние по поверхности Земли (формула гаверсинусов), погрешность до ~0,5%. */
    fun distanceMetersTo(other: GeoPoint): Double {
        fun rad(degrees: Double) = degrees * PI / 180
        val a = sin(rad(other.lat - lat) / 2).pow(2) +
            cos(rad(lat)) * cos(rad(other.lat)) * sin(rad(other.lon - lon) / 2).pow(2)
        return 2 * EARTH_RADIUS_METERS * asin(sqrt(a.coerceAtMost(1.0)))
    }

    /** `lon,lat`: сначала долгота, как и в [BoundingBox]. */
    fun toQueryValue(): String = "$lon,$lat"

    companion object {
        private const val EARTH_RADIUS_METERS = 6_371_000.0

        /** null, если строка не является корректной точкой. */
        fun parseOrNull(value: String): GeoPoint? {
            val (lon, lat) = value.split(",").map { it.trim().toDoubleOrNull() ?: return null }
                .takeIf { it.size == 2 } ?: return null
            return runCatching { GeoPoint(lat, lon) }.getOrNull()
        }
    }
}

/**
 * Круг для поиска «в радиусе». В query-параметре передаётся как `lon,lat,radiusMeters`:
 * сначала долгота, как и в [BoundingBox].
 */
data class GeoCircle(val center: GeoPoint, val radiusMeters: Int) {
    init {
        require(radiusMeters in 1..MAX_RADIUS_METERS) { "Radius must be in 1..$MAX_RADIUS_METERS" }
    }

    fun toQueryValue(): String = "${center.lon},${center.lat},$radiusMeters"

    companion object {
        const val MAX_RADIUS_METERS = 50_000

        /** null, если строка не является корректным кругом. */
        fun parseOrNull(value: String): GeoCircle? {
            val parts = value.split(",").map { it.trim() }
            if (parts.size != 3) return null
            val lon = parts[0].toDoubleOrNull() ?: return null
            val lat = parts[1].toDoubleOrNull() ?: return null
            val radius = parts[2].toIntOrNull() ?: return null
            return runCatching { GeoCircle(GeoPoint(lat, lon), radius) }.getOrNull()
        }
    }
}
