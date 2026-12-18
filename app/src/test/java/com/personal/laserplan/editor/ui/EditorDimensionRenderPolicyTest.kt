package com.personal.laserplan.editor.ui

import com.personal.laserplan.geometry.DimensionResolution
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.GeometryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorDimensionRenderPolicyTest {

    @Test
    fun formateaValoresConComaDecimal() {
        assertEquals("5200,0", EditorDimensionRenderPolicy.formatValueMm(5200.0))
        assertEquals("1234,5", EditorDimensionRenderPolicy.formatValueMm(1234.5))
        assertEquals("-500,0", EditorDimensionRenderPolicy.formatValueMm(-500.0))
        assertEquals("0,0", EditorDimensionRenderPolicy.formatValueMm(0.0))
    }

    @Test
    fun etiquetaNuncaInventaValorEnCotasNoResueltas() {
        val ok = DimensionResolution(
            dimensionId = GeometryId("ok"),
            status = DimensionResolutionStatus.OK,
            valueMm = 5200.0
        )
        assertEquals("5200,0", EditorDimensionRenderPolicy.label(ok))

        val orphaned = DimensionResolution(
            dimensionId = GeometryId("orphan"),
            status = DimensionResolutionStatus.ORPHANED,
            reason = "Vértice no existe"
        )
        assertEquals("Ancla perdida", EditorDimensionRenderPolicy.label(orphaned))

        val degenerate = DimensionResolution(
            dimensionId = GeometryId("degenerate"),
            status = DimensionResolutionStatus.INVALID,
            reason = "Valor de cota degenerado: 0.0 mm"
        )
        assertEquals("Cota degenerada", EditorDimensionRenderPolicy.label(degenerate))

        val invalid = DimensionResolution(
            dimensionId = GeometryId("invalid"),
            status = DimensionResolutionStatus.INVALID,
            reason = "Offset fuera de rango"
        )
        assertEquals("Ancla perdida", EditorDimensionRenderPolicy.label(invalid))
    }

    @Test
    fun estilosDistinguenSeleccionPrevisualizacionYHuerfana() {
        val normal = EditorDimensionRenderPolicy.style(
            selected = false,
            unresolved = false
        )
        val selected = EditorDimensionRenderPolicy.style(
            selected = true,
            unresolved = false
        )
        val preview = EditorDimensionRenderPolicy.style(
            selected = false,
            unresolved = false,
            preview = true
        )
        val unresolved = EditorDimensionRenderPolicy.style(
            selected = false,
            unresolved = true
        )

        assertFalse(normal.dashed)
        assertTrue(normal.lineWidthPx <= 1.5f)
        assertTrue(normal.textHeightPx > 0f)
        assertTrue(selected.lineWidthPx > normal.lineWidthPx)
        assertNotEquals(normal.lineColorArgb, selected.lineColorArgb)
        assertTrue(preview.dashed)
        assertTrue(unresolved.dashed)
        assertNotEquals(normal.lineColorArgb, unresolved.lineColorArgb)
        assertNotEquals(normal.textColorArgb, unresolved.textColorArgb)
    }

    @Test
    fun anguloDeTextoSeNormalizaParaleloYLegibleDesdeAbajo() {
        assertEquals(0f, EditorDimensionRenderPolicy.readableTextAngleDegrees(100.0, 0.0), 1e-4f)
        assertEquals(0f, EditorDimensionRenderPolicy.readableTextAngleDegrees(-100.0, 0.0), 1e-4f)
        assertEquals(90f, EditorDimensionRenderPolicy.readableTextAngleDegrees(0.0, 100.0), 1e-4f)
        assertEquals(90f, EditorDimensionRenderPolicy.readableTextAngleDegrees(0.0, -100.0), 1e-4f)
        assertEquals(45f, EditorDimensionRenderPolicy.readableTextAngleDegrees(100.0, 100.0), 1e-4f)
        assertEquals(45f, EditorDimensionRenderPolicy.readableTextAngleDegrees(-100.0, -100.0), 1e-4f)
        assertEquals(0f, EditorDimensionRenderPolicy.readableTextAngleDegrees(0.0, 0.0), 1e-4f)
    }
}
