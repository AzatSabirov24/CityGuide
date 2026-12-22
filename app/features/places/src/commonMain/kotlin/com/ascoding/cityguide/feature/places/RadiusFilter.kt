package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.BoundingBox
import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import kotlin.math.PI
import kotlin.math.cos

/** Варианты радиуса в фильтре, км. */
internal val radiusOptionsKm = listOf(1, 2, 5)

/** От какой точки считается радиус. */
enum class RadiusOrigin { USER, CITY_CENTER_NO_LOCATION, CITY_CENTER_USER_FAR }

data class RadiusCenter(val point: GeoPoint, val origin: RadiusOrigin)

/** Пользователь может смотреть чужой город или запретить геолокацию — тогда берём центр города. */
internal fun radiusCenter(user: GeoPoint?, city: City): RadiusCenter {
    val cityCenter = GeoPoint(city.lat, city.lon)
    return when {
        user == null -> RadiusCenter(cityCenter, RadiusOrigin.CITY_CENTER_NO_LOCATION)
        user.distanceMetersTo(cityCenter) > CITY_RADIUS_METERS ->
            RadiusCenter(cityCenter, RadiusOrigin.CITY_CENTER_USER_FAR)
        else -> RadiusCenter(user, RadiusOrigin.USER)
    }
}

// ponytail: один размер на все города; если появятся города крупнее — хранить границы в cities
private const val CITY_RADIUS_METERS = 50_000

/** Квадрат, описанный вокруг круга. */
internal fun boundsOf(circle: GeoCircle): BoundingBox {
    val dLat = circle.radiusMeters / METERS_PER_DEGREE
    val dLon = dLat / cos(circle.center.lat * PI / 180)
    val (lat, lon) = circle.center
    return BoundingBox(minLon = lon - dLon, minLat = lat - dLat, maxLon = lon + dLon, maxLat = lat + dLat)
}

private const val METERS_PER_DEGREE = 111_195.0
