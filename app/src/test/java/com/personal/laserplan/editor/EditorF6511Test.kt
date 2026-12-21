package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * F6.5.1.1 T1/T2/T4/T6 en la capa de aplicación: creación/edición de
 * ventanas con marco válido, validación D-H1 atómica con mensaje localizado,
 * vista derivada en el estado y D-H2 (oculto/bloqueado).
 */
class EditorF6511Test {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) = viewModel.onIntent(intent)

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun activate(modality: String) {
        send(EditorIntent.ActivateModality(EditorToolId(modality)))
    }

    private fun newViewModel() {
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1200.0, 1200.0))
        send(EditorIntent.SetGrid(false, 100.0))
    }

    private fun wallWithFramedWindow(
        thicknessMm: Double = 200.0,
        frameDepthMm: Double = 80.0
    ): Pair<GeometryId, GeometryId> {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), thicknessMm
        )
        val windowId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 400.0, 400.0, 1200.0,
            WallFace.LEFT, frameDepthMm = frameDepthMm
        )
        return wallId to windowId
    }

    @Before
    fun setUp() {
        model = GeometryModel()
    }

    @Test
    fun ventanaNuevaExigeMarcoExplicitoValidoAntesDeCrearYConservaUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        newViewModel()
        activate("build.openings.window")

        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertNotNull(state().pendingWindowCreation)
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })

        // Cancelar no crea nada ni deja error.
        send(EditorIntent.CancelWindowCreation)
        assertNull(state().pendingWindowCreation)
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
        assertNull(state().errorMessage)

        // Marco inválido (0, mitad del espesor, negativo): rechazo atómico.
        for (invalid in listOf(0.0, 100.0, 120.0, -5.0)) {
            send(EditorIntent.Tap(screen(1000.0, 0.0)))
            assertNotNull(state().pendingWindowCreation)
            send(EditorIntent.ConfirmWindowCreation(invalid))
            assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
            assertEquals(R.string.error_invalid_frame_depth, state().errorMessage?.resId)
            assertFalse(state().canUndo)
        }

        // Marco válido (0 < 50 < 100): crea ventana.
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.ConfirmWindowCreation(50.0))
        val openings = model.snapshot().values.filterIsInstance<WallOpeningElement>()
        assertEquals(1, openings.size)
        assertEquals(OpeningType.WINDOW, openings.single().type)
        assertEquals(wallId, openings.single().wallId)
        assertEquals(50.0, openings.single().frameDepthMm ?: -1.0, 1e-9)
        assertEquals(Selection.Opening(openings.single().id), state().selection)
        assertNull(state().pendingWindowCreation)
        assertTrue(state().canUndo)

        send(EditorIntent.Undo)
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
        send(EditorIntent.Redo)
        assertEquals(1, model.snapshot().values.count { it is WallOpeningElement })
    }

    @Test
    fun dH1RechazaSolapeEnEdicionConMensajeLocalizadoYSinHistorial() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(1500.0, 0.0), 200.0
        )
        val first = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        val second = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 500.0, 300.0, 2100.0, WallFace.LEFT
        )
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Opening(second)))
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        // Mover el segundo hueco a 350 solapa con el primero [100,400].
        send(EditorIntent.SetOpeningOffset(350.0))
        assertEquals(R.string.error_overlapping_openings, state().errorMessage?.resId)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
        assertNotNull(model.getOrNull(first))
    }

    @Test
    fun dH1CreacionDePuertaSolapadaPorTapSeRechazaSinCrearGeometria() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0
        )
        FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 300.0, 2100.0, WallFace.LEFT
        )
        newViewModel()
        activate("build.openings.door")
        val before = model.snapshot()
        // Tap fuera del hueco existente [100,400]; el hueco nuevo por defecto
        // (900 mm) solapa [100,400] y debe rechazarse atómicamente.
        send(EditorIntent.Tap(screen(500.0, 0.0)))
        assertEquals(R.string.error_overlapping_openings, state().errorMessage?.resId)
        assertEquals(before, model.snapshot())
        assertFalse(state().canUndo)
    }

    @Test
    fun edicionDeMarcoDeVentanaLegacyYRechazoDeMarcoInvalidoConUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val wall = model.get(wallId) as WallElement
        val legacyId = GeometryId("legacy-window")
        model.add(
            WallOpeningElement(
                id = legacyId,
                wallId = wallId,
                type = OpeningType.WINDOW,
                offsetFromStartMm = 400.0,
                widthMm = 400.0,
                heightMm = 1200.0,
                referenceFace = WallFace.LEFT,
                placement = PlanGeometry.openingSpan(wall, 400.0, 400.0),
                frameDepthMm = null
            )
        )
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Opening(legacyId)))

        send(EditorIntent.SetOpeningFrameDepth(50.0))
        assertEquals(50.0, (model.get(legacyId) as WallOpeningElement).frameDepthMm ?: -1.0, 1e-9)
        assertEquals(R.string.status_frame_updated, state().statusMessage?.resId)
        assertTrue(state().canUndo)

        // Marco inválido: rechazo atómico y sin paso extra de historial.
        val beforeInvalid = model.snapshot()
        send(EditorIntent.SetOpeningFrameDepth(100.0))
        assertEquals(R.string.error_invalid_frame_depth, state().errorMessage?.resId)
        assertEquals(beforeInvalid, model.snapshot())

        send(EditorIntent.Undo)
        assertNull((model.get(legacyId) as WallOpeningElement).frameDepthMm)
        send(EditorIntent.Redo)
        assertEquals(50.0, (model.get(legacyId) as WallOpeningElement).frameDepthMm ?: -1.0, 1e-9)
    }

    @Test
    fun cambioDeEspesorQueInvalidaMarcoSeRechazaAtomicamente() {
        val (wallId, windowId) = wallWithFramedWindow(thicknessMm = 200.0, frameDepthMm = 80.0)
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        // 80 >= 150/2=75: inválido, no modifica pared ni ventana.
        send(EditorIntent.ApplyThickness(150.0))
        assertEquals(R.string.error_invalid_frame_depth, state().errorMessage?.resId)
        assertEquals(200.0, (model.get(wallId) as WallElement).thicknessMm, 1e-9)
        assertEquals(80.0, (model.get(windowId) as WallOpeningElement).frameDepthMm ?: -1.0, 1e-9)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)

        // 300 mantiene 80 < 150: válido y reversible.
        send(EditorIntent.ApplyThickness(300.0))
        assertEquals(300.0, (model.get(wallId) as WallElement).thicknessMm, 1e-9)
        send(EditorIntent.Undo)
        assertEquals(200.0, (model.get(wallId) as WallElement).thicknessMm, 1e-9)
    }

    @Test
    fun vistaRecortadaEnEstadoRespetaVisibilidadBloqueoYCache() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 400.0, 300.0, 2100.0, WallFace.LEFT
        )
        newViewModel()
        val cut1 = requireNotNull(state().wallCutGeometry)
        assertFalse(cut1.isFallback)
        assertTrue(cut1.openingCutFor(openingId)!!.applied)
        assertEquals((2000.0 - 300.0) * 200.0, cut1.cutOutlineFor(wallId)!!.areaMm2(), 1e-6)

        // Hueco oculto: no genera recorte ni símbolo; pared completa.
        send(EditorIntent.SetElementVisibility(openingId, false))
        val cutHidden = requireNotNull(state().wallCutGeometry)
        assertNull(cutHidden.openingCutFor(openingId))
        assertEquals(2000.0 * 200.0, cutHidden.cutOutlineFor(wallId)!!.areaMm2(), 1e-6)

        // Visible de nuevo.
        send(EditorIntent.SetElementVisibility(openingId, true))
        assertTrue(state().wallCutGeometry!!.openingCutFor(openingId)!!.applied)

        // Capa oculta: pared y hueco fuera del snapshot visible.
        send(EditorIntent.CreateLayer("Muros", 0xFF336699L, 0.5, true))
        val layerId = state().layers.first { it.name == "Muros" }.id
        send(EditorIntent.SetElementLayer(wallId, layerId))
        send(EditorIntent.SetElementLayer(openingId, layerId))
        send(EditorIntent.SetLayerVisibility(layerId, false))
        val cutLayerHidden = requireNotNull(state().wallCutGeometry)
        assertTrue(cutLayerHidden.outlines.isEmpty())
        assertTrue(cutLayerHidden.openings.isEmpty())

        // Capa visible y bloqueada: se dibuja el recorte pero no se selecciona.
        send(EditorIntent.SetLayerVisibility(layerId, true))
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.SetLayerLocked(layerId, true))
        assertEquals(Selection.None, state().selection)
        val cutLocked = requireNotNull(state().wallCutGeometry)
        assertTrue(cutLocked.openingCutFor(openingId)!!.applied)
        assertEquals((2000.0 - 300.0) * 200.0, cutLocked.cutOutlineFor(wallId)!!.areaMm2(), 1e-6)
        // En capa bloqueada los elementos siguen visibles pero el hit-test
        // sobre el snapshot interactivo no los devuelve.
        val interactive = com.personal.laserplan.geometry.ElementStylePolicy.interactiveElements(
            state().planSnapshot,
            state().layers.associateBy { it.id }
        )
        assertFalse(interactive.containsKey(wallId))
        assertFalse(interactive.containsKey(openingId))
        val hitLocked = com.personal.laserplan.geometry.edit.HitTester.hit(
            interactive,
            Point2D(100.0, 0.0),
            10.0,
            state().wallJoinResult,
            cutLocked
        )
        assertEquals(com.personal.laserplan.geometry.edit.GeometryHit.None, hitLocked)
        // La capa bloqueada impide la edición transaccional del hueco.
        val before = model.snapshot()
        send(EditorIntent.SetElementVisibility(openingId, false))
        assertEquals(R.string.error_layer_locked, state().errorMessage?.resId)
        assertEquals(before, model.snapshot())
    }

    @Test
    fun fontScaleSeSaneaYNoAfectaAlEstadoDeModelo() {
        newViewModel()
        send(EditorIntent.SetFontScale(1.3))
        assertEquals(1.3, state().fontScale, 1e-9)
        send(EditorIntent.SetFontScale(-2.0))
        assertEquals(1.0, state().fontScale, 1e-9)
        send(EditorIntent.SetFontScale(Double.NaN))
        assertEquals(1.0, state().fontScale, 1e-9)
    }
}
