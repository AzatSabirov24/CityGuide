package com.ascoding.cityguide.feature.places

import com.ascoding.cityguide.model.Place
import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.TravelMode
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceFormatTest {

    @Test
    fun openingHours() {
        assertEquals("Круглосуточно", formatOpeningHours("24/7"))
        assertEquals("Пн-Пт 09:00-18:00\nВс выходной", formatOpeningHours("Mo-Fr 09:00-18:00; Su off"))
        assertEquals("Пн-Вс,праздники 09:00-20:00+", formatOpeningHours("Mo-Su,PH 09:00-20:00+"))
        assertEquals("Пн-Сб 10:00-21:00", formatOpeningHours("mo-sa 10:00-21:00"))
        assertEquals("11:00 - 24:00", formatOpeningHours("11:00 - 24:00"))
    }

    @Test
    fun phoneUrlUsesFirstNumber() {
        assertEquals("tel:+77272741156", phoneUrl("+7 (727) 274-11-56"))
        assertEquals("tel:+6626259000", phoneUrl("(+66) 2625 9000, (+66) 2760 9000"))
    }

    @Test
    fun routeSummary() {
        assertEquals(listOf("1 мин", "1 мин", "2 мин", "1 ч", "1 ч 8 мин"), listOf(0, 60, 61, 3600, 4080).map(::formatDuration))
        assertEquals(listOf("0 м", "120 м", "990 м", "1,0 км", "5,1 км"), listOf(0, 123, 994, 996, 5117).map(::formatDistance))
    }

    @Test
    fun transitServiceDependsOnCity() {
        val almaty = Place("node/1", "Кафе", Category.CAFE, 43.25, 76.96)
        assertEquals("https://2gis.kz/almaty/directions/tab/bus/points/%7C76.96,43.25", transitRouteUrl(almaty))
        assertEquals(
            "https://www.google.com/maps/dir/?api=1&destination=13.75,100.5&travelmode=transit",
            transitRouteUrl(almaty.copy(lat = 13.75, lon = 100.5)),
        )
    }

    @Test
    fun googleRouteKeepsChosenMode() {
        val place = Place("node/1", "Кафе", Category.CAFE, 43.25, 76.96)
        val base = "https://www.google.com/maps/dir/?api=1&destination=43.25,76.96"
        assertEquals(base, googleRouteUrl(place))
        assertEquals("$base&travelmode=walking", googleRouteUrl(place, TravelMode.FOOT))
        assertEquals("$base&travelmode=driving", googleRouteUrl(place, TravelMode.CAR))
    }

    @Test
    fun cuisine() {
        assertEquals("Пицца, итальянская", formatCuisine("pizza; italian"))
        assertEquals("Местная", formatCuisine("regional;local"))
        assertEquals("Bubble tea", formatCuisine("bubble_tea"))
    }

    @Test
    fun kindIsMorePreciseThanCategory() {
        val cafe = Place("node/1", "A", Category.CAFE, 43.25, 76.96, address = "Абая, 1")
        assertEquals("Кафе · Абая, 1", cafe.summary)
        assertEquals("Пекарня", cafe.copy(kind = "bakery").kindTitle)
        assertEquals("Ресторан", cafe.copy(category = Category.FOOD, kind = "restaurant").kindTitle)
    }

    @Test
    fun messengersAreShownOnlyWhenKnown() {
        val place = Place("node/1", "A", Category.CAFE, 43.25, 76.96)
        assertEquals(emptyList(), messengerLinks(place))
        assertEquals(
            listOf("WhatsApp" to "https://wa.me/77011234567", "Telegram" to "https://t.me/+77011234567"),
            messengerLinks(place.copy(whatsapp = "77011234567")),
        )
        assertEquals(listOf("Telegram" to "https://t.me/coffee"), messengerLinks(place.copy(telegram = "coffee")))
    }

    @Test
    fun placeSourceFollowsIdPrefix() {
        assertEquals("OpenStreetMap" to "https://www.openstreetmap.org/node/42", placeSource("node/42"))
        assertEquals("Foursquare Open Source Places", placeSource("foursquare/4b5a")?.first)
        assertEquals("Overture Maps", placeSource("overture/08f2")?.first)
        assertEquals(null, placeSource("address/1"))
    }
}
