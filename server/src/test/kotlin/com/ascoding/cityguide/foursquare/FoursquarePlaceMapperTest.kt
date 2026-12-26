package com.ascoding.cityguide.foursquare

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FoursquarePlaceMapperTest {

    private fun row(name: String, vararg categories: String) = FoursquareRow("abc", name, categories.toList(), 43.0, 76.0)

    @Test
    fun `pharmacy keeps address and contacts`() {
        val place = FoursquarePlaceMapper.toPlace(
            row("Аптека Плюс", "Retail > Pharmacy").copy(address = " ул. Ауэзова, 175 ", instagram = "@apteka_plus"),
        )

        assertEquals(
            Place(
                "foursquare/abc", "Аптека Плюс", Category.PHARMACY, 43.0, 76.0,
                address = "ул. Ауэзова, 175", instagram = "apteka_plus", kind = "pharmacy",
            ),
            place,
        )
    }

    @Test
    fun `most specific known category wins, cuisine comes from it`() {
        val korean = row("Kimchi", "Dining and Drinking > Restaurant > Asian Restaurant > Korean Restaurant")
        assertEquals(Category.FOOD, FoursquarePlaceMapper.toPlace(korean)?.category)
        assertEquals("korean", FoursquarePlaceMapper.toPlace(korean)?.cuisine)

        val doner = FoursquarePlaceMapper.toPlace(row("Doner", "Dining and Drinking > Restaurant > Turkish Restaurant > Doner Restaurant"))
        assertEquals(Category.FAST_FOOD, doner?.category)
        assertEquals("kebab", doner?.cuisine)

        assertEquals("pizza", FoursquarePlaceMapper.toPlace(row("P", "Dining and Drinking > Restaurant > Pizzeria"))?.cuisine)
        assertNull(FoursquarePlaceMapper.toPlace(row("R", "Dining and Drinking > Restaurant"))?.cuisine)
    }

    @Test
    fun `first category with a match is used`() {
        val place = FoursquarePlaceMapper.toPlace(row("Hotel Bar", "Business and Professional Services > Office", "Dining and Drinking > Bar"))
        assertEquals(Category.BAR, place?.category)
    }

    @Test
    fun `unclear and unknown categories are skipped`() {
        assertNull(FoursquarePlaceMapper.toPlace(row("Kcell", "Landmarks and Outdoors > Structure")))
        assertNull(FoursquarePlaceMapper.toPlace(row("Клиника", "Health and Medicine > Medical Center")))
        assertNull(FoursquarePlaceMapper.toPlace(row("Корпус 3", "Community and Government > Education > College and University > College Academic Building")))
        assertNull(FoursquarePlaceMapper.toPlace(row("BestFace", "Business and Professional Services > Health and Beauty Service > Spa")))
        assertNull(FoursquarePlaceMapper.toPlace(row("  ", "Retail > Pharmacy")))
        assertEquals(
            Category.UNIVERSITY,
            FoursquarePlaceMapper.toPlace(row("КазНУ", "Community and Government > Education > College and University"))?.category,
        )
    }

    @Test
    fun `instagram given as a website is shown as instagram`() {
        val place = FoursquarePlaceMapper.toPlace(row("A", "Dining and Drinking > Café").copy(website = "https://instagram.com/gharysh_coffee"))
        assertEquals("gharysh_coffee", place?.instagram)
        assertNull(place?.website)
    }

    @Test
    fun `latest release is the newest date`() {
        val entries = listOf("release/dt=2026-11-17", "release/dt=2026-12-17", "release/dt=2025-01-10", "release/README.md")
            .map(FoursquareClient::TreeEntry)
        assertEquals("2026-12-17", FoursquareClient.latestRelease(entries))
        assertNull(FoursquareClient.latestRelease(emptyList()))
    }
}
