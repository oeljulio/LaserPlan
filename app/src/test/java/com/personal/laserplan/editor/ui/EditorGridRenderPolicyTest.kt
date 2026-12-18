package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.Viewport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class EditorGridRenderPolicyTest {

    private val viewport = Viewport(
        center = com.personal.laserplan.geometry.Point2D(0.0, 0.0),
        scalePxPerMm = 0.1,
        widthPx = 1000.0,
        heightPx = 1000.0
    )

    @Test
    fun rejillaDesactivadaNoGeneraLineasParaElRenderer() {
        val lines = EditorGridRenderPolicy.lines(
            viewport = viewport,
            gridMm = 100.0,
            gridEnabled = false
        )
        assertTrue(lines.verticalX.isEmpty())
        assertTrue(lines.horizontalY.isEmpty())
    }

    @Test
    fun rejillaActivaGeneraLineasVerticalesYHorizontalesDentroDelViewport() {
        val lines = EditorGridRenderPolicy.lines(
            viewport = viewport,
            gridMm = 100.0,
            gridEnabled = true
        )
        assertTrue(lines.verticalX.isNotEmpty())
        assertTrue(lines.horizontalY.isNotEmpty())
        assertEquals(lines.verticalX.size, lines.horizontalY.size)

        val bounds = viewport.visibleWorldBounds()
        assertTrue(lines.verticalX.any { it >= bounds.min.x && it <= bounds.max.x })
        assertTrue(lines.horizontalY.any { it >= bounds.min.y && it <= bounds.max.y })

        // Con scale 0.1 px/mm y rejilla 100 mm (10 px), la histéresis duplica
        // hasta 400 mm (40 px) para mantener separación mínima de 24 px.
        assertEquals(400.0, lines.verticalX[1] - lines.verticalX[0], 1e-6)
        assertTrue(
            (lines.verticalX[1] - lines.verticalX[0]) * viewport.scalePxPerMm >=
                EditorGridRenderPolicy.MIN_STEP_PX
        )
    }

    @Test
    fun rejillaActivaConPasoMayorRespetaSeparacionSolicitada() {
        val coarse = Viewport(
            center = viewport.center,
            scalePxPerMm = 1.0,
            widthPx = 1000.0,
            heightPx = 1000.0
        )
        val lines = EditorGridRenderPolicy.lines(
            viewport = coarse,
            gridMm = 100.0,
            gridEnabled = true
        )
        assertTrue(lines.verticalX.size >= 2)
        assertTrue(
            abs((lines.verticalX[1] - lines.verticalX[0]) - 100.0) < 1e-6
        )
    }
}
