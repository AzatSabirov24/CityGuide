@file:OptIn(ExperimentalSerializationApi::class)

package com.ascoding.cityguide.routes

import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Route
import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

/**
 * Запрос маршрута к Valhalla: https://valhalla.github.io/valhalla/api/turn-by-turn/api-reference/
 * Поля с [EncodeDefault]: JSON по умолчанию пропускает значения по умолчанию, и Valhalla их не получил бы.
 */
@Serializable
internal data class ValhallaRequest(
    val locations: List<ValhallaLocation>,
    val costing: String,
    /** Подсказки поворотов не нужны, только линия маршрута. */
    @EncodeDefault @SerialName("directions_type") val directionsType: String = "none",
) {
    companion object {
        fun pedestrian(from: GeoPoint, to: GeoPoint) =
            ValhallaRequest(listOf(ValhallaLocation(from), ValhallaLocation(to)), costing = "pedestrian")
    }
}

@Serializable
internal data class ValhallaLocation(
    val lat: Double,
    val lon: Double,
    /**
     * Метры до ближайшей дороги. Иначе точку вне карты Valhalla привязал бы к дороге за десятки
     * километров, а не ответил ошибкой, после которой мы спрашиваем публичный сервер.
     */
    @EncodeDefault @SerialName("search_cutoff") val searchCutoff: Int = MAX_METERS_TO_ROAD,
) {
    constructor(point: GeoPoint) : this(point.lat, point.lon)
}

/** Успех — [trip], ошибка — [errorCode] с ответом 400. */
@Serializable
internal data class ValhallaResponse(
    val trip: ValhallaTrip? = null,
    @SerialName("error_code") val errorCode: Int? = null,
    val error: String? = null,
) {
    fun toRoute(): Route? {
        if (trip != null) {
            return Route(
                // Valhalla считает в километрах
                distanceMeters = (trip.summary.length * 1000).roundToInt(),
                durationSeconds = trip.summary.time.roundToInt(),
                points = trip.legs.flatMap { decodePolyline(it.shape) },
            )
        }
        if (errorCode in NO_ROUTE_CODES) return null
        error("Valhalla: $errorCode $error")
    }

}

@Serializable
internal data class ValhallaTrip(val summary: ValhallaSummary, val legs: List<ValhallaLeg>)

/** [length] — километры, [time] — секунды. */
@Serializable
internal data class ValhallaSummary(val length: Double, val time: Double)

/** [shape] — линия маршрута в формате Google Encoded Polyline с точностью 6 знаков. */
@Serializable
internal data class ValhallaLeg(val shape: String)

/**
 * Разбирает Encoded Polyline: https://developers.google.com/maps/documentation/utilities/polylinealgorithm
 * Каждая координата — разница с предыдущей, закодированная группами по 5 бит.
 */
internal fun decodePolyline(encoded: String, precision: Int = 6): List<GeoPoint> {
    val factor = Math.pow(10.0, precision.toDouble())
    val points = mutableListOf<GeoPoint>()
    var index = 0
    var lat = 0L
    var lon = 0L
    fun next(): Long {
        var result = 0L
        var shift = 0
        while (true) {
            val chunk = encoded[index++].code - 63
            result = result or ((chunk and 0x1f).toLong() shl shift)
            shift += 5
            if (chunk < 0x20) break
        }
        return if (result and 1L != 0L) (result shr 1).inv() else result shr 1
    }
    while (index < encoded.length) {
        lat += next()
        lon += next()
        points += GeoPoint(lat / factor, lon / factor)
    }
    return points
}

/**
 * Не ошибки сервиса, а «здесь пути нет»: 154 — слишком далеко, 170–172 — рядом с точкой нет дороги,
 * 442 и 443 — дороги не связаны. Полный список: valhalla/baldr/errorcode_util.cc.
 * Не в companion object: приватный companion не даёт Ktor найти сериализатор ответа.
 */
private val NO_ROUTE_CODES = setOf(154, 170, 171, 172, 442, 443)

/** Дальше от дороги точку не привязываем: значит, она вне карты. */
private const val MAX_METERS_TO_ROAD = 500
