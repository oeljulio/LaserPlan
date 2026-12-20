package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerPlan
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.OpeningType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EditorF64Test {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) = viewModel.onIntent(intent)

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun activate(modality: String) {
        send(EditorIntent.ActivateModality(EditorToolId(modality)))
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetGrid(false, 100.0))
    }

    @Test
    fun seleccionMultipleAlternaYNormalizaConCapasBloqueadas() {
        val first = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        val second = FloorPlan.createSegment(model, Point2D(0.0, 500.0), Point2D(1000.0, 500.0))
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        activate("edit.selection.multiple")

        assertEquals(EditorMode.SELECT_MULTIPLE, state().mode)
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)

        send(EditorIntent.Tap(screen(500.0, 0.0)))
        assertEquals(Selection.Segment(first), state().selection)
        send(EditorIntent.Tap(screen(500.0, 500.0)))
        assertEquals(Selection.Multiple(setOf(first, second)), state().selection)

        send(EditorIntent.Tap(screen(500.0, 500.0)))
        assertEquals(Selection.Segment(first), state().selection)

        send(EditorIntent.Tap(screen(5000.0, 5000.0)))
        assertEquals(Selection.None, state().selection)

        // Bloquear la capa expulsa los elementos de la selección interactiva.
        val currentModel = GeometryModel()
        val layer = LayerPlan.createLayer(currentModel, "Bloqueada")
        val s1 = FloorPlan.createSegment(currentModel, Point2D(0.0, 0.0), Point2D(500.0, 0.0))
        val s2 = FloorPlan.createSegment(currentModel, Point2D(0.0, 300.0), Point2D(500.0, 300.0))
        val vm2 = EditorViewModel(currentModel)
        vm2.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        vm2.onIntent(EditorIntent.SetElementLayer(s1, layer))
        vm2.onIntent(EditorIntent.SetElementLayer(s2, layer))
        vm2.onIntent(EditorIntent.SetSelection(Selection.Multiple(setOf(s1, s2))))
        assertEquals(
            Selection.Multiple(setOf(s1, s2)),
            vm2.state.value.selection
        )
        vm2.onIntent(EditorIntent.SetLayerLocked(layer, true))
        assertEquals(Selection.None, vm2.state.value.selection)
    }

    @Test
    fun moverCopiarGirarYSimetriaSonUnPasoDeUndoYRedo() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val openingId = FloorPlan.addOpening(
            model, wallId, OpeningType.DOOR, 100.0, 200.0, 2100.0, WallFace.LEFT
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))

        // Activar Mover sin selección: no hay cambio de modo.
        send(EditorIntent.SetSelection(Selection.None))
        activate("edit.transform.move")
        assertNotNull(state().errorMessage)
        assertEquals(EditorMode.SELECT, state().mode)

        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        activate("edit.transform.move")
        assertEquals(EditorMode.TRANSFORM_MOVE, state().mode)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertFalse(state().isNavigationChromeVisible)

        send(EditorIntent.MoveSelection(500.0, 250.0))
        val moved = model.get(wallId) as WallElement
        assertEquals(500.0, moved.axis.start.x, 1e-9)
        assertEquals(250.0, moved.axis.start.y, 1e-9)
        assertEquals(250.0, (model.get(openingId) as com.personal.laserplan.geometry.WallOpeningElement).placement.start.y, 1e-9)
        assertTrue(state().canUndo)

        send(EditorIntent.Undo)
        val undone = model.get(wallId) as WallElement
        assertEquals(0.0, undone.axis.start.x, 1e-9)
        assertEquals(0.0, undone.axis.start.y, 1e-9)
        send(EditorIntent.Redo)
        assertEquals(500.0, (model.get(wallId) as WallElement).axis.start.x, 1e-9)

        // Copiar con un solo paso de historial y selección de la copia.
        val countBefore = model.elementCount()
        send(EditorIntent.CopySelection(0.0, 300.0))
        assertTrue(model.elementCount() > countBefore)
        val copiedWallId = state().selection.selectedIds().single()
        assertTrue(copiedWallId != wallId)
        assertEquals(550.0, (model.get(copiedWallId) as WallElement).axis.start.y, 1e-9)
        send(EditorIntent.Undo)
        assertEquals(countBefore, model.elementCount())

        // Girar y simetría sobre una pared seleccionada.
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.RotateSelection(500.0, 250.0, 90.0))
        val rotated = model.get(wallId) as WallElement
        assertEquals(500.0, rotated.axis.end.x, 1e-6)
        assertEquals(1250.0, rotated.axis.end.y, 1e-6)
        send(EditorIntent.Undo)
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.MirrorSelection(500.0, -100.0, 500.0, 100.0))
        val mirrored = model.get(wallId) as WallElement
        assertEquals(-500.0, mirrored.axis.end.x, 1e-6)
        assertEquals(WallFace.RIGHT, (model.get(openingId) as com.personal.laserplan.geometry.WallOpeningElement).referenceFace)

        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
    }

    @Test
    fun recortarAlargarYDesfaseViaIntentsYHerramientasConUndo() {
        val target = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        val cutter = FloorPlan.createSegment(model, Point2D(500.0, -100.0), Point2D(500.0, 100.0))
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))

        // Herramienta Recortar por dos toques.
        activate("edit.modify.trim")
        assertEquals(EditorMode.MODIFY_TRIM, state().mode)
        assertTrue(state().selection == Selection.None)
        send(EditorIntent.Tap(screen(900.0, 0.0)))
        assertNotNull(state().modifyTargetId)
        send(EditorIntent.Tap(screen(500.0, 90.0)))
        val trimmed = model.get(target) as SegmentElement
        assertEquals(500.0, trimmed.segment.end.x, 1e-9)
        assertEquals(Selection.Segment(target), state().selection)

        // Alargar el extremo final (x=500) hasta un nuevo corte en x=800.
        val cutter2 = FloorPlan.createSegment(model, Point2D(800.0, -100.0), Point2D(800.0, 100.0))
        activate("edit.modify.extend")
        send(EditorIntent.Tap(screen(480.0, 0.0)))
        send(EditorIntent.Tap(screen(800.0, 90.0)))
        assertEquals(800.0, (model.get(target) as SegmentElement).segment.end.x, 1e-9)
        send(EditorIntent.Undo)
        assertEquals(500.0, (model.get(target) as SegmentElement).segment.end.x, 1e-9)
        send(EditorIntent.Undo)
        assertEquals(1000.0, (model.get(target) as SegmentElement).segment.end.x, 1e-9)

        // Desfase por panel/intent.
        val offsetId = {
            send(EditorIntent.OffsetElement(target, 100.0))
            state().selection.selectedIds().single()
        }()
        assertTrue(offsetId != target)
        assertEquals(100.0, (model.get(offsetId) as SegmentElement).segment.start.y, 1e-9)
        send(EditorIntent.Undo)
        assertFalse(model.contains(offsetId))
        assertTrue(model.contains(cutter2))
    }

    @Test
    fun borradoMultipleSeRechazaSinModificarModelo() {
        val s1 = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(500.0, 0.0))
        val s2 = FloorPlan.createSegment(model, Point2D(0.0, 300.0), Point2D(500.0, 300.0))
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetSelection(Selection.Multiple(setOf(s1, s2))))
        val before = model.snapshot()
        send(EditorIntent.DeleteSelected)
        assertEquals(before, model.snapshot())
        assertEquals(
            EditorMessage(R.string.error_delete_multiple_unavailable),
            state().errorMessage
        )
    }

    @Test
    fun rectanguloRechazaGiroNoRepresentableDesdeAplicacion() {
        val rectId = FloorPlan.createGeometricRectangle(
            model, Point2D(0.0, 0.0), Point2D(400.0, 200.0)
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetSelection(Selection.Rectangle(rectId)))
        val before = model.snapshot()
        send(EditorIntent.RotateSelection(0.0, 0.0, 45.0))
        assertEquals(before, model.snapshot())
        assertNotNull(state().errorMessage)
        assertFalse(state().canUndo)
    }
}
