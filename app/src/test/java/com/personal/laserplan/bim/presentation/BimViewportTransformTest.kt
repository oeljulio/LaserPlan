package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import org.junit.Assert.assertEquals
import org.junit.Test

class BimViewportTransformTest {
    @Test
    fun modelAndScreenCoordinatesRoundTripAfterPanAndZoom() {
        val viewport = BimViewportTransform(zoom = 2.5, panXpx = 80.0, panYpx = -35.0)
        val original = BimPoint2(1_250.125, -825.5)

        val screen = viewport.modelToScreen(original, 420.0, 760.0)
        val restored = viewport.screenToModel(
            screen.xPx, screen.yPx, 420.0, 760.0
        )

        assertEquals(original.xMm, restored.xMm, 1e-9)
        assertEquals(original.yMm, restored.yMm, 1e-9)
    }

    @Test
    fun zoomKeepsTheModelPointUnderTheGestureCentroidStationary() {
        val initial = BimViewportTransform()
        val point = BimPoint2(1_200.0, -450.0)
        val before = initial.modelToScreen(point, 420.0, 760.0)

        val zoomed = initial.transformed(
            zoomChange = 2.0,
            panXpx = 0.0,
            panYpx = 0.0,
            centroidXpx = before.xPx - 420.0 / 2.0,
            centroidYpx = before.yPx - 760.0 / 2.0
        )
        val after = zoomed.modelToScreen(point, 420.0, 760.0)

        assertEquals(before.xPx, after.xPx, 1e-9)
        assertEquals(before.yPx, after.yPx, 1e-9)
    }

    @Test
    fun zoomAndPanAreBounded() {
        val zoomed = BimViewportTransform().transformed(
            zoomChange = 100.0,
            panXpx = 100_000.0,
            panYpx = -100_000.0,
            centroidXpx = 100.0,
            centroidYpx = 100.0
        )

        assertEquals(BimViewportTransform.MAX_ZOOM, zoomed.zoom, 0.0)
        assertEquals(50_000.0, zoomed.panXpx, 0.0)
        assertEquals(-50_000.0, zoomed.panYpx, 0.0)
    }
}
