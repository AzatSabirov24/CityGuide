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
        assertEquals(Category.FAST_FOOD, place.category)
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
    fun `category comes from the most important tag`() {
        fun category(vararg tags: Pair<String, String>) =
            OsmPlaceMapper.toPlace(OsmElement("node", 1, 43.0, 76.0, tags = mapOf("name" to "Имя") + tags))?.category

        assertEquals(Category.MASSAGE, category("shop" to "massage"))
        assertEquals(Category.SIGHT, category("leisure" to "park", "tourism" to "attraction"))
        assertEquals(Category.CAFE, category("amenity" to "cafe", "tourism" to "attraction"))
        assertEquals(Category.HOTEL, category("amenity" to "parking", "tourism" to "hotel"))
        assertEquals(Category.FUEL, category("amenity" to "fuel", "shop" to "convenience"))
        assertEquals(Category.BEAUTY, category("shop" to "hairdresser"))
    }

    @Test
    fun `cafe is kept when only another name tag or no name is filled`() {
        fun name(vararg tags: Pair<String, String>) =
            OsmPlaceMapper.toPlace(OsmElement("node", 1, 43.0, 76.0, tags = mapOf("amenity" to "cafe") + tags))?.name

        assertEquals("Navat", name("name:en" to "Navat"))
        assertEquals("Starbucks", name("brand" to "Starbucks"))
        assertEquals("Кафе без названия", name())
    }

    @Test
    fun `atms, exchanges, markets and temples are mapped`() {
        fun place(vararg tags: Pair<String, String>) =
            OsmPlaceMapper.toPlace(OsmElement("node", 1, 43.0, 76.0, tags = mapOf(*tags)))?.let { it.category to it.name }

        assertEquals(Category.BANK to "Банкомат Kaspi", place("amenity" to "atm", "operator" to "Kaspi"))
        assertEquals(Category.BANK to "Halyk ATM", place("amenity" to "atm", "name" to "Halyk ATM"))
        assertEquals(Category.BANK to "Банкомат", place("amenity" to "atm"))
        assertEquals(Category.TOILET to "Туалет", place("amenity" to "toilets"))
        assertEquals(Category.BANK to "Обмен валюты", place("amenity" to "bureau_de_change"))
        assertEquals(Category.SHOP to "Магазин без названия", place("shop" to "convenience"))
        assertEquals(Category.SHOP to "Зелёный базар", place("amenity" to "marketplace", "name" to "Зелёный базар"))
        assertEquals(Category.SIGHT to "Wat Pho", place("amenity" to "place_of_worship", "name" to "Wat Pho"))
        assertNull(place("amenity" to "place_of_worship"))
    }

    @Test
    fun `unsupported amenity, missing name or coordinates are skipped`() {
        val parking = OsmElement("node", 1, 43.0, 76.0, tags = mapOf("amenity" to "parking", "name" to "Парковка"))
        val noName = OsmElement("node", 2, 43.0, 76.0, tags = mapOf("amenity" to "bank", "name" to "  "))
        val noCoordinates = OsmElement("way", 3, tags = mapOf("amenity" to "cafe", "name" to "Кафе"))

        assertNull(OsmPlaceMapper.toPlace(parking))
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

    @Test
    fun `details are mapped and normalized`() {
        val place = cafe(
            "opening_hours" to "Mo-Su 08:00-21:00",
            "phone" to "+7 727 334 1156;7797",
            "website" to "example.kz/menu",
            "contact:instagram" to "https://www.instagram.com/kfc_kz/?hl=ru",
            "cuisine" to "pizza;italian",
        )

        assertEquals("Mo-Su 08:00-21:00", place.openingHours)
        assertEquals("+7 727 334 1156", place.phone)
        assertEquals("https://example.kz/menu", place.website)
        assertEquals("kfc_kz", place.instagram)
        assertEquals("pizza;italian", place.cuisine)
        assertEquals("qaganat_kz", cafe("contact:instagram" to "@qaganat_kz").instagram)
    }

    @Test
    fun `unsafe or broken links are dropped`() {
        listOf("javascript:alert(1)", "javascript://a.kz/%0aalert(1)", "intent://a.kz", "http://65/", "нет сайта").forEach {
            assertNull(cafe("website" to it).website, it)
        }
        assertNull(cafe("contact:instagram" to "https://evil.com/x").instagram)
    }

    private fun cafe(vararg tags: Pair<String, String>) = OsmPlaceMapper.toPlace(
        OsmElement("node", 1, 43.0, 76.0, tags = mapOf("amenity" to "cafe", "name" to "Кафе") + tags),
    )!!
}
