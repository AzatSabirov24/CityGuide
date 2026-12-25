package com.ascoding.cityguide.places

import com.ascoding.cityguide.cities.NominatimPlace
import com.ascoding.cityguide.model.GeoPoint
import com.ascoding.cityguide.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals

class AddressFinderTest {

    private var nextId = 1L

    private fun found(
        category: String, type: String, name: String = "", road: String? = null, house: String? = null,
        lat: Double = 43.24, addresstype: String = type,
    ) = NominatimPlace(
        osmType = "way", osmId = nextId++, category = category, type = type, addresstype = addresstype, name = name,
        lat = lat, lon = 76.94, boundingbox = emptyList(),
        address = listOfNotNull(road?.let { "road" to it }, house?.let { "house_number" to it }, "suburb" to "Коктем").toMap(),
    )

    private fun List<Place>.titles() = map { it.name to it.address }

    @Test
    fun `abbreviations are expanded`() {
        assertEquals("проспект Абая 10", normalizeAddress("пр. Абая 10"))
        assertEquals("проспект Абая, 10", normalizeAddress("пр-т Абая, д. 10"))
        assertEquals("улица Гоголя 5", normalizeAddress("ул.Гоголя дом 5"))
        assertEquals("Самал-2 111", normalizeAddress("мкр Самал-2 111"))
        assertEquals("Алматы, Абая 10", normalizeAddress("г. Алматы, Абая 10"))
        // Похожие начала слов не трогаем
        assertEquals("Дом учёных Прудный", normalizeAddress("Дом учёных Прудный"))
    }

    @Test
    fun `one house is shown once, namesake far away is kept`() {
        val road = "проспект Абая"
        val result = toAddresses(
            listOf(
                found("building", "college", "Колледж", road, "10"),
                found("shop", "grocery", "CU", road, "10"),
                found("building", "house", "", road, "10", lat = 43.34),
            ),
            "Абая 10", withOrganizations = false,
        )
        assertEquals(listOf("Колледж" to "$road, 10", "$road, 10" to "Коктем"), result.titles())
    }

    @Test
    fun `street is shown once, bus stops and the city are skipped`() {
        val result = toAddresses(
            listOf(
                found("highway", "bus_stop", "Гоголя", "улица Кунаева"),
                found("highway", "secondary", "улица Гоголя", "улица Гоголя"),
                found("highway", "tertiary", "улица Гоголя", "улица Гоголя", lat = 43.30),
                found("place", "city", "Алматы"),
                found("landuse", "residential", "ЖК Гоголь", "улица Гоголя"),
            ),
            "Гоголя", withOrganizations = false,
        )
        assertEquals(listOf("улица Гоголя" to "Коктем", "ЖК Гоголь" to "улица Гоголя"), result.titles())
    }

    @Test
    fun `organization is an address only by house number or when nothing else is found`() {
        val palace = listOf(found("amenity", "events_venue", "Дворец Республики", "проспект Достык", "56"))
        assertEquals(emptyList(), toAddresses(palace, "дворец республики", withOrganizations = false))
        assertEquals(
            listOf("Дворец Республики" to "проспект Достык, 56"),
            toAddresses(palace, "дворец республики", withOrganizations = true).titles(),
        )
        assertEquals(
            listOf("проспект Достык, 56" to "Коктем"),
            toAddresses(palace, "Достык 56", withOrganizations = false).titles(),
        )
    }

    @Test
    fun `neighbour's address is not shown as the address of the tapped building`() {
        val road = "проспект Абая"
        val box = listOf(43.239, 43.241, 76.939, 76.941)
        val inside = GeoPoint(43.2401, 76.9401)
        val outside = GeoPoint(43.2420, 76.9401)
        fun titles(source: NominatimPlace, point: GeoPoint) = source.toBuilding(point).let { it.name to it.address }

        val house = found("building", "apartments", "", road, "10").copy(boundingbox = box)
        assertEquals("$road, 10" to "Коктем", titles(house, inside))
        assertEquals("Здание без адреса" to "рядом: $road, 10", titles(house, outside))
        assertEquals("Колледж" to "$road, 10", titles(house.copy(name = "Колледж"), inside))

        val shop = found("shop", "grocery", "CU", road, "10").copy(osmType = "node")
        assertEquals("$road, 10" to "Коктем", titles(shop, inside))
        assertEquals("Здание без адреса" to "рядом: $road, 10", titles(shop, outside))

        // Точка почти всегда внутри рамки длинной улицы
        val street = found("highway", "primary", road, road).copy(boundingbox = box)
        assertEquals("Здание без адреса" to "рядом: $road", titles(street, inside))
    }
}
