package com.ascoding.cityguide.routes

import com.ascoding.cityguide.model.GeoPoint
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ValhallaResponseTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun parse(body: String) = json.decodeFromString<ValhallaResponse>(body).toRoute()

    @Test
    fun `polyline is decoded`() {
        // Пример из описания формата Google, там точность 5 знаков
        assertEquals(
            listOf(GeoPoint(38.5, -120.2), GeoPoint(40.7, -120.95), GeoPoint(43.252, -126.453)),
            decodePolyline("_p~iF~ps|U_ulLnnqC_mqNvxq`@", precision = 5),
        )
    }

    @Test
    fun `route is parsed`() {
        // Начало настоящего ответа нашего Valhalla по Алматы
        val route = parse(
            """{"trip":{"legs":[{"shape":"af`nqAwejvqCoEXs^hBwAi@"}],
            "summary":{"time":2408.943,"length":3.354},"status":0,"units":"kilometers"}}""",
        )!!
        assertEquals(3354, route.distanceMeters)
        assertEquals(2409, route.durationSeconds)
        assertEquals(GeoPoint(43.238001, 76.92862), route.points.first())
        assertEquals(4, route.points.size)
        assertTrue(route.points.all { it.lat in 43.2..43.3 && it.lon in 76.9..77.0 })
    }

    @Test
    fun `no road near the point is not an error, but a broken request is`() {
        assertNull(parse("""{"error_code":171,"error":"No suitable edges near location","status_code":400}"""))
        assertNull(parse("""{"error_code":442,"error":"No path could be found for input","status_code":400}"""))
        assertFails { parse("""{"error_code":100,"error":"Failed to parse json request","status_code":400}""") }
    }

    @Test
    fun `request limits how far a point may be from a road`() {
        val body = json.encodeToString(ValhallaRequest.pedestrian(GeoPoint(43.2, 76.9), GeoPoint(43.3, 77.0)))
        assertEquals(
            """{"locations":[{"lat":43.2,"lon":76.9,"search_cutoff":500},{"lat":43.3,"lon":77.0,"search_cutoff":500}],""" +
                """"costing":"pedestrian","directions_type":"none"}""",
            body,
        )
    }
}
