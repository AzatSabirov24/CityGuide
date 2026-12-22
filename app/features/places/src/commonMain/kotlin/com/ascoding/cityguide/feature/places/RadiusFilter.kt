package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoPoint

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
