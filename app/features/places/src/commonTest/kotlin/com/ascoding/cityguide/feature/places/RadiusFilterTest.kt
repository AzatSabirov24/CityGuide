package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.City
import com.ascoding.cityguide.model.GeoCircle
import com.ascoding.cityguide.model.GeoPoint
import kotlin.test.Test
import kotlin.test.assertEquals

class RadiusFilterTest {
    private val almaty = City("almaty", "Алматы", "Казахстан", 43.2389, 76.8897)
    private val center = GeoPoint(43.2389, 76.8897)

    @Test
    fun userInCity() {
        val user = GeoPoint(43.25, 76.95)
        assertEquals(RadiusCenter(user, RadiusOrigin.USER), radiusCenter(user, almaty))
    }

    @Test
    fun fallsBackToCityCenter() {
        assertEquals(RadiusCenter(center, RadiusOrigin.CITY_CENTER_NO_LOCATION), radiusCenter(null, almaty))
        assertEquals(
            RadiusCenter(center, RadiusOrigin.CITY_CENTER_USER_FAR),
            radiusCenter(GeoPoint(21.0285, 105.8542), almaty), // Ханой
        )
    }

    @Test
    fun boundsContainCircle() {
        val bounds = boundsOf(GeoCircle(center, 1000))
        val north = GeoPoint(bounds.maxLat, center.lon)
        val east = GeoPoint(center.lat, bounds.maxLon)
        assertEquals(1000.0, center.distanceMetersTo(north), 5.0)
        assertEquals(1000.0, center.distanceMetersTo(east), 5.0)
    }
}
