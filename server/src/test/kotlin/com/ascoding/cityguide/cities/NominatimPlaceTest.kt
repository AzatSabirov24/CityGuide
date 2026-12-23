package com.ascoding.cityguide.cities

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NominatimPlaceTest {

    private val json = Json { ignoreUnknownKeys = true }

    /** Настоящий ответ, сокращённый: числа приходят строками. */
    private fun place(addresstype: String = "province", state: String? = null) = json.decodeFromString<NominatimPlace>(
        """{"osm_type":"relation","osm_id":1543125,"category":"boundary","type":"administrative","place_rank":8,
            "addresstype":"$addresstype","name":"Токио","lat":"35.6768601","lon":"139.7638947",
            "boundingbox":["20.2145811","35.8984245","135.8536855","154.2055410"],
            "namedetails":{"name":"東京都","name:en":"Tokyo"},
            "address":{${state?.let { "\"state\":\"$it\"," }.orEmpty()}"country":"Япония","country_code":"jp"}}""",
    )

    @Test
    fun `huge region is cut to the surroundings of the center`() {
        val found = place().toCity()!!

        assertEquals("R1543125", found.city.id)
        assertEquals("Токио" to "Япония", found.city.name to found.city.country)
        assertEquals("Tokyo" to "東京都", found.nameEn to found.nameLocal)
        assertEquals(false, found.city.available)
        assertEquals(35.8984245, found.area.maxLat) // граница ближе, чем 25 км
        assertTrue(found.area.minLat > 35.4 && found.area.minLon > 139.4 && found.area.maxLon < 140.1)
    }

    @Test
    fun `region is shown, districts are skipped`() {
        assertEquals("Онтарио, Япония", place(state = "Онтарио").toCity()?.city?.country)
        assertNull(place(addresstype = "suburb").toCity())
    }
}
