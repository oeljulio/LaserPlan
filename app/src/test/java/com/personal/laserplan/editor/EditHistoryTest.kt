package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.application.EditHistory
import com.personal.laserplan.editor.application.ElementDelta
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.TransactionException
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import org.junit.Assert.*
import org.junit.Test

class EditHistoryTest {

    private fun state(viewModel: EditorViewModel): EditorUiState = viewModel.state.value

    private fun buildSharedRoomPlan(model: GeometryModel): List<com.personal.laserplan.geometry.GeometryId> {
        val wBottomLeft = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val wBottomRight = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val wRight = FloorPlan.createWallAt(model, Point2D(400.0, 0.0), Point2D(400.0, 200.0), 100.0)
        val wTopRight = FloorPlan.createWallAt(model, Point2D(400.0, 200.0), Point2D(200.0, 200.0), 100.0)
        val wTopLeft = FloorPlan.createWallAt(model, Point2D(200.0, 200.0), Point2D(0.0, 200.0), 100.0)
        val wLeft = FloorPlan.createWallAt(model, Point2D(0.0, 200.0), Point2D(0.0, 0.0), 100.0)
        val sharedWall = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(200.0, 200.0), 100.0)

        val roomLeft = FloorPlan.createRoom(
            model,
            listOf(wBottomLeft, sharedWall, wTopLeft, wLeft),
            "Izquierda"
        )
        val roomRight = FloorPlan.createRoom(
            model,
            listOf(wBottomRight, wRight, wTopRight, sharedWall),
            "Derecha"
        )
        return listOf(roomLeft, roomRight, sharedWall)
    }

    @Test
    fun undoYRedoDeCreacionDeParedPreservaIdentidades() {
        val model = GeometryModel()
        val viewModel = EditorViewModel(model)

        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        val afterCreation = state(viewModel).planSnapshot
        assertEquals(1, afterCreation.values.count { it is WallElement })
        assertEquals(2, afterCreation.values.count { it is VertexElement })
        assertTrue(state(viewModel).canUndo)
        assertFalse(state(viewModel).canRedo)

        viewModel.onIntent(EditorIntent.Undo)

        assertTrue(state(viewModel).planSnapshot.isEmpty())
        assertFalse(state(viewModel).canUndo)
        assertTrue(state(viewModel).canRedo)

        viewModel.onIntent(EditorIntent.Redo)

        assertEquals(afterCreation, state(viewModel).planSnapshot)
        assertEquals(afterCreation, model.snapshot())
        assertTrue(state(viewModel).canUndo)
        assertFalse(state(viewModel).canRedo)
    }

    @Test
    fun undoDeMovimientoDeVerticeRestauraParedYHueco() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
        FloorPlan.addOpening(
            model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val startVertex = model.snapshot().values
            .filterIsInstance<VertexElement>()
            .first { it.position == Point2D(0.0, 0.0) }

        val viewModel = EditorViewModel(model)
        val before = model.snapshot()

        viewModel.onIntent(EditorIntent.SetSelection(Selection.Vertex(startVertex.id)))
        viewModel.onIntent(EditorIntent.MoveSelectedVertex(-100.0, 0.0))

        val movedSnapshot = model.snapshot()
        assertNotEquals(before, movedSnapshot)
        val movedWall = movedSnapshot[wallId] as WallElement
        assertEquals(-100.0, movedWall.axis.start.x, 0.001)
        val movedOpening = movedSnapshot.values.filterIsInstance<WallOpeningElement>().first()
        assertEquals(400.0, movedOpening.placement.start.x, 0.001)

        viewModel.onIntent(EditorIntent.Undo)

        assertEquals(before, model.snapshot())
        assertEquals(before, state(viewModel).planSnapshot)

        viewModel.onIntent(EditorIntent.Redo)

        assertEquals(movedSnapshot, model.snapshot())
    }

    @Test
    fun undoYRedoDeEspesorEnParedCompartidaConservaHabitaciones() {
        val model = GeometryModel()
        val (roomLeftId, roomRightId, sharedWallId) = buildSharedRoomPlan(model).let {
            Triple(it[0], it[1], it[2])
        }
        val viewModel = EditorViewModel(model)
        val before = model.snapshot()

        viewModel.onIntent(EditorIntent.SetSelection(Selection.Wall(sharedWallId)))
        viewModel.onIntent(EditorIntent.ApplyThickness(250.0))

        val after = model.snapshot()
        assertEquals(250.0, (after[sharedWallId] as WallElement).thicknessMm, 0.001)
        val roomsAfter = after.values.filterIsInstance<RoomElement>()
        assertEquals(2, roomsAfter.size)
        assertNotNull(after[roomLeftId])
        assertNotNull(after[roomRightId])
        assertEquals(
            (before[roomLeftId] as RoomElement).wallIds,
            (after[roomLeftId] as RoomElement).wallIds
        )
        assertEquals(
            (before[roomRightId] as RoomElement).wallIds,
            (after[roomRightId] as RoomElement).wallIds
        )

        viewModel.onIntent(EditorIntent.Undo)

        assertEquals(before, model.snapshot())
        assertEquals(
            (before[roomLeftId] as RoomElement).outline,
            (model.snapshot()[roomLeftId] as RoomElement).outline
        )
        assertEquals(
            (before[roomRightId] as RoomElement).outline,
            (model.snapshot()[roomRightId] as RoomElement).outline
        )
    }

    @Test
    fun undoYRedoDeMovimientoDeVerticeConHabitacionesCompartidas() {
        val model = GeometryModel()
        val (roomLeftId, roomRightId, sharedWallId) = buildSharedRoomPlan(model).let {
            Triple(it[0], it[1], it[2])
        }
        val viewModel = EditorViewModel(model)
        val before = model.snapshot()
        val sharedVertex = before.values
            .filterIsInstance<VertexElement>()
            .first { it.position == Point2D(200.0, 0.0) }

        viewModel.onIntent(EditorIntent.SetSelection(Selection.Vertex(sharedVertex.id)))
        viewModel.onIntent(EditorIntent.MoveSelectedVertex(200.0, 50.0))

        assertNull(state(viewModel).errorMessage)
        val moved = model.snapshot()
        assertNotEquals(before, moved)
        val leftAfter = moved[roomLeftId] as RoomElement
        val rightAfter = moved[roomRightId] as RoomElement
        assertTrue(leftAfter.outline.contains(Point2D(200.0, 50.0)))
        assertTrue(rightAfter.outline.contains(Point2D(200.0, 50.0)))
        assertEquals(
            (before[roomLeftId] as RoomElement).wallIds,
            leftAfter.wallIds
        )
        assertEquals(
            (before[roomRightId] as RoomElement).wallIds,
            rightAfter.wallIds
        )
        assertEquals(sharedWallId, leftAfter.wallIds[1])
        assertEquals(sharedWallId, rightAfter.wallIds[3])

        viewModel.onIntent(EditorIntent.Undo)

        assertEquals(before, model.snapshot())
        assertEquals(before, state(viewModel).planSnapshot)

        viewModel.onIntent(EditorIntent.Redo)

        assertEquals(moved, model.snapshot())
        assertEquals(moved, state(viewModel).planSnapshot)
    }

    @Test
    fun nuevaEdicionLimpiaRehacer() {
        val model = GeometryModel()
        val viewModel = EditorViewModel(model)

        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        viewModel.onIntent(EditorIntent.Undo)
        assertTrue(state(viewModel).canRedo)
        assertTrue(state(viewModel).planSnapshot.isEmpty())

        // Estado del modelo vacío tras deshacer; crear una pared nueva
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 400.0)))

        assertFalse(state(viewModel).canRedo)
        assertTrue(state(viewModel).canUndo)
        assertEquals(
            1,
            state(viewModel).planSnapshot.values.count { it is WallElement }
        )
    }

    @Test
    fun historialRechazaEstadoObsoletoTrasMutacionExterna() {
        val model = GeometryModel()
        val viewModel = EditorViewModel(model)

        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        // Mutación externa al historial (incrementa la revisión del modelo)
        FloorPlan.createWallAt(model, Point2D(1000.0, 1000.0), Point2D(1500.0, 1000.0), 100.0)
        val beforeUndoAttempt = model.snapshot()

        viewModel.onIntent(EditorIntent.Undo)

        assertNotNull(state(viewModel).errorMessage)
        assertEquals(beforeUndoAttempt, model.snapshot())
        assertEquals(
            2,
            state(viewModel).planSnapshot.values.count { it is WallElement }
        )
        assertTrue(state(viewModel).canUndo)
    }

    @Test
    fun undoYRedoMultipleSecuencial() {
        val model = GeometryModel()
        val viewModel = EditorViewModel(model)

        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))
        val afterFirst = state(viewModel).planSnapshot

        // La cadena continúa desde el extremo de la primera pared
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(600.0, 400.0)))
        val afterSecond = state(viewModel).planSnapshot
        assertEquals(2, afterSecond.values.count { it is WallElement })

        viewModel.onIntent(EditorIntent.Undo)
        assertEquals(afterFirst, state(viewModel).planSnapshot)
        viewModel.onIntent(EditorIntent.Undo)
        assertTrue(state(viewModel).planSnapshot.isEmpty())

        viewModel.onIntent(EditorIntent.Redo)
        assertEquals(afterFirst, state(viewModel).planSnapshot)
        viewModel.onIntent(EditorIntent.Redo)
        assertEquals(afterSecond, state(viewModel).planSnapshot)
        assertEquals(afterSecond, model.snapshot())
    }

    @Test
    fun undoYRedoDeDeltaMixtoConAltaYBaja() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
        val openingA = FloorPlan.addOpening(
            model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val history = EditHistory()
        history.bind(model.currentRevision())
        val before = model.snapshot()

        val wall = model.get(wallId) as WallElement
        val baseOpening = model.get(openingA) as WallOpeningElement
        val newOpeningId = com.personal.laserplan.geometry.GeometryId.generate()
        val newOpening = baseOpening.copy(
            id = newOpeningId,
            offsetFromStartMm = 800.0,
            placement = com.personal.laserplan.geometry.PlanGeometry.openingSpan(wall, 800.0, baseOpening.widthMm)
        )
        val tx = model.beginTransaction()
        tx.applyRemoval(openingA)
        tx.applyChange(newOpening)
        tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        tx.commit(model)

        val after = model.snapshot()
        history.record(
            EditorMessage(R.string.app_name),
            ElementDelta.between(before, after),
            model.currentRevision()
        )

        history.undo(model)
        assertEquals(before, model.snapshot())
        assertTrue(model.snapshot().containsKey(openingA))
        assertFalse(model.snapshot().containsKey(newOpeningId))

        history.redo(model)
        assertEquals(after, model.snapshot())
        assertFalse(model.snapshot().containsKey(openingA))
        assertTrue(model.snapshot().containsKey(newOpeningId))
    }

    @Test
    fun capacidadDelHistorialDescartaEntradasAntiguas() {
        val model = GeometryModel()
        val history = EditHistory(capacity = 2)
        history.bind(model.currentRevision())

        repeat(3) { index ->
            val before = model.snapshot()
            val x = index * 500.0
            FloorPlan.createWallAt(
                model,
                Point2D(x, 0.0),
                Point2D(x + 200.0, 0.0),
                100.0
            )
            val after = model.snapshot()
            history.record(
                label = EditorMessage(R.string.app_name),
                delta = ElementDelta.between(before, after),
                revisionAfter = model.currentRevision()
            )
        }

        assertTrue(history.canUndo)
        history.undo(model)
        history.undo(model)
        assertFalse(history.canUndo)
        try {
            history.undo(model)
            fail("Debe rechazar deshacer sin entradas")
        } catch (_: TransactionException) {
            // Esperado
        }
    }

    @Test
    fun undoDeCreacionDeHabitacionNoEliminaParedes() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(100.0, 0.0), Point2D(100.0, 100.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(100.0, 100.0), Point2D(0.0, 100.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(0.0, 100.0), Point2D(0.0, 0.0), 100.0)

        val viewModel = EditorViewModel(model)
        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.ROOM))
        val interior = state(viewModel).viewport.worldToScreen(Point2D(50.0, 50.0))
        viewModel.onIntent(EditorIntent.Tap(interior))
        viewModel.onIntent(EditorIntent.ConfirmRoomCreation())

        val createdRooms = state(viewModel).planSnapshot.values
            .filterIsInstance<RoomElement>()
        assertEquals(1, createdRooms.size)
        val roomId = createdRooms.first().id

        viewModel.onIntent(EditorIntent.Undo)

        assertEquals(
            0,
            state(viewModel).planSnapshot.values.count { it is RoomElement }
        )
        assertEquals(
            4,
            state(viewModel).planSnapshot.values.count { it is WallElement }
        )
        assertEquals(
            4,
            state(viewModel).planSnapshot.values.count { it is VertexElement }
        )

        viewModel.onIntent(EditorIntent.Redo)

        val redoneRooms = state(viewModel).planSnapshot.values
            .filterIsInstance<RoomElement>()
        assertEquals(1, redoneRooms.size)
        assertEquals(roomId, redoneRooms.first().id)
    }

    @Test
    fun operacionSinCambioEfectivoNoInvalidaElHistorial() {
        val model = GeometryModel()
        val viewModel = EditorViewModel(model)
        viewModel.onIntent(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        viewModel.onIntent(EditorIntent.SetMode(EditorMode.WALL))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        viewModel.onIntent(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        val wall = state(viewModel).planSnapshot.values.filterIsInstance<WallElement>().first()
        assertEquals(200.0, wall.thicknessMm, 0.001)

        // Mismo espesor: la transacción se confirma pero no hay delta que registrar
        viewModel.onIntent(EditorIntent.SetSelection(Selection.Wall(wall.id)))
        viewModel.onIntent(EditorIntent.ApplyThickness(200.0))
        assertNull(state(viewModel).errorMessage)

        // El historial sigue siendo válido para deshacer la creación anterior
        viewModel.onIntent(EditorIntent.Undo)
        assertTrue(state(viewModel).planSnapshot.isEmpty())
    }

    @Test
    fun operacionFallidaNoRegistraHistorialNiRompeElModelo() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val viewModel = EditorViewModel(model)
        val before = model.snapshot()

        viewModel.onIntent(EditorIntent.SetSelection(Selection.Opening(openingId)))
        viewModel.onIntent(EditorIntent.ApplyOpeningWidth(5000.0))

        assertNotNull(state(viewModel).errorMessage)
        assertEquals(before, model.snapshot())
        assertFalse(state(viewModel).canUndo)
    }
}
