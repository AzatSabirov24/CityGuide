package com.ascoding.cityguide

import com.ascoding.cityguide.model.City
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class LastCityTest {

    @Test
    fun savedCityIsRestored() {
        val hanoi = City("hanoi", "Ханой", "Вьетнам", 21.0285, 105.8542)
        assertEquals(hanoi, cityFromJson(Json.encodeToString(hanoi)))
    }

    @Test
    fun missingOrBrokenDataGivesDefaultCity() {
        assertEquals(DefaultCity, cityFromJson(null))
        assertEquals(DefaultCity, cityFromJson("""{"id":"hanoi"}"""))
    }
}
