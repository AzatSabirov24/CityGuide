package com.ascoding.cityguide.model

/**
 * Прямоугольная область карты. В query-параметре передаётся в общепринятом порядке
 * `minLon,minLat,maxLon,maxLat` (как в OSM и GeoJSON): сначала долгота, потом широта.
 *
 * Формат и разбор лежат в core: клиент формирует строку, сервер её разбирает,
 * и разойтись в порядке координат они не могут.
 */
data class BoundingBox(
    val minLon: Double,
    val minLat: Double,
    val maxLon: Double,
    val maxLat: Double,
) {
    init {
        require(minLon in -180.0..180.0 && maxLon in -180.0..180.0) { "Longitude must be in -180..180" }
        require(minLat in -90.0..90.0 && maxLat in -90.0..90.0) { "Latitude must be in -90..90" }
        require(minLon <= maxLon && minLat <= maxLat) { "Min values must not exceed max values" }
    }

    fun toQueryValue(): String = "$minLon,$minLat,$maxLon,$maxLat"

    companion object {
        /** null, если строка не является корректной областью. */
        fun parseOrNull(value: String): BoundingBox? {
            val parts = value.split(",").map { it.trim().toDoubleOrNull() ?: return null }
            if (parts.size != 4) return null
            return runCatching { BoundingBox(parts[0], parts[1], parts[2], parts[3]) }.getOrNull()
        }
    }
}
