package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.feature.places.location.userBearing
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Route
import org.maplibre.spatialk.units.Bearing
import org.maplibre.spatialk.units.extensions.degrees
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RouteProgressTest {

    /** На север, потом на восток; отрезки примерно равны: 1112 и 1110 м. */
    private val corner = GeoPoint(43.25, 76.90)
    private val end = GeoPoint(43.25, 76.9137)
    private val route = Route(2000, 1000, listOf(GeoPoint(43.24, 76.90), corner, end))

    @Test
    fun walkedPartDisappears() {
        // Середина первого отрезка, метрах в 16 от линии
        val rest = assertNotNull(route.remainingFrom(GeoPoint(43.245, 76.9002)))
        assertEquals(listOf(corner, end), rest.points.drop(1))
        assertEquals(76.90, rest.points.first().lon, 0.00001)
        assertTrue(rest.distanceMeters in 1480..1520, "${rest.distanceMeters}")
        assertTrue(rest.durationSeconds in 740..760, "${rest.durationSeconds}")
    }

    @Test
    fun arrivalLeavesNothing() = assertEquals(0, route.remainingFrom(end)?.distanceMeters)

    @Test
    fun farFromLineIsOffRoute() = assertNull(route.remainingFrom(GeoPoint(43.245, 76.902)))

    @Test
    fun compassOnFootAndCourseInCar() {
        val course = Bearing.North + 90.degrees
        val heading = Bearing.North + 10.degrees
        assertEquals(heading, userBearing(course, 1.4, heading))
        assertEquals(course, userBearing(course, 10.0, heading))
        assertEquals(course, userBearing(course, 1.4, null))
        assertEquals(heading, userBearing(null, null, heading))
    }
}
