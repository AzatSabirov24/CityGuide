package com.ascoding.cityguide.google

import com.ascoding.cityguide.model.Category
import com.ascoding.cityguide.model.Place
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GoogleMatchTest {

    @Test
    fun `same place is recognized in another alphabet or with extra words`() {
        assertTrue(isSameName("Халык банк", "Halyk Bank"))
        assertTrue(isSameName("Le Janbyr Bar", "Le Jañbyr Bar"))
        assertTrue(isSameName("Do.Star Coffee", "DO.STAR specialty coffee"))
        assertTrue(isSameName("Банк ЦентрКредит", "Банк ЦентрКредит Центральное отделение №0602"))
    }

    @Test
    fun `another place is rejected`() {
        assertFalse(isSameName("Аптека", "Аптека Садыхан"))
        assertFalse(isSameName("LT Bar & Grill", "Seven Bar and Restaurant"))
        assertFalse(isSameName("Double A Coffee", "Six Coffee+Wine"))
        assertFalse(isSameName("Школа №15", "Школа №51"))
        assertFalse(isSameName("24 часа", "Аптека Садыхан"))
    }

    @Test
    fun `nearest branch is chosen, far one is ignored`() {
        fun google(id: String, lat: Double) = GooglePlace(id, DisplayName("Coffee Boom"), LatLng(lat, 76.9))
        val place = Place("node/1", "Coffee Boom", Category.CAFE, 43.2, 76.9)

        assertEquals("near", listOf(google("far", 43.2015), google("near", 43.2002)).matching(place)?.id)
        assertNull(listOf(google("other", 43.21)).matching(place))
    }
}
