package com.ascoding.cityguide.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BoundingBoxTest {

    @Test
    fun roundTrip() {
        val bbox = BoundingBox(76.8, 43.1, 77.0, 43.3)
        assertEquals(bbox, BoundingBox.parseOrNull(bbox.toQueryValue()))
    }

    @Test
    fun invalidValuesAreRejected() {
        assertNull(BoundingBox.parseOrNull("76.8,43.1,77.0"))          // мало чисел
        assertNull(BoundingBox.parseOrNull("76.8,abc,77.0,43.3"))      // не число
        assertNull(BoundingBox.parseOrNull("77.0,43.1,76.8,43.3"))     // min > max
        assertNull(BoundingBox.parseOrNull("76.8,95.0,77.0,96.0"))     // широта вне диапазона
    }
}
