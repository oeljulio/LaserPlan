package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** El punto del suelo bajo el dedo en la vista 3D. */
class BimGroundPointTest {
    @Test
    fun whatIsProjectedComesBackToTheSamePointOfTheFloor() {
        for (parallel in listOf(false, true)) {
            val camera = BimOrbitCamera(BimPoint3(2000.0, 1000.0, 1500.0), -40.0, 35.0, 15_000.0, parallel = parallel)
            val screen = camera.project(BimPoint3(3500.0, -700.0, 3000.0), 1080.0, 1600.0)!!
            val back = camera.ground(screen.first, screen.second, 1080.0, 1600.0, 3000.0)!!
            assertEquals(3500.0, back.xMm, 1e-3)
            assertEquals(-700.0, back.yMm, 1e-3)
        }
    }

    @Test
    fun aViewAlongTheFloorCannotPlaceAnything() {
        val level = BimOrbitCamera(pitchDegrees = 0.0, distanceMm = 10_000.0)
        assertNull(level.ground(540.0, 800.0, 1080.0, 1600.0, 0.0))
    }
}
