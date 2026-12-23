package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Route
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt

/** Дальше от линии — пользователь сошёл с маршрута; ближе — обычная погрешность GPS в городе. */
internal const val OFF_ROUTE_METERS = 50

/**
 * Часть маршрута, которую осталось пройти от [position]; null — пользователь сошёл с маршрута.
 *
 * ponytail: берём ближайший к пользователю отрезок. Если маршрут идёт по одной улице туда и обратно,
 * остаток может скакнуть; тогда нужно помнить, сколько уже пройдено.
 */
internal fun Route.remainingFrom(position: GeoPoint): Route? {
    if (points.size < 2) return this
    val (index, nearest) = points.zipWithNext { a, b -> nearestOnSegment(a, b, position) }
        .withIndex()
        .minBy { (_, point) -> point.distanceMetersTo(position) }
    if (nearest.distanceMetersTo(position) > OFF_ROUTE_METERS) return null

    val rest = listOf(nearest) + points.drop(index + 1)
    val total = points.lengthMeters()
    val share = if (total > 0) rest.lengthMeters() / total else 0.0
    return Route(
        distanceMeters = (distanceMeters * share).roundToInt(),
        durationSeconds = (durationSeconds * share).roundToInt(),
        points = rest,
    )
}

private fun List<GeoPoint>.lengthMeters() = zipWithNext { a, b -> a.distanceMetersTo(b) }.sum()

/** Отрезки маршрута короткие, поэтому считаем на плоскости; градус долготы короче градуса широты. */
private fun nearestOnSegment(a: GeoPoint, b: GeoPoint, p: GeoPoint): GeoPoint {
    val scale = cos(p.lat * PI / 180)
    val dx = (b.lon - a.lon) * scale
    val dy = b.lat - a.lat
    val length = dx * dx + dy * dy
    if (length == 0.0) return a
    val t = (((p.lon - a.lon) * scale * dx + (p.lat - a.lat) * dy) / length).coerceIn(0.0, 1.0)
    return GeoPoint(lat = a.lat + (b.lat - a.lat) * t, lon = a.lon + (b.lon - a.lon) * t)
}
