package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimPoint2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Cota automática desde un elemento a la cara de muro más cercana. */
class BimHandlesTest {
    private val square = listOf(
        BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0), BimPoint2(0.0, 3000.0)
    )

    @Test
    fun picksTheNearestFaceInEachDirection() {
        val centre = BimPoint2(1000.0, 2500.0)
        assertEquals(BimPoint2(0.0, 2500.0), nearestFace(listOf(square), centre, horizontal = true))
        assertEquals(BimPoint2(1000.0, 3000.0), nearestFace(listOf(square), centre, horizontal = false))
        assertNull(nearestFace(emptyList(), centre, horizontal = true))
    }
}
