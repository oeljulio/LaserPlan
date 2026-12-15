package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftInfoLabelPlacementTest {

    private fun assertInsideCanvas(
        box: FloatingLabelBox,
        viewport: Viewport,
        margin: Float
    ) {
        assertTrue(box.leftPx >= margin - 1e-4f)
        assertTrue(box.topPx >= margin - 1e-4f)
        assertTrue(box.leftPx + box.widthPx <= viewport.widthPx.toFloat() - margin + 1e-4f)
        assertTrue(box.topPx + box.heightPx <= viewport.heightPx.toFloat() - margin + 1e-4f)
    }

    @Test
    fun cuadroEstableDuranteMovimientosRapidosDelExtremo() {
        val viewModel = EditorViewModel()
        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.DragStart(ScreenPoint(500.0, 500.0)))
        val startState = viewModel.state.value
        val start = startState.wallChainStart
        assertNotNull(start)

        val margin = 6f
        val firstBox = DraftInfoLabelPlacement.placeForWallDraft(
            wallStartWorld = start,
            viewport = startState.viewport,
            labelWidthPx = 112f,
            labelHeightPx = 18f,
            marginPx = margin,
            gapXPx = 8f,
            gapYPx = 8f
        )
        assertNotNull(firstBox)
        assertInsideCanvas(firstBox!!, startState.viewport, margin)

        // Movimientos rápidos y saltos del extremo: el cuadro queda anclado al
        // inicio de la pared y no acompaña al punto medio del segmento.
        val rapidPoints = listOf(
            ScreenPoint(520.0, 510.0),
            ScreenPoint(900.0, 950.0),
            ScreenPoint(120.0, 80.0),
            ScreenPoint(980.0, 40.0),
            ScreenPoint(510.0, 520.0),
            ScreenPoint(999.0, 999.0)
        )
        for (point in rapidPoints) {
            viewModel.onIntent(EditorIntent.DragMove(point))
            val current = viewModel.state.value
            assertNotNull(current.draftCurrent)
            val box = DraftInfoLabelPlacement.placeForWallDraft(
                wallStartWorld = current.wallChainStart,
                viewport = current.viewport,
                labelWidthPx = 112f,
                labelHeightPx = 18f,
                marginPx = margin,
                gapXPx = 8f,
                gapYPx = 8f
            )
            assertEquals(firstBox, box)
            assertInsideCanvas(box!!, current.viewport, margin)
        }
    }

    @Test
    fun cuadroMantieneBordeSuperiorConAnchosVariablesDeTextoDuranteArrastreRapido() {
        val viewModel = EditorViewModel()
        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.DragStart(ScreenPoint(500.0, 500.0)))
        val initial = viewModel.state.value
        val start = initial.wallChainStart
        assertNotNull(start)

        val labelWidths = listOf(78f, 112f, 156f)
        val margin = 6f
        val expectedTop = DraftInfoLabelPlacement.placeForWallDraft(
            wallStartWorld = start,
            viewport = initial.viewport,
            labelWidthPx = labelWidths.first(),
            labelHeightPx = 18f,
            marginPx = margin,
            gapXPx = 8f,
            gapYPx = 8f
        )!!.topPx

        val rapidPoints = listOf(
            ScreenPoint(520.0, 510.0),
            ScreenPoint(900.0, 950.0),
            ScreenPoint(120.0, 80.0),
            ScreenPoint(999.0, 999.0)
        )
        for (point in rapidPoints) {
            viewModel.onIntent(EditorIntent.DragMove(point))
            val current = viewModel.state.value
            assertEquals(initial.viewport.widthPx, current.viewport.widthPx, 0.0)
            assertEquals(initial.viewport.heightPx, current.viewport.heightPx, 0.0)
            assertEquals(start, current.wallChainStart)
            for (width in labelWidths) {
                val box = DraftInfoLabelPlacement.placeForWallDraft(
                    wallStartWorld = current.wallChainStart,
                    viewport = current.viewport,
                    labelWidthPx = width,
                    labelHeightPx = 18f,
                    marginPx = margin,
                    gapXPx = 8f,
                    gapYPx = 8f
                )
                assertNotNull(box)
                assertEquals(expectedTop, box!!.topPx, 0.0f)
                assertEquals(18f, box.heightPx, 0.0f)
                assertInsideCanvas(box, current.viewport, margin)
            }
        }
    }

    @Test
    fun cuadroBordeSuperiorDependeSoloDeAlturaDeLinea() {
        val viewport = Viewport(widthPx = 1000.0, heightPx = 1000.0)
        val start = Point2D(0.0, 0.0)
        val shortBox = DraftInfoLabelPlacement.placeForWallDraft(
            wallStartWorld = start,
            viewport = viewport,
            labelWidthPx = 112f,
            labelHeightPx = 18f,
            marginPx = 6f,
            gapXPx = 8f,
            gapYPx = 8f
        )
        val tallBox = DraftInfoLabelPlacement.placeForWallDraft(
            wallStartWorld = start,
            viewport = viewport,
            labelWidthPx = 112f,
            labelHeightPx = 30f,
            marginPx = 6f,
            gapXPx = 8f,
            gapYPx = 8f
        )
        assertNotNull(shortBox)
        assertNotNull(tallBox)
        assertEquals(shortBox!!.leftPx, tallBox!!.leftPx, 0.0f)
        assertEquals(12f, shortBox.topPx - tallBox.topPx, 1e-4f)
    }

    @Test
    fun cuadroRespetaLimitesEnBordesYOrientacionDePantalla() {
        val margin = 6f
        val labelWidth = 112f
        val labelHeight = 18f
        val viewports = listOf(
            Viewport(widthPx = 1080.0, heightPx = 1920.0),
            Viewport(widthPx = 1920.0, heightPx = 1080.0)
        )
        val starts = listOf(
            Point2D(-5000.0, 5000.0),
            Point2D(5000.0, 5000.0),
            Point2D(-5000.0, -5000.0),
            Point2D(5000.0, -5000.0),
            Point2D(0.0, 0.0)
        )
        for (viewport in viewports) {
            for (start in starts) {
                val box = DraftInfoLabelPlacement.placeForWallDraft(
                    wallStartWorld = start,
                    viewport = viewport,
                    labelWidthPx = labelWidth,
                    labelHeightPx = labelHeight,
                    marginPx = margin,
                    gapXPx = 8f,
                    gapYPx = 8f
                )
                assertNotNull(box)
                assertInsideCanvas(box!!, viewport, margin)
            }
        }
    }

    @Test
    fun cuadroSeRecolocaDentroDelNuevoCanvasTrasCambioDeTamano() {
        val viewModel = EditorViewModel()
        viewModel.onIntent(EditorIntent.SetCanvasSize(1080.0, 1920.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.DragStart(ScreenPoint(1070.0, 10.0)))
        val portrait = viewModel.state.value
        val portraitBox = DraftInfoLabelPlacement.placeForWallDraft(
            portrait.wallChainStart,
            portrait.viewport,
            112f,
            18f,
            6f,
            8f,
            8f
        )
        assertNotNull(portraitBox)
        assertInsideCanvas(portraitBox!!, portrait.viewport, 6f)

        viewModel.onIntent(EditorIntent.SetCanvasSize(1920.0, 1080.0))
        val landscape = viewModel.state.value
        val landscapeBox = DraftInfoLabelPlacement.placeForWallDraft(
            landscape.wallChainStart,
            landscape.viewport,
            112f,
            18f,
            6f,
            8f,
            8f
        )
        assertNotNull(landscapeBox)
        assertInsideCanvas(landscapeBox!!, landscape.viewport, 6f)

        assertNull(
            DraftInfoLabelPlacement.placeForWallDraft(
                wallStartWorld = null,
                viewport = landscape.viewport,
                labelWidthPx = 112f,
                labelHeightPx = 18f,
                marginPx = 6f,
                gapXPx = 8f,
                gapYPx = 8f
            )
        )
    }
}
