package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BimOpeningPhysicsTest {
    private val fixed = BimOpeningStyle(
        BimOpeningStyleId("f"), "Fija", BimOpeningType.WINDOW, BimOpeningOperation.FIXED, 1,
        1000.0, 1000.0, 900.0, 100.0, 70.0, 50.0, 60.0, 60.0, 24.0
    )

    @Test
    fun `calcula la U de una ventana fija`() {
        val style = fixed.copy(frameMaterial = BimFrameMaterial.PVC_3, glazing = BimGlazing.LOW_E_12)
        val result = BimOpeningPhysics.analyze(style)!!
        assertEquals(0.64, result.glassAreaM2, 1e-9)
        assertEquals(0.36, result.frameAreaM2, 1e-9)
        assertEquals(3.2, result.glassPerimeterM, 1e-9)
        // (0,64·1,8 + 0,36·1,8 + 3,2·0,08) / 1
        assertEquals(2.056, result.uValue, 1e-9)
        assertEquals(1.5, BimOpeningPhysics.uValue(style.copy(declaredUValue = 1.5))!!, 1e-9)
        assertNull(BimOpeningPhysics.analyze(fixed))
    }

    @Test
    fun `relacion con el plano de corte`() {
        val wall = BimWall(
            BimWallId("w"), BimNodeId("a"), BimNodeId("b"), BimLevelId("l"), 0.0, 200.0, 2600.0
        )
        fun window(sill: Double) = BimOpening(
            BimOpeningId("o"), wall.id, BimOpeningType.WINDOW, 500.0, 600.0, BimSillHeight.Defined(sill), 600.0
        )
        assertEquals(BimCutRelation.CUT, BimCutPlane.of(window(900.0), wall, 1200.0))
        assertEquals(BimCutRelation.ABOVE, BimCutPlane.of(window(1500.0), wall, 1200.0))
        assertEquals(BimCutRelation.BELOW, BimCutPlane.of(window(600.0), wall, 1200.0))
        assertEquals(BimCutRelation.BELOW, BimCutPlane.of(wall, 2600.0))
    }
}
