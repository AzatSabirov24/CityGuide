package com.ascoding.cityguide.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GeoCircleTest {

    @Test
    fun roundTrip() {
        val circle = GeoCircle(GeoPoint(lat = 43.238, lon = 76.945), 1000)
        assertEquals(circle, GeoCircle.parseOrNull(circle.toQueryValue()))
    }

    @Test
    fun invalidValuesAreRejected() {
        assertNull(GeoCircle.parseOrNull("76.9,43.2"))          // нет радиуса
        assertNull(GeoCircle.parseOrNull("76.9,abc,1000"))      // не число
        assertNull(GeoCircle.parseOrNull("76.9,NaN,1000"))
        assertNull(GeoCircle.parseOrNull("76.9,95.0,1000"))     // широта вне диапазона
        assertNull(GeoCircle.parseOrNull("76.9,43.2,0"))
        assertNull(GeoCircle.parseOrNull("76.9,43.2,50001"))
    }

    @Test
    fun distance() {
        // Один градус широты — около 111,2 км
        val distance = GeoPoint(43.0, 76.9).distanceMetersTo(GeoPoint(44.0, 76.9))
        assertTrue(distance in 111_000.0..111_400.0, "$distance")
    }
}
