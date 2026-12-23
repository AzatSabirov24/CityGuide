package com.ascoding.cityguide.routes

import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Route
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertNull

class OsrmResponseTest {

    private val json = Json { ignoreUnknownKeys = true }

    private fun parse(body: String) = json.decodeFromString<OsrmResponse>(body).toRoute()

    @Test
    fun `route is parsed`() = assertEquals(
        Route(1201, 900, listOf(GeoPoint(43.238, 76.945), GeoPoint(43.262, 76.912))),
        parse(
            """{"code":"Ok","waypoints":[],"routes":[{"distance":1200.6,"duration":900.2,
            "geometry":{"type":"LineString","coordinates":[[76.945,43.238],[76.912,43.262]]}}]}""",
        ),
    )

    @Test
    fun `no route is not an error, but a bad request is`() {
        assertNull(parse("""{"code":"NoRoute","message":"Impossible route"}"""))
        assertFails { parse("""{"code":"InvalidValue"}""") }
    }

    @Test
    fun `point moved far to the nearest road is outside the map`() {
        fun isOnMap(meters: Double) = json.decodeFromString<OsrmResponse>(
            """{"code":"Ok","waypoints":[{"distance":3.2},{"distance":$meters}]}""",
        ).isOnMap

        assertEquals(true, isOnMap(40.0))
        assertEquals(false, isOnMap(4_900_000.0))
    }
}
