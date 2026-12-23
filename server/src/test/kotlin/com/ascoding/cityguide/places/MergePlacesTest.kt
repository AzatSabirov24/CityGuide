package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals

class MergePlacesTest {

    // 0,001° широты — около 111 м
    private fun place(id: String, name: String, category: Category = Category.CAFE, lat: Double = 43.24) =
        Place(id, name, category, lat, 76.94)

    private fun merge(base: List<Place>, extra: List<Place>) = mergePlaces(base, extra) { it.name == "?" }

    @Test
    fun `same place in another alphabet only adds contacts`() {
        val merged = merge(
            listOf(place("node/1", "Нават", Category.FOOD).copy(phone = "1")),
            listOf(place("overture/1", "Кафе Navat", lat = 43.241).copy(phone = "2", instagram = "navat")),
        )

        assertEquals(listOf(place("node/1", "Нават", Category.FOOD).copy(phone = "1", instagram = "navat")), merged)
    }

    @Test
    fun `names are compared without alphabet, diacritics and generic words`() {
        assertEquals("pho thin".replace(" ", ""), nameKey("Quán Phở Thìn"))
        assertEquals(nameKey("Ёлки"), nameKey("Кафе Елки"))
        assertEquals("kafe", nameKey("Кафе"))
    }

    @Test
    fun `far, different or other kind of place is added`() {
        val base = listOf(place("node/1", "Navat"))
        val extra = listOf(
            place("overture/1", "Navat", lat = 43.25),
            place("overture/2", "Gharysh"),
            place("overture/3", "Navat Hotel", Category.HOTEL),
        )

        assertEquals(base + extra, merge(base, extra))
    }

    @Test
    fun `duplicates inside the extra source are merged`() {
        val extra = listOf(place("overture/1", "Coffee Boom"), place("overture/2", "CoffeeBoom", lat = 43.2405))

        assertEquals(listOf("overture/1"), merge(emptyList(), extra).map { it.id })
    }

    @Test
    fun `unnamed place gives way to a named one next to it`() {
        val base = listOf(place("node/1", "?"), place("node/2", "?", lat = 43.25))

        assertEquals(listOf("node/2", "overture/1"), merge(base, listOf(place("overture/1", "Gharysh"))).map { it.id })
    }
}
