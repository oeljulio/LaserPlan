package com.personal.laserplan.editor.ui

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorPrimitiveRenderPolicyTest {

    @Test
    fun rectanguloSinRellenoConservaContornoYNoDibujaRelleno() {
        val rectangle = RectangleElement(
            id = GeometryId.generate(),
            cornerA = Point2D(0.0, 0.0),
            cornerB = Point2D(1000.0, 500.0)
        )
        val style = rectangleRenderStyle(rectangle)

        assertNull(style.fillColorArgb)
        assertEquals(0xFF5D4037L, style.strokeColorArgb)
        assertEquals(2.5f, style.strokeWidthPx, 0.001f)
    }

    @Test
    fun rectanguloConRellenoUsaColorOpcionalYConservaContorno() {
        val fill = FillStyle(0x80123456L)
        val rectangle = RectangleElement(
            id = GeometryId.generate(),
            cornerA = Point2D(0.0, 0.0),
            cornerB = Point2D(1000.0, 500.0),
            fill = fill
        )
        val style = rectangleRenderStyle(rectangle)

        assertEquals(0x80123456L, style.fillColorArgb)
        assertEquals(0xFF5D4037L, style.strokeColorArgb)
        assertEquals(2.5f, style.strokeWidthPx, 0.001f)
    }

    @Test
    fun circuloSinRellenoConservaContornoYNoDibujaRelleno() {
        val circle = CircleElement(
            id = GeometryId.generate(),
            center = Point2D(100.0, 100.0),
            radiusMm = 200.0
        )
        val style = circleRenderStyle(circle)

        assertNull(style.fillColorArgb)
        assertEquals(0xFF607D8BL, style.strokeColorArgb)
        assertEquals(2f, style.strokeWidthPx, 0.001f)
    }

    @Test
    fun circuloConRellenoUsaColorOpcionalYConservaContorno() {
        val fill = FillStyle(0x66ABCDEFL)
        val circle = CircleElement(
            id = GeometryId.generate(),
            center = Point2D(100.0, 100.0),
            radiusMm = 200.0,
            fill = fill
        )
        val style = circleRenderStyle(circle)

        assertEquals(0x66ABCDEFL, style.fillColorArgb)
        assertEquals(0xFF607D8BL, style.strokeColorArgb)
        assertEquals(2f, style.strokeWidthPx, 0.001f)
    }

    @Test
    fun borradorDePrimitivasNuncaTieneRelleno() {
        val draftStyle = draftPrimitiveRenderStyle()
        assertNull(draftStyle.fillColorArgb)
        assertEquals(0xFF00838FL, draftStyle.strokeColorArgb)
        assertEquals(2f, draftStyle.strokeWidthPx, 0.001f)
    }
}
