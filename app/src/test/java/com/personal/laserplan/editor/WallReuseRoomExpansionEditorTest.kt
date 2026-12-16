package com.personal.laserplan.editor

import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class WallReuseRoomExpansionEditorTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun screen(worldX: Double, worldY: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(worldX, worldY))

    private fun walls(model: GeometryModel): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun wallAt(
        model: GeometryModel,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double
    ): WallElement = walls(model).first { wall ->
        val s = wall.axis.start
        val e = wall.axis.end
        (s.x == ax && s.y == ay && e.x == bx && e.y == by) ||
            (s.x == bx && s.y == by && e.x == ax && e.y == ay)
    }

    private data class RoomSetup(
        val dividerId: GeometryId,
        val leftRoomId: GeometryId,
        val rightRoomId: GeometryId
    )

    private fun setupTwoRooms(): RoomSetup {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0
        )
        val dividerId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 3000.0)),
            200.0
        )
        val leftLoop = listOf(
            wallAt(model, 0.0, 0.0, 2000.0, 0.0).id,
            dividerId,
            wallAt(model, 0.0, 3000.0, 2000.0, 3000.0).id,
            wallAt(model, 0.0, 0.0, 0.0, 3000.0).id
        )
        val rightLoop = listOf(
            wallAt(model, 2000.0, 0.0, 4000.0, 0.0).id,
            wallAt(model, 4000.0, 0.0, 4000.0, 3000.0).id,
            wallAt(model, 2000.0, 3000.0, 4000.0, 3000.0).id,
            dividerId
        )
        val left = FloorPlan.createRoom(model, leftLoop, "Izquierda")
        val right = FloorPlan.createRoom(model, rightLoop, "Derecha")
        return RoomSetup(dividerId, left, right)
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "A"
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
    }

    @Test
    fun rectanguloReutilizaParedExistenteYUndoRedoConservaIdentidades() {
        val before = model.snapshot()
        val sharedWallId = wallAt(model, 2000.0, 0.0, 2000.0, 1000.0).id

        send(EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(EditorIntent.Tap(screen(2000.0, 0.0)))
        send(EditorIntent.Tap(screen(4000.0, 1000.0)))

        assertNull(state().errorMessage)
        val after = model.snapshot()
        assertEquals(7, walls(model).size)
        assertNotNull(after[sharedWallId])
        assertTrue(
            walls(model).count {
                it.id == sharedWallId ||
                    (it.axis.start.distanceTo(Point2D(2000.0, 0.0)) == 0.0 &&
                        it.axis.end.distanceTo(Point2D(2000.0, 1000.0)) == 0.0)
            } == 1
        )
        FloorPlan.validatePlan(after)

        send(EditorIntent.Undo)
        assertEquals(before, model.snapshot())
        assertEquals(before, state().planSnapshot)
        assertNotNull(model.getOrNull(sharedWallId))

        send(EditorIntent.Redo)
        assertEquals(after, model.snapshot())
        assertEquals(after, state().planSnapshot)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarHabitacionNoBorraParedesNiModificaVecinaYEsReversible() {
        model = GeometryModel()
        val setup = setupTwoRooms()
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        val initialState = model.snapshot()
        val wallsBefore = walls(model).toSet()
        val rightBefore = model.get(setup.rightRoomId) as RoomElement

        send(EditorIntent.SetSelection(Selection.Room(setup.leftRoomId)))
        send(EditorIntent.DeleteSelected)

        assertNull(state().errorMessage)
        assertNull(model.getOrNull(setup.leftRoomId))
        assertEquals(wallsBefore, walls(model).toSet())
        assertEquals(rightBefore, model.get(setup.rightRoomId))
        val afterRoomDelete = model.snapshot()
        FloorPlan.validatePlan(afterRoomDelete)

        send(EditorIntent.Undo)
        assertEquals(initialState, model.snapshot())
        send(EditorIntent.Redo)
        assertEquals(afterRoomDelete, model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedDivisoriaAmpliaVecinaYUndoRedoRestauraTodo() {
        model = GeometryModel()
        val setup = setupTwoRooms()
        FloorPlan.deleteRoom(model, setup.leftRoomId)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        val beforeWallDelete = model.snapshot()
        val rightBefore = model.get(setup.rightRoomId) as RoomElement
        assertEquals(6.0, rightBefore.areaM2(), 1e-9)

        send(EditorIntent.SetSelection(Selection.Wall(setup.dividerId)))
        send(EditorIntent.DeleteSelected)

        assertNull(state().errorMessage)
        assertNull(model.getOrNull(setup.dividerId))
        val rightAfter = model.get(setup.rightRoomId) as RoomElement
        assertEquals(12.0, rightAfter.areaM2(), 1e-9)
        assertEquals(6, rightAfter.wallIds.size)
        val afterWallDelete = model.snapshot()
        FloorPlan.validatePlan(afterWallDelete)

        send(EditorIntent.Undo)
        assertEquals(beforeWallDelete, model.snapshot())
        assertEquals(6.0, (model.get(setup.rightRoomId) as RoomElement).areaM2(), 1e-9)
        assertNotNull(model.getOrNull(setup.dividerId))

        send(EditorIntent.Redo)
        assertEquals(afterWallDelete, model.snapshot())
        assertEquals(12.0, (model.get(setup.rightRoomId) as RoomElement).areaM2(), 1e-9)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedDivisoriaEntreDosHabitacionesSeRechazaSinCambios() {
        model = GeometryModel()
        val setup = setupTwoRooms()
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        send(EditorIntent.SetSelection(Selection.Wall(setup.dividerId)))
        send(EditorIntent.DeleteSelected)

        assertNotNull(state().errorMessage)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertEquals(before, state().planSnapshot)
        FloorPlan.validatePlan(model.snapshot())
    }
}
