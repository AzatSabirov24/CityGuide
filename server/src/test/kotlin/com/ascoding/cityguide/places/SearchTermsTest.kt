package com.ascoding.cityguide.places

import com.ascoding.cityguide.model.Category
import kotlin.test.Test
import kotlin.test.assertEquals

class SearchTermsTest {

    @Test
    fun `kind of place is recognised in different forms`() {
        listOf("больница", "Больницы ", "поликлиника").forEach {
            assertEquals(listOf(Category.HOSPITAL), categoriesFor(it), it)
        }
        listOf("вуз", "ВУЗы", "университеты").forEach { assertEquals(listOf(Category.UNIVERSITY), categoriesFor(it), it) }
        assertEquals(listOf(Category.FAST_FOOD), categoriesFor("фаст фуд"))
        assertEquals(listOf(Category.DENTIST), categoriesFor("стоматология"))
        assertEquals(listOf(Category.PETS), categoriesFor("ветклиника"))
        assertEquals(listOf(Category.FUEL), categoriesFor("заправки"))
    }

    @Test
    fun `other words and names are not kinds`() {
        listOf("барбекю", "банкомат 24", "Больница №7", "парковка", "").forEach {
            assertEquals(emptyList(), categoriesFor(it), it)
        }
    }
}
