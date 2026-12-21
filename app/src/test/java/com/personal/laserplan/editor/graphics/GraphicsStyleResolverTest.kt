package com.personal.laserplan.editor.graphics

import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * F6.5.1.1 T1/T5: tokens gráficos dp/sp/papel, ScreenMetrics, resolutor puro
 * de estilos, precedencia D-L1, materiales/tramas y estados.
 */
class GraphicsStyleResolverTest {

    private fun layer(
        colorArgb: Long = 0xFF336699L,
        lineWidthMm: Double = 0.25,
        printEnabled: Boolean = true
    ) = LayerElement(
        id = LayerId("capa-test"),
        name = "Capa test",
        visible = true,
        locked = false,
        colorArgb = colorArgb,
        lineWidthMm = lineWidthMm,
        printEnabled = printEnabled
    )

    private fun material(pattern: MaterialPattern) = MaterialElement(
        id = MaterialId("mat-test"),
        name = "Material",
        category = "General",
        colorArgb = 0xFFAA7744L,
        pattern = pattern
    )

    @Test
    fun screenMetricsConvierteDpYSpConDensidadesYFontScaleAprobados() {
        val densities = listOf(1.0, 2.0, 2.75, 3.0)
        val fontScales = listOf(0.85, 1.0, 1.3, 2.0)
        for (density in densities) {
            for (fontScale in fontScales) {
                val metrics = ScreenMetrics(density, fontScale)
                assertEquals(density, metrics.safeDensityPxPerDp, 1e-9)
                assertEquals(fontScale, metrics.safeFontScale, 1e-9)
                assertEquals(2.0 * density, metrics.dpToPx(2.0), 1e-9)
                assertEquals(11.0 * density * fontScale, metrics.spToPx(11.0), 1e-9)
            }
        }
    }

    @Test
    fun screenMetricsSaneaValoresInvalidosA1Determinista() {
        val invalid = listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 0.0, -2.0)
        for (value in invalid) {
            val metrics = ScreenMetrics(value, value)
            assertEquals(1.0, metrics.safeDensityPxPerDp, 1e-9)
            assertEquals(1.0, metrics.safeFontScale, 1e-9)
            assertEquals(1.5, metrics.dpToPx(1.5), 1e-9)
            assertEquals(11.0, metrics.spToPx(11.0), 1e-9)
        }
    }

    @Test
    fun tokensCuantitativosT1TienenValoresDpSpYPapelAprobados() {
        val metrics = ScreenMetrics(2.0, 1.5)
        val cut = GraphicStyleResolver.resolve(GraphicsRole.CUT_HEAVY, null, null, GraphicState.NORMAL, metrics)
        assertEquals(2.0, cut.strokeDp, 1e-9)
        assertEquals(4.0, cut.strokePx, 1e-9)
        assertEquals(0.50, cut.paperStrokeMm, 1e-9)
        assertEquals(LinePattern.CONTINUOUS, cut.linePattern)

        val objectMedium = GraphicStyleResolver.resolve(GraphicsRole.OBJECT_MEDIUM, null, null, GraphicState.NORMAL, metrics)
        assertEquals(1.5, objectMedium.strokeDp, 1e-9)
        assertEquals(0.35, objectMedium.paperStrokeMm, 1e-9)

        val fine = GraphicStyleResolver.resolve(GraphicsRole.ANNOTATION_FINE, null, null, GraphicState.NORMAL, metrics)
        assertEquals(1.0, fine.strokeDp, 1e-9)
        assertEquals(0.18, fine.paperStrokeMm, 1e-9)
        assertEquals(GraphicsPalette.INK_SECONDARY, fine.colorArgb)

        val aux = GraphicStyleResolver.resolve(GraphicsRole.AUX_FINE, null, null, GraphicState.NORMAL, metrics)
        assertEquals(0.75, aux.strokeDp, 1e-9)
        assertEquals(0.13, aux.paperStrokeMm, 1e-9)

        val grid = GraphicStyleResolver.resolve(GraphicsRole.GRID, null, null, GraphicState.NORMAL, metrics)
        assertEquals(1.0, grid.strokeDp, 1e-9)
        assertEquals(GraphicsPalette.GRID, grid.colorArgb)
        assertFalse(grid.printEnabled)

        val hidden = GraphicStyleResolver.resolve(GraphicsRole.HIDDEN_ABOVE, null, null, GraphicState.NORMAL, metrics)
        assertEquals(listOf(4.0, 3.0), hidden.dashDp)
        assertEquals(listOf(8.0, 6.0), hidden.dashPx)
        assertEquals(LinePattern.DASHED, hidden.linePattern)
        assertEquals(0.25, hidden.paperStrokeMm, 1e-9)

        val preview = GraphicStyleResolver.resolve(GraphicsRole.PREVIEW, null, null, GraphicState.NORMAL, metrics)
        assertEquals(1.5, preview.strokeDp, 1e-9)
        assertEquals(listOf(6.0, 4.0), preview.dashDp)
        assertEquals(0.25, preview.paperStrokeMm, 1e-9)
        assertFalse(preview.printEnabled)

        val fallback = GraphicStyleResolver.resolve(GraphicsRole.FALLBACK_DIAG, null, null, GraphicState.NORMAL, metrics)
        assertEquals(2.0, fallback.strokeDp, 1e-9)
        assertEquals(listOf(6.0, 4.0), fallback.dashDp)
        assertEquals(GraphicsPalette.FALLBACK, fallback.colorArgb)
        assertEquals(0.35, fallback.paperStrokeMm, 1e-9)

        val selection = GraphicStyleResolver.resolve(GraphicsRole.SELECTION, null, null, GraphicState.NORMAL, metrics)
        assertEquals(2.5, selection.strokeDp, 1e-9)
        assertEquals(GraphicsPalette.SELECTION, selection.colorArgb)
        assertFalse(selection.printEnabled)

        val grip = GraphicStyleResolver.resolve(GraphicsRole.GRIP, null, null, GraphicState.NORMAL, metrics)
        assertEquals(6.0, grip.gripRadiusDp!!, 1e-9)
        assertEquals(12.0, grip.gripRadiusPx!!, 1e-9)
        assertEquals(1.5, grip.strokeDp, 1e-9)

        val roomLabel = GraphicStyleResolver.resolve(GraphicsRole.TEXT_ROOM_LABEL, null, null, GraphicState.NORMAL, metrics)
        assertEquals(14.0, roomLabel.textSp!!, 1e-9)
        assertEquals(14.0 * 2.0 * 1.5, roomLabel.textPx!!, 1e-9)
        assertEquals(5.0, roomLabel.textPaperMm!!, 1e-9)
        assertTrue(roomLabel.textBold)

        val label = GraphicStyleResolver.resolve(GraphicsRole.TEXT_LABEL, null, null, GraphicState.NORMAL, metrics)
        assertEquals(11.0, label.textSp!!, 1e-9)
        assertEquals(3.0, label.textPaperMm!!, 1e-9)
        assertFalse(label.textBold)

        val dimensionText = GraphicStyleResolver.resolve(GraphicsRole.TEXT_DIMENSION, null, null, GraphicState.NORMAL, metrics)
        assertEquals(11.0, dimensionText.textSp!!, 1e-9)
        assertEquals(2.5, dimensionText.textPaperMm!!, 1e-9)
        assertEquals(GraphicsPalette.DIMENSION, dimensionText.colorArgb)

        val hatch = GraphicStyleResolver.resolve(
            GraphicsRole.HATCH_SCREEN,
            null,
            material(MaterialPattern.DIAGONAL_HATCH),
            GraphicState.NORMAL,
            metrics
        )
        assertEquals(8.0, hatch.hatchStepDp!!, 1e-9)
        assertEquals(16.0, hatch.hatchStepPx!!, 1e-9)
        assertEquals(0.75, hatch.hatchStrokeDp!!, 1e-9)
        assertEquals(1.5, hatch.hatchStrokePx!!, 1e-9)
        assertEquals(2.0, hatch.hatchStepPaperMm!!, 1e-9)
        assertEquals(0.13, hatch.hatchStrokePaperMm!!, 1e-9)
        assertEquals(0xFFAA7744L, hatch.colorArgb)

        val roomFill = GraphicStyleResolver.resolve(GraphicsRole.ROOM_FILL, null, null, GraphicState.NORMAL, metrics)
        assertEquals(GraphicsPalette.ROOM_FILL, roomFill.fillArgb)
        val wallPoche = GraphicStyleResolver.resolve(GraphicsRole.WALL_POCHE, null, null, GraphicState.NORMAL, metrics)
        assertEquals(GraphicsPalette.CUT_FILL_NEUTRAL, wallPoche.fillArgb)
    }

    @Test
    fun tokensDependenDeMetricasYNoDelZoomMientrasLaGeometriaEscalaConViewport() {
        val metrics = ScreenMetrics(2.5, 1.2)
        val normal = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, null, null, GraphicState.NORMAL, metrics
        )
        val viewportA = Viewport(center = Point2D(0.0, 0.0), scalePxPerMm = 1.0, widthPx = 100.0, heightPx = 100.0)
        val viewportB = Viewport(center = Point2D(0.0, 0.0), scalePxPerMm = 3.0, widthPx = 100.0, heightPx = 100.0)
        val screenA = viewportA.worldToScreen(Point2D(100.0, 0.0))
        val screenB = viewportB.worldToScreen(Point2D(100.0, 0.0))
        assertNotEquals(screenA.x, screenB.x, 1e-6)
        // El estilo no depende de la escala del viewport (no hay parámetro zoom).
        val again = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, null, null, GraphicState.NORMAL, metrics
        )
        assertEquals(normal, again)
        assertEquals(2.0 * 2.5, normal.strokePx, 1e-9)
    }

    @Test
    fun relacionPapelModeloAplicaPaperMmIgualAModelMmEntreS() {
        assertEquals(20.0, GraphicsTokens.paperLengthMm(1000.0, 50.0), 1e-9)
        assertEquals(2.5, GraphicsTokens.paperLengthMm(250.0, 100.0), 1e-9)
        assertEquals(0.0, GraphicsTokens.paperLengthMm(0.0, 50.0), 1e-9)
    }

    @Test
    fun precedenciaDl1RolesArquitectonicosPrevalecenSobreGrosorDeCapaYGenericoAplicaClamp() {
        val thickLayer = layer(colorArgb = 0xFF123456L, lineWidthMm = 2.0)
        val cut = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, thickLayer, null, GraphicState.NORMAL, ScreenMetrics(1.0, 1.0)
        )
        // El rol prevalece sobre lineWidthMm de capa; el color de capa sí aplica.
        assertEquals(2.0, cut.strokeDp, 1e-9)
        assertEquals(0xFF123456L, cut.colorArgb)

        // Geometría genérica: clamp 0.75..4.0 dp.
        assertEquals(1.0, GraphicsTokens.genericStrokeDp(null), 1e-9)
        assertEquals(0.75, GraphicsTokens.genericStrokeDp(layer(lineWidthMm = 0.05)), 1e-9)
        assertEquals(1.0, GraphicsTokens.genericStrokeDp(layer(lineWidthMm = 0.25)), 1e-9)
        assertEquals(2.0, GraphicsTokens.genericStrokeDp(layer(lineWidthMm = 0.50)), 1e-9)
        assertEquals(4.0, GraphicsTokens.genericStrokeDp(layer(lineWidthMm = 2.0)), 1e-9)
        assertEquals(4.0, GraphicsTokens.genericStrokeDp(layer(lineWidthMm = 50.0)), 1e-9)

        val generic = GraphicStyleResolver.resolve(
            GraphicsRole.LAYER_DEFAULT,
            layer(colorArgb = 0xFF112233L, lineWidthMm = 0.50, printEnabled = false),
            null,
            GraphicState.NORMAL,
            ScreenMetrics(2.0, 1.0)
        )
        assertEquals(2.0, generic.strokeDp, 1e-9)
        assertEquals(4.0, generic.strokePx, 1e-9)
        assertEquals(0xFF112233L, generic.colorArgb)
        assertFalse(generic.printEnabled)
    }

    @Test
    fun coloresYMaterialSegunRoleSoloAplicanDondeCorresponde() {
        val layer = layer(colorArgb = 0xFF224466L, lineWidthMm = 1.0)
        val solid = material(MaterialPattern.SOLID)
        // OBJECT_MEDIUM (hoja/marco): material > capa > tinta.
        val leafWithMaterial = GraphicStyleResolver.resolve(
            GraphicsRole.OBJECT_MEDIUM, layer, solid, GraphicState.NORMAL, ScreenMetrics.DEFAULT
        )
        assertEquals(0xFFAA7744L, leafWithMaterial.colorArgb)
        val leafNoMaterial = GraphicStyleResolver.resolve(
            GraphicsRole.OBJECT_MEDIUM, layer, null, GraphicState.NORMAL, ScreenMetrics.DEFAULT
        )
        assertEquals(0xFF224466L, leafNoMaterial.colorArgb)
        val leafNoLayer = GraphicStyleResolver.resolve(
            GraphicsRole.OBJECT_MEDIUM, null, null, GraphicState.NORMAL, ScreenMetrics.DEFAULT
        )
        assertEquals(GraphicsPalette.INK, leafNoLayer.colorArgb)
        // Silueta de pared (CUT_HEAVY): material no cambia color.
        val wallContour = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, layer, solid, GraphicState.NORMAL, ScreenMetrics.DEFAULT
        )
        assertEquals(0xFF224466L, wallContour.colorArgb)
        // Arc/vidrio llamados sin capa: inkSecondary.
        val glass = GraphicStyleResolver.resolve(
            GraphicsRole.ANNOTATION_FINE, null, null, GraphicState.NORMAL, ScreenMetrics.DEFAULT
        )
        assertEquals(GraphicsPalette.INK_SECONDARY, glass.colorArgb)
    }

    @Test
    fun pochéDeParedAplicaIngenieriaDeMaterialesYTramasAprobadas() {
        val metrics = ScreenMetrics(2.0, 1.0)
        val none = GraphicStyleResolver.resolve(
            GraphicsRole.WALL_POCHE, null, material(MaterialPattern.NONE), GraphicState.NORMAL, metrics
        )
        assertEquals(GraphicsPalette.CUT_FILL_NEUTRAL, none.fillArgb)
        assertEquals(0x40AA7744L, none.fillTintArgb)
        assertEquals(MaterialPattern.NONE, none.materialPattern)

        val solid = GraphicStyleResolver.resolve(
            GraphicsRole.WALL_POCHE, null, material(MaterialPattern.SOLID), GraphicState.NORMAL, metrics
        )
        assertEquals(0xFFAA7744L, solid.fillArgb)
        assertNull(solid.fillTintArgb)

        for (pattern in listOf(
            MaterialPattern.DIAGONAL_HATCH,
            MaterialPattern.CROSS_HATCH,
            MaterialPattern.DOTS
        )) {
            val style = GraphicStyleResolver.resolve(
                GraphicsRole.WALL_POCHE, null, material(pattern), GraphicState.NORMAL, metrics
            )
            assertEquals(GraphicsPalette.CUT_FILL_NEUTRAL, style.fillArgb)
            assertEquals(pattern, style.materialPattern)
            assertEquals(0xFFAA7744L, style.materialColorArgb)
            assertEquals(8.0, style.hatchStepDp!!, 1e-9)
            assertEquals(16.0, style.hatchStepPx!!, 1e-9)
            assertEquals(0.75, style.hatchStrokeDp!!, 1e-9)
            assertEquals(1.5, style.hatchStrokePx!!, 1e-9)
            assertEquals(2.0, style.hatchStepPaperMm!!, 1e-9)
            assertEquals(0.13, style.hatchStrokePaperMm!!, 1e-9)
        }

        // Material de hueco legacy no se aplica al vidrio (glass usa ANNOTATION_FINE sin material).
        val glassLegacy = GraphicStyleResolver.resolve(
            GraphicsRole.ANNOTATION_FINE, null, material(MaterialPattern.SOLID),
            GraphicState.NORMAL, metrics
        )
        assertEquals(GraphicsPalette.INK_SECONDARY, glassLegacy.colorArgb)
        // Sin material la pared solo tiene poché neutro.
        val noMaterial = GraphicStyleResolver.resolve(
            GraphicsRole.WALL_POCHE, null, null, GraphicState.NORMAL, metrics
        )
        assertEquals(GraphicsPalette.CUT_FILL_NEUTRAL, noMaterial.fillArgb)
        assertNull(noMaterial.fillTintArgb)
        assertNull(noMaterial.materialPattern)
    }

    @Test
    fun estadosSeleccionPreviewFallbackSonOverlayNoImprimibleYLockedConservaAspecto() {
        val layer = layer(colorArgb = 0xFF224466L, lineWidthMm = 1.0, printEnabled = true)
        val base = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, layer, null, GraphicState.NORMAL, ScreenMetrics.DEFAULT
        )
        val selected = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, layer, null, GraphicState.SELECTED, ScreenMetrics.DEFAULT
        )
        assertEquals(GraphicsPalette.SELECTION, selected.colorArgb)
        assertEquals(2.5, selected.strokeDp, 1e-9)
        assertTrue(selected.overlay)
        assertFalse(selected.printEnabled)

        val preview = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, layer, null, GraphicState.PREVIEW, ScreenMetrics.DEFAULT
        )
        assertEquals(1.5, preview.strokeDp, 1e-9)
        assertEquals(listOf(6.0, 4.0), preview.dashDp)
        assertTrue(preview.overlay)
        assertFalse(preview.printEnabled)

        val fallback = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, layer, null, GraphicState.FALLBACK, ScreenMetrics.DEFAULT
        )
        assertEquals(GraphicsPalette.FALLBACK, fallback.colorArgb)
        assertEquals(2.0, fallback.strokeDp, 1e-9)
        assertEquals(listOf(6.0, 4.0), fallback.dashDp)
        assertTrue(fallback.overlay)
        assertFalse(fallback.printEnabled)

        val locked = GraphicStyleResolver.resolve(
            GraphicsRole.CUT_HEAVY, layer, null, GraphicState.LOCKED, ScreenMetrics.DEFAULT
        )
        assertEquals(base.colorArgb, locked.colorArgb)
        assertEquals(base.strokeDp, locked.strokeDp, 1e-9)
        assertTrue(locked.locked)
        assertFalse(locked.overlay)
        assertTrue(locked.printEnabled)
    }

    @Test
    fun trazoNoPositivoSeRechazaEnResolutor() {
        val thrown = runCatching {
            GraphicsTokens.requirePositiveStrokeDp(0.0)
        }.exceptionOrNull()
        assertTrue(thrown is IllegalArgumentException)
        val negative = runCatching {
            GraphicsTokens.requirePositiveStrokeDp(-1.0)
        }.exceptionOrNull()
        assertTrue(negative is IllegalArgumentException)
        val nonFinite = runCatching {
            GraphicsTokens.requirePositiveStrokeDp(Double.NaN)
        }.exceptionOrNull()
        assertTrue(nonFinite is IllegalArgumentException)
        assertEquals(1.0, GraphicsTokens.requirePositiveStrokeDp(1.0), 1e-9)
    }

    @Test
    fun ordenDeDibujoContractualEsExacto() {
        assertEquals(
            listOf(
                ArchitecturalRenderLayer.PAPER_BACKGROUND,
                ArchitecturalRenderLayer.ROOM_FILLS,
                ArchitecturalRenderLayer.OPENING_VOID_MASKS,
                ArchitecturalRenderLayer.GRID,
                ArchitecturalRenderLayer.WALL_FILL_AND_CUT_CONTOUR,
                ArchitecturalRenderLayer.OPENING_SYMBOLS,
                ArchitecturalRenderLayer.GENERIC_PRIMITIVES,
                ArchitecturalRenderLayer.DIMENSIONS_AND_LABELS,
                ArchitecturalRenderLayer.INTERACTION_OVERLAYS
            ),
            ArchitecturalDrawOrder.layers
        )
        assertTrue(
            ArchitecturalDrawOrder.orderOf(ArchitecturalRenderLayer.OPENING_VOID_MASKS) <
                ArchitecturalDrawOrder.orderOf(ArchitecturalRenderLayer.GRID)
        )
        assertTrue(
            ArchitecturalDrawOrder.orderOf(ArchitecturalRenderLayer.GRID) <
                ArchitecturalDrawOrder.orderOf(ArchitecturalRenderLayer.WALL_FILL_AND_CUT_CONTOUR)
        )
    }

    @Test
    fun materialNoneTintUsaAlfa40SobrePocheNeutroYRoleDedicado() {
        val tinted = GraphicStyleResolver.resolve(
            GraphicsRole.MATERIAL_NONE_TINT,
            null,
            MaterialElement(
                id = MaterialId("m"),
                name = "M",
                category = "C",
                colorArgb = 0xFF112233L,
                pattern = MaterialPattern.NONE
            ),
            GraphicState.NORMAL,
            ScreenMetrics.DEFAULT
        )
        assertEquals(GraphicsPalette.CUT_FILL_NEUTRAL, tinted.fillArgb)
        assertNotNull(tinted.fillTintArgb)
        assertEquals(0x40112233L, tinted.fillTintArgb)
    }
}
