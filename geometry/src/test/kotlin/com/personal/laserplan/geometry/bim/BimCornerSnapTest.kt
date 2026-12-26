package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BimCornerSnapTest {
    private fun wall(from: BimPoint2, to: BimPoint2): BimDocument {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val a = BimNode(BimNodeId.generate(), level.id, from)
        val b = BimNode(BimNodeId.generate(), level.id, to)
        return BimCommandProcessor.execute(
            document,
            BimCommand.Batch(
                listOf(
                    BimCommand.PutNode(a), BimCommand.PutNode(b),
                    BimCommand.PutWall(BimWall(BimWallId.generate(), a.id, b.id, level.id, 0.0, 200.0, 2600.0))
                )
            )
        ).document
    }

    @Test
    fun snapsToTheExactPerpendicularOnlyNearNinetyDegrees() {
        val document = wall(BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        val level = document.levels().single().id
        val corner = BimPoint2(4000.0, 0.0)
        assertEquals(
            BimPoint2(4000.0, 3000.0),
            BimCornerSnap.perpendicular(document, level, corner, BimPoint2(4200.0, 3000.0))
        )
        assertNull(BimCornerSnap.perpendicular(document, level, corner, BimPoint2(5500.0, 3000.0)))
        assertNull(BimCornerSnap.perpendicular(document, level, BimPoint2(2000.0, 0.0), BimPoint2(2100.0, 3000.0)))
    }

    @Test
    fun followsARotatedWall() {
        val document = wall(BimPoint2(0.0, 0.0), BimPoint2(3000.0, 3000.0))
        val level = document.levels().single().id
        val snapped = BimCornerSnap.perpendicular(
            document, level, BimPoint2(3000.0, 3000.0), BimPoint2(1050.0, 4950.0 + 100.0)
        )!!
        // Perpendicular a 45°: lo que se avanza en x se retrocede en y.
        assertEquals(3000.0 - snapped.xMm, snapped.yMm - 3000.0, 1e-6)
    }
}
