package com.ascoding.cityguide.feature.places.location

import org.maplibre.compose.location.LocationState
import org.maplibre.spatialk.units.Bearing
import org.maplibre.spatialk.units.extensions.inMeters

/** Быстрее пешехода: около 11 км/ч. */
private const val VEHICLE_SPEED = 3.0

/** Куда направлен пользователь; null, если устройство этого не знает (браузер, пока стоим на месте). */
internal val LocationState.userBearing: Bearing?
    get() = userBearing(
        course = lastLocation?.course,
        metersPerSecond = lastLocation?.distancePerSecond?.inMeters,
        heading = lastHeading?.bearing,
    )

/**
 * Пешком и на месте верим компасу: курс GPS на такой скорости скачет. В машине — курсу:
 * телефон может лежать как угодно, а металл сбивает компас.
 */
internal fun userBearing(course: Bearing?, metersPerSecond: Double?, heading: Bearing?): Bearing? =
    if (course != null && (metersPerSecond ?: 0.0) > VEHICLE_SPEED) course else heading ?: course
