package com.personal.laserplan.editor.ui

import com.personal.laserplan.geometry.DimensionResolution
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.GeometryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class EditorDimensionRenderPolicyTest {

    @Test
    fun formateaValoresConSeparadorDecimalDelLocale() {
        val es = Locale.forLanguageTag("es-ES")
        val en = Locale.US
        assertEquals("5200,0", EditorDimensionRenderPolicy.formatValueMm(5200.0, es))
        assertEquals("1234,5", EditorDimensionRenderPolicy.formatValueMm(1234.5, es))
        assertEquals("-500,0", EditorDimensionRenderPolicy.formatValueMm(-500.0, es))
        assertEquals("0,0", EditorDimensionRenderPolicy.formatValueMm(0.0, es))
        assertEquals("5200.0", EditorDimensionRenderPolicy.formatValueMm(5200.0, en))
        assertEquals("1234.5", EditorDimensionRenderPolicy.formatValueMm(1234.5, en))
    }

    @Test
    fun etiquetaNuncaInventaValorEnCotasNoResueltas() {
        val es = Locale.forLanguageTag("es-ES")
        val orphanLabel = "Ancla perdida"
        val degenerateLabel = "Cota degenerada"
        val ok = DimensionResolution(
            dimensionId = GeometryId("ok"),
            status = DimensionResolutionStatus.OK,
            valueMm = 5200.0
        )
        assertEquals(
            "5200,0",
            EditorDimensionRenderPolicy.label(ok, orphanLabel, degenerateLabel, es)
        )

        val orphaned = DimensionResolution(
            dimensionId = GeometryId("orphan"),
            status = DimensionResolutionStatus.ORPHANED,
            reason = "Vértice no existe"
        )
        assertEquals(
            orphanLabel,
            EditorDimensionRenderPolicy.label(orphaned, orphanLabel, degenerateLabel, es)
        )

        val degenerate = DimensionResolution(
            dimensionId = GeometryId("degenerate"),
            status = DimensionResolutionStatus.INVALID,
            reason = "Valor de cota degenerado: 0.0 mm"
        )
        assertEquals(
            degenerateLabel,
            EditorDimensionRenderPolicy.label(degenerate, orphanLabel, degenerateLabel, es)
        )

        val invalid = DimensionResolution(
            dimensionId = GeometryId("invalid"),
            status = DimensionResolutionStatus.INVALID,
            reason = "Offset fuera de rango"
        )
        assertEquals(
            orphanLabel,
            EditorDimensionRenderPolicy.label(invalid, orphanLabel, degenerateLabel, es)
        )
        // Las etiquetas de estado se reciben localizadas; la política no
        // hardcodea texto en español.
        assertEquals(
            "Missing anchor",
            EditorDimensionRenderPolicy.label(
                orphaned,
                "Missing anchor",
                "Degenerate dimension",
                Locale.US
            )
        )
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
