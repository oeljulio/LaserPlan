package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

/** El arrastre en 3D sigue al dedo sobre el suelo. */
class Bim3DMoveTest {
    @Test
    fun draggedPointLandsUnderTheFinger() {
        val camera = BimOrbitCamera()
        val anchor = BimPoint3(0.0, 0.0, 0.0)
        val origin = camera.project(anchor, 1000.0, 800.0)!!
        val delta = groundDelta(camera, anchor, 50.0, -30.0, 1000.0, 800.0)
        assertNotNull(delta)
        val moved = camera.project(BimPoint3(delta!!.xMm, delta.yMm, 0.0), 1000.0, 800.0)!!
        assertEquals(origin.first + 50.0, moved.first, 0.5)
        assertEquals(origin.second - 30.0, moved.second, 0.5)
    }
}
