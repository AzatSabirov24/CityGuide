package com.ascoding.cityguide.osm

import com.ascoding.cityguide.model.Category
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class OsmPlaceMapperTest {

    @Test
    fun `node is mapped with category, russian name and address`() {
        val element = OsmElement(
            type = "node",
            id = 42,
            lat = 43.25,
            lon = 76.95,
            tags = mapOf(
                "amenity" to "fast_food",
                "name" to "Burger",
                "name:ru" to "Бургерная",
                "addr:street" to "проспект Абая",
                "addr:housenumber" to "10",
            ),
        )

        val place = OsmPlaceMapper.toPlace(element)!!

        assertEquals("node/42", place.id)
        assertEquals("Бургерная", place.name)
        assertEquals(Category.FOOD, place.category)
        assertEquals("проспект Абая, 10", place.address)
    }

    @Test
    fun `way takes coordinates from center`() {
        val element = OsmElement(
            type = "way",
            id = 7,
            center = OsmCenter(lat = 43.2, lon = 76.9),
            tags = mapOf("amenity" to "hospital", "name" to "Больница"),
        )

        val place = OsmPlaceMapper.toPlace(element)!!

        assertEquals(43.2, place.lat)
        assertEquals(76.9, place.lon)
        assertNull(place.address)
    }

    @Test
    fun `unsupported amenity, missing name or coordinates are skipped`() {
        val bank = OsmElement("node", 1, 43.0, 76.0, tags = mapOf("amenity" to "bank", "name" to "Банк"))
        val noName = OsmElement("node", 2, 43.0, 76.0, tags = mapOf("amenity" to "cafe", "name" to "  "))
        val noCoordinates = OsmElement("way", 3, tags = mapOf("amenity" to "cafe", "name" to "Кафе"))

        assertNull(OsmPlaceMapper.toPlace(bank))
        assertNull(OsmPlaceMapper.toPlace(noName))
        assertNull(OsmPlaceMapper.toPlace(noCoordinates))
    }

    @Test
    fun `name language priority is applied`() {
        val element = OsmElement(
            type = "node",
            id = 1,
            lat = 13.75,
            lon = 100.5,
            tags = mapOf("amenity" to "cafe", "name" to "ร้านกาแฟ", "name:en" to "Coffee Shop"),
        )

        assertEquals("Coffee Shop", OsmPlaceMapper.toPlace(element, listOf("en", "ru"))!!.name)
        // Нет name:ru — берётся основное название
        assertEquals("ร้านกาแฟ", OsmPlaceMapper.toPlace(element, listOf("ru"))!!.name)
    }
}
