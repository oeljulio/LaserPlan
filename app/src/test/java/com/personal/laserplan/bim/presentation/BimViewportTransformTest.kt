package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifica transformaciones de cámara sin modificar coordenadas BIM. */
class BimViewportTransformTest {
    @Test
    fun zeroSizedOrNonFiniteCanvasIsNotRenderable() {
        assertFalse(BimViewportTransform.hasRenderableArea(360.0, 0.0))
        assertFalse(BimViewportTransform.hasRenderableArea(0.0, 640.0))
        assertFalse(BimViewportTransform.hasRenderableArea(Double.NaN, 640.0))
        assertTrue(BimViewportTransform.hasRenderableArea(360.0, 640.0))
    }

    @Test
    fun modelAndScreenConversionsAreInverse() {
        val camera = BimViewportTransform(zoom = 1.7, panXpx = 32.0, panYpx = -18.0)
        val point = BimPoint2(2350.5, -1275.25)
        val screen = camera.modelToScreen(point, 1080.0, 1920.0)
        val restored = camera.screenToModel(screen.xPx, screen.yPx, 1080.0, 1920.0)
        assertEquals(point.xMm, restored.xMm, 1e-8)
        assertEquals(point.yMm, restored.yMm, 1e-8)
    }

    @Test
    fun zoomRemainsAnchoredAtGestureCentroid() {
        val before = BimViewportTransform()
        val pointBefore = before.screenToModel(400.0, 300.0, 900.0, 700.0)
        val after = before.transformed(2.0, 0.0, 0.0, -50.0, -50.0)
        val pointAfter = after.screenToModel(400.0, 300.0, 900.0, 700.0)
        assertEquals(pointBefore.xMm, pointAfter.xMm, 1e-8)
        assertEquals(pointBefore.yMm, pointAfter.yMm, 1e-8)
    }

    @Test
    fun fitToBoundsReturnsFiniteCamera() {
        val camera = BimViewportTransform.fitToBounds(
            -4000.0, -3000.0, 6000.0, 5000.0, 1080.0, 1920.0, 48.0
        )
        assertTrue(camera.zoom.isFinite())
        assertTrue(camera.zoom in BimViewportTransform.MIN_ZOOM..BimViewportTransform.MAX_ZOOM)
    }
}
