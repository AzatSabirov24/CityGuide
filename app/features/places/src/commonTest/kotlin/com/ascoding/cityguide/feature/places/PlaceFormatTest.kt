package com.ascoding.cityguide.feature.places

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
    fun cuisine() {
        assertEquals("Пицца, итальянская", formatCuisine("pizza; italian"))
        assertEquals("Местная", formatCuisine("regional;local"))
        assertEquals("Bubble tea", formatCuisine("bubble_tea"))
    }
}
