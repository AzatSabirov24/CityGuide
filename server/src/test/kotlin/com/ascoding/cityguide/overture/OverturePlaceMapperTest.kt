package com.ascoding.cityguide.overture

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OverturePlaceMapperTest {

    private fun row(name: String, vararg taxonomy: String) = OvertureRow("1", name, taxonomy.toList(), 43.0, 76.0)

    @Test
    fun `most specific category wins, contacts are cleaned`() {
        val place = OverturePlaceMapper.toPlace(
            row("Pizza", "food_and_drink", "restaurant", "pizza_restaurant").copy(
                website = "javascript:alert(1)", instagram = "https://www.instagram.com/pizza.almaty/", phone = "+7 700",
            ),
        )

        assertEquals(
            Place("overture/1", "Pizza", Category.FOOD, 43.0, 76.0, phone = "+7 700", instagram = "pizza.almaty", cuisine = "pizza", kind = "restaurant"),
            place,
        )
    }

    @Test
    fun `instagram given as a website is shown as instagram`() {
        val place = OverturePlaceMapper.toPlace(row("A", "cafe").copy(website = "https://www.instagram.com/gharysh_coffee"))

        assertEquals("gharysh_coffee", place?.instagram)
        assertNull(place?.website)
    }

    @Test
    fun `night clubs are bars`() {
        val club = row("Gogol", "arts_and_entertainment", "nightlife_venue", "dance_club")
        assertEquals(Category.BAR, OverturePlaceMapper.toPlace(club)?.category)
    }

    @Test
    fun `beauty salons and unknown kinds are skipped`() {
        assertEquals(Category.MASSAGE, OverturePlaceMapper.toPlace(row("Ma Spa", "wellness_service", "spa"))?.category)
        assertNull(OverturePlaceMapper.toPlace(row("BestFace", "wellness_service", "spa")))
        assertNull(OverturePlaceMapper.toPlace(row("ЖК Есентай", "cultural_and_historic", "historic_site")))
    }
}
