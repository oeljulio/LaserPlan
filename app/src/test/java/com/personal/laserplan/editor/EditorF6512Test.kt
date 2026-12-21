package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.DoorConfig
import com.personal.laserplan.geometry.DoorHinge
import com.personal.laserplan.geometry.DoorSwing
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningSymbolResolver
import com.personal.laserplan.geometry.OpeningType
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
 * F6.5.1.2 en la capa de aplicación: edición transaccional de bisagra y giro
 * de puertas, Undo/Redo, rechazo atómico en no-puertas y capas bloqueadas,
 * conservación del recorte RAW_UNION y persistencia del proyecto.
 */
class EditorF6512Test {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) = viewModel.onIntent(intent)

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun newViewModel() {
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1200.0, 1200.0))
        send(EditorIntent.SetGrid(false, 100.0))
    }

    private fun opening(id: GeometryId): WallOpeningElement =
        model.get(id) as WallOpeningElement

    @Before
    fun setUp() {
        model = GeometryModel()
    }

    @Test
    fun puertaNuevaPorTapUsaStartLeftYEditarBisagraYGiroEsReversible() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        newViewModel()
        send(EditorIntent.ActivateModality(EditorToolId("build.openings.door")))
        send(EditorIntent.Tap(screen(600.0, 0.0)))
        val created = model.snapshot().values
            .filterIsInstance<WallOpeningElement>()
            .single()
        assertEquals(OpeningType.DOOR, created.type)
        assertEquals(DoorConfig(DoorHinge.START, DoorSwing.LEFT), created.doorConfig)
        assertEquals(Selection.Opening(created.id), state().selection)

        val cutBefore = requireNotNull(state().wallCutGeometry)
        val areaBefore = cutBefore.cutOutlineFor(wallId)!!.areaMm2()
        val wallJoinBefore = state().wallJoinResult

        // Cambiar bisagra a END: transacción + historial + estado.
        send(EditorIntent.SetOpeningDoorHinge(DoorHinge.END))
        assertEquals(DoorHinge.END, opening(created.id).doorConfig?.hinge)
        assertEquals(DoorSwing.LEFT, opening(created.id).doorConfig?.swing)
        assertEquals(R.string.status_door_hinge_updated, state().statusMessage?.resId)
        assertNull(state().errorMessage)
        assertEquals(
            R.string.undo_change_door_hinge,
            state().undoLabel?.resId
        )
        // El recorte y RAW_UNION no cambian por un parámetro de símbolo.
        assertEquals(areaBefore, state().wallCutGeometry!!.cutOutlineFor(wallId)!!.areaMm2(), 1e-6)
        assertEquals(wallJoinBefore, state().wallJoinResult)

        // Cambiar giro a RIGHT.
        send(EditorIntent.SetOpeningDoorSwing(DoorSwing.RIGHT))
        assertEquals(DoorHinge.END, opening(created.id).doorConfig?.hinge)
        assertEquals(DoorSwing.RIGHT, opening(created.id).doorConfig?.swing)
        assertEquals(R.string.status_door_swing_updated, state().statusMessage?.resId)
        assertEquals(R.string.undo_change_door_swing, state().undoLabel?.resId)

        // Undo/Redo paso a paso.
        send(EditorIntent.Undo)
        assertEquals(DoorSwing.LEFT, opening(created.id).doorConfig?.swing)
        send(EditorIntent.Undo)
        assertEquals(DoorHinge.START, opening(created.id).doorConfig?.hinge)
        send(EditorIntent.Redo)
        assertEquals(DoorHinge.END, opening(created.id).doorConfig?.hinge)
        send(EditorIntent.Redo)
        assertEquals(DoorSwing.RIGHT, opening(created.id).doorConfig?.swing)

        // El símbolo deriva de la configuración persistida.
        val wall = model.get(wallId) as WallElement
        val symbol = OpeningSymbolResolver.resolve(wall, opening(created.id))
        assertNotNull(symbol)
    }

    @Test
    fun aplicarMismoValorNoAñadePasoSilenciosoNiAlteraModelo() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 300.0, 300.0, 2100.0, WallFace.LEFT
        )
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Opening(doorId)))
        val revisionBefore = model.currentRevision()
        send(EditorIntent.SetOpeningDoorHinge(DoorHinge.START))
        send(EditorIntent.SetOpeningDoorSwing(DoorSwing.LEFT))
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
        assertEquals(DoorConfig.DEFAULT, opening(doorId).doorConfig)
    }

    @Test
    fun intentsDePuertaEnVentanaSeRechazanAtomicamenteSinHistorial() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val windowId = FloorPlan.addOpening(
            model, wallId, OpeningType.WINDOW, 400.0, 400.0, 1200.0,
            WallFace.LEFT, frameDepthMm = 50.0
        )
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Opening(windowId)))
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        send(EditorIntent.SetOpeningDoorHinge(DoorHinge.END))
        assertEquals(R.string.error_invalid_door_config, state().errorMessage?.resId)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)

        send(EditorIntent.SetOpeningDoorSwing(DoorSwing.RIGHT))
        assertEquals(R.string.error_invalid_door_config, state().errorMessage?.resId)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
        assertNull((model.get(windowId) as WallOpeningElement).doorConfig)
    }

    @Test
    fun capaBloqueadaRechazaCambioDePuertaSinAlterarModeloNiHistorial() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 300.0, 300.0, 2100.0, WallFace.LEFT
        )
        newViewModel()
        send(EditorIntent.CreateLayer("Muros", 0xFF336699L, 0.5, true))
        val layerId = state().layers.first { it.name == "Muros" }.id
        send(EditorIntent.SetElementLayer(doorId, layerId))
        send(EditorIntent.SetLayerLocked(layerId, true))
        // La capa bloqueada excluye la selección interactiva; forzamos la
        // selección para probar la guardia transaccional del caso de uso.
        send(EditorIntent.SetSelection(Selection.Opening(doorId)))
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()
        val undoLabelBefore = state().undoLabel
        val canUndoBefore = state().canUndo

        send(EditorIntent.SetOpeningDoorHinge(DoorHinge.END))
        assertEquals(R.string.error_layer_locked, state().errorMessage?.resId)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertEquals(canUndoBefore, state().canUndo)
        assertEquals(undoLabelBefore, state().undoLabel)
        assertEquals(DoorConfig.DEFAULT, opening(doorId).doorConfig)
    }

    @Test
    fun reverseWallInvierteConfiguracionYConservaSimboloFisicoEnViewModel() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 300.0, 300.0, 2100.0, WallFace.LEFT,
            doorConfig = DoorConfig(DoorHinge.START, DoorSwing.RIGHT)
        )
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val wallBefore = model.get(wallId) as WallElement
        val openingBefore = opening(doorId)
        val symbolBefore = OpeningSymbolResolver.resolve(wallBefore, openingBefore)
        send(EditorIntent.ReverseWall)
        val wallAfter = model.get(wallId) as WallElement
        val openingAfter = opening(doorId)
        assertEquals(
            DoorConfig(DoorHinge.END, DoorSwing.LEFT),
            openingAfter.doorConfig
        )
        assertEquals(
            OpeningSymbolResolver.resolve(wallAfter, openingAfter),
            symbolBefore
        )
    }

    @Test
    fun flipCaraNoCambiaDoorConfigNiSimbolo() {
        val wallId = FloorPlan.createWallAt(
            model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0
        )
        val doorId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 300.0, 300.0, 2100.0, WallFace.LEFT,
            doorConfig = DoorConfig(DoorHinge.END, DoorSwing.RIGHT)
        )
        newViewModel()
        send(EditorIntent.SetSelection(Selection.Opening(doorId)))
        val wall = model.get(wallId) as WallElement
        val before = OpeningSymbolResolver.resolve(wall, opening(doorId))
        send(EditorIntent.FlipOpeningFace)
        assertEquals(DoorConfig(DoorHinge.END, DoorSwing.RIGHT), opening(doorId).doorConfig)
        assertEquals(
            before,
            OpeningSymbolResolver.resolve(wall, opening(doorId))
        )
    }
}
