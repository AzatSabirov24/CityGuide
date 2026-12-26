package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WatchProtocolTest {

    @Test
    fun placeReachesWatchUnchanged() {
        val place = Place("p1", "Кофейня", Category.CAFE, lat = 43.24, lon = 76.91, address = "Абая, 10")
        assertEquals(place, WatchProtocol.decode(WatchProtocol.encode(place)))
    }

    @Test
    fun olderWatchIgnoresNewFields() {
        val json = """{"id":"p1","name":"Кофейня","category":"cafe","lat":43.24,"lon":76.91,"rating":4.8}"""
        assertEquals("Кофейня", WatchProtocol.decode(json.encodeToByteArray())?.name)
    }

    @Test
    fun brokenMessageIsDropped() {
        assertNull(WatchProtocol.decode("не место".encodeToByteArray()))
    }
}
