package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.edit.HitTester
import com.personal.laserplan.geometry.edit.SnapContext
import com.personal.laserplan.geometry.edit.SnapEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EditorF2Test {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun canvas(width: Double = 1000.0, height: Double = 1000.0) {
        send(EditorIntent.SetCanvasSize(width, height))
    }

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun seleccionDirectaPorToqueSinHerramientaSeleccionar() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val bottomWall = model.snapshot().values
            .filterIsInstance<WallElement>()
            .first { kotlin.math.abs(it.axis.start.y) < 1e-6 && kotlin.math.abs(it.axis.end.y) < 1e-6 }
        val doorId = FloorPlan.addOpening(
            model,
            bottomWall.id,
            OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val circleId = FloorPlan.createCircle(model, Point2D(1000.0, 500.0), 120.0)
        val room = model.snapshot().values.filterIsInstance<RoomElement>().single()
        viewModel = EditorViewModel(model)
        canvas()

        assertEquals(EditorMode.SELECT, state().mode)
        assertNull(state().selectedCategory)

        // Círculo directamente desde el modo inicial de edición.
        send(EditorIntent.Tap(screen(1000.0, 500.0)))
        assertEquals(Selection.Circle(circleId), state().selection)

        // Hueco.
        send(EditorIntent.Tap(screen(900.0, 0.0)))
        assertEquals(Selection.Opening(doorId), state().selection)

        // Pared (lejos del hueco y de vértices).
        send(EditorIntent.Tap(screen(200.0, 0.0)))
        assertEquals(Selection.Wall(bottomWall.id), state().selection)

        // Habitación en su interior, lejos del círculo.
        send(EditorIntent.Tap(screen(1500.0, 700.0)))
        assertEquals(Selection.Room(room.id), state().selection)

        // Toque en vacío limpia la selección.
        send(EditorIntent.Tap(screen(5000.0, 5000.0)))
        assertEquals(Selection.None, state().selection)
    }

    @Test
    fun paredLongitudEspesorAlturaAnguloYPosicionConUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))

        val initial = model.snapshot()
        send(EditorIntent.ApplyThickness(250.0))
        send(EditorIntent.SetWallHeight(2800.0))
        send(EditorIntent.SetWallLength(3000.0))
        send(EditorIntent.SetWallAngle(90.0))

        assertNull(state().errorMessage)
        val wall = model.get(wallId) as WallElement
        assertEquals(250.0, wall.thicknessMm, 1e-6)
        assertEquals(2800.0, wall.heightMm, 1e-6)
        assertEquals(3000.0, wall.lengthMm, 1e-4)
        assertEquals(0.0, wall.axis.end.x, 1e-4)
        assertEquals(3000.0, wall.axis.end.y, 1e-4)

        val afterEdits = model.snapshot()
        send(EditorIntent.Undo)
        val afterUndoAngle = model.get(wallId) as WallElement
        assertEquals(3000.0, afterUndoAngle.axis.end.x, 1e-4)
        assertEquals(0.0, afterUndoAngle.axis.end.y, 1e-4)
        send(EditorIntent.Redo)
        val afterRedoAngle = model.get(wallId) as WallElement
        assertEquals(0.0, afterRedoAngle.axis.end.x, 1e-4)
        assertEquals(3000.0, afterRedoAngle.axis.end.y, 1e-4)
        assertEquals(afterEdits, model.snapshot())

        // Posición del extremo inicial (define la posición de la pared).
        send(EditorIntent.SetWallPosition(100.0, 200.0))
        assertNull(state().errorMessage)
        val moved = model.get(wallId) as WallElement
        assertEquals(100.0, moved.axis.start.x, 1e-6)
        assertEquals(200.0, moved.axis.start.y, 1e-6)
        assertEquals(0.0, moved.axis.end.x, 1e-4)
        assertEquals(3000.0, moved.axis.end.y, 1e-4)

        // Valores inválidos no modifican el modelo.
        val beforeInvalid = model.snapshot()
        send(EditorIntent.SetWallLength(-5.0))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())
        send(EditorIntent.SetWallHeight(Double.NaN))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())
        send(EditorIntent.ApplyThickness(0.0))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())

        // El historial conserva el estado inicial alcanzable mediante undo.
        while (state().canUndo) {
            send(EditorIntent.Undo)
        }
        assertEquals(initial, model.snapshot())
    }

    @Test
    fun editarLongitudDeParedCompartidaActualizaHabitacionAtomicamente() {
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val bottomWallId = rectangle.wallIds.first()
        val roomId = rectangle.roomId!!
        val before = model.snapshot()
        val roomBefore = before[roomId] as RoomElement
        assertNotNull(roomBefore)

        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(bottomWallId)))
        send(EditorIntent.SetWallLength(1500.0))

        assertNull(state().errorMessage)
        val bottom = model.get(bottomWallId) as WallElement
        assertEquals(1500.0, bottom.lengthMm, 1e-4)
        val roomAfter = model.get(roomId) as RoomElement
        assertTrue(roomAfter.outline.any { it.distanceTo(Point2D(1500.0, 0.0)) <= 1e-6 })
        assertEquals(roomBefore.wallIds, roomAfter.wallIds)
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Undo)
        assertEquals(before, model.snapshot())
        send(EditorIntent.Redo)
        assertEquals(1500.0, (model.get(bottomWallId) as WallElement).lengthMm, 1e-4)
    }

    @Test
    fun puertaYVentanaDimensionesPosicionCaraYEliminacionSegura() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Opening(openingId)))

        send(EditorIntent.ApplyOpeningWidth(700.0))
        send(EditorIntent.ApplyOpeningHeight(2000.0))
        send(EditorIntent.SetOpeningOffset(300.0))
        send(EditorIntent.FlipOpeningFace)
        assertNull(state().errorMessage)

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(700.0, opening.widthMm, 1e-6)
        assertEquals(2000.0, opening.heightMm, 1e-6)
        assertEquals(300.0, opening.offsetFromStartMm, 1e-6)
        assertEquals(Point2D(300.0, 0.0), opening.placement.start)
        assertEquals(Point2D(1000.0, 0.0), opening.placement.end)
        assertEquals(WallFace.RIGHT, opening.referenceFace)
        FloorPlan.validatePlan(model.snapshot())

        val beforeInvalid = model.snapshot()
        send(EditorIntent.ApplyOpeningWidth(5000.0))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())
        send(EditorIntent.SetOpeningOffset(-1.0))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())

        send(EditorIntent.DeleteSelected)
        assertNull(model.getOrNull(openingId))
        assertTrue(state().selection is Selection.None)
        send(EditorIntent.Undo)
        val restored = model.getOrNull(openingId) as? WallOpeningElement
        assertNotNull(restored)
        assertEquals(openingId, restored!!.id)
        assertEquals(700.0, restored.widthMm, 1e-6)
        assertEquals(WallFace.RIGHT, restored.referenceFace)
    }

    @Test
    fun habitacionNombreSuperficiePerimetroYPropiedadesDerivadas() {
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val roomId = rectangle.roomId!!
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Room(roomId)))

        val room = model.get(roomId) as RoomElement
        assertEquals(2.0, room.areaM2(), 1e-6)
        assertEquals(6000.0, room.perimeterMm(), 1e-4)
        assertEquals(6.0, room.perimeterM(), 1e-6)

        send(EditorIntent.RenameRoom("Salón"))
        assertEquals("Salón", (model.get(roomId) as RoomElement).name)
        assertNull(state().errorMessage)

        // Cambiar el espesor no altera el contorno derivado de la habitación.
        val outlineBefore = (model.get(roomId) as RoomElement).outline
        val wallId = rectangle.wallIds.first()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.ApplyThickness(300.0))
        val roomAfterThickness = model.get(roomId) as RoomElement
        assertEquals(outlineBefore, roomAfterThickness.outline)
        assertEquals(2.0, roomAfterThickness.areaM2(), 1e-6)
        assertEquals(6.0, roomAfterThickness.perimeterM(), 1e-6)

        // Renombrar con nombre vacío se rechaza.
        send(EditorIntent.SetSelection(Selection.Room(roomId)))
        send(EditorIntent.RenameRoom("   "))
        assertNotNull(state().errorMessage)
        assertEquals("Salón", (model.get(roomId) as RoomElement).name)
    }

    @Test
    fun circuloCentroRadioValidacionYEliminacionConUndo() {
        val circleId = FloorPlan.createCircle(model, Point2D(100.0, 200.0), 300.0)
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Circle(circleId)))

        send(EditorIntent.SetCircleRadius(500.0))
        send(EditorIntent.SetCircleCenter(-50.0, 75.0))
        assertNull(state().errorMessage)
        val circle = model.get(circleId) as CircleElement
        assertEquals(500.0, circle.radiusMm, 1e-6)
        assertEquals(Point2D(-50.0, 75.0), circle.center)

        val beforeInvalid = model.snapshot()
        send(EditorIntent.SetCircleRadius(0.0))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())
        send(EditorIntent.SetCircleCenter(Double.NaN, 0.0))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())

        send(EditorIntent.DeleteSelected)
        assertNull(model.getOrNull(circleId))
        send(EditorIntent.Undo)
        assertNotNull(model.getOrNull(circleId))
    }

    @Test
    fun borradoSeguroDeParedYVerticeValidaIntegridad() {
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val wallId = rectangle.wallIds.first()
        val roomId = rectangle.roomId!!
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            200.0,
            400.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val vertexId = rectangle.vertexIds.first()
        viewModel = EditorViewModel(model)
        canvas()

        // Pared referenciada por habitación: rechazo sin cambios.
        val beforeWallDelete = model.snapshot()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.DeleteSelected)
        assertNotNull(state().errorMessage)
        assertEquals(beforeWallDelete, model.snapshot())
        send(EditorIntent.ClearMessages)

        // Vértice conectado a paredes: rechazo sin cambios.
        send(EditorIntent.SetSelection(Selection.Vertex(vertexId)))
        send(EditorIntent.DeleteSelected)
        assertNotNull(state().errorMessage)
        assertEquals(beforeWallDelete, model.snapshot())

        // Eliminar la habitación permite eliminar la pared con su hueco en cascada.
        send(EditorIntent.SetSelection(Selection.Room(roomId)))
        send(EditorIntent.DeleteSelected)
        assertNull(model.getOrNull(roomId))
        val beforeCascade = model.snapshot()
        assertNotNull(beforeCascade[wallId])
        assertNotNull(beforeCascade[openingId])

        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.DeleteSelected)
        assertNull(model.getOrNull(wallId))
        assertNull(model.getOrNull(openingId))
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Undo)
        assertEquals(beforeCascade, model.snapshot())
        assertNotNull(model.getOrNull(wallId))
        assertNotNull(model.getOrNull(openingId))
    }

    @Test
    fun eliminarParedAisladaLimpiaVerticesHuerfanosYEsReversible() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val startVertexId = wall.startVertexId
        val endVertexId = wall.endVertexId
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            200.0,
            400.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val beforeDelete = model.snapshot()
        viewModel = EditorViewModel(model)
        canvas()

        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.DeleteSelected)

        assertNull(state().errorMessage)
        assertNull(model.getOrNull(wallId))
        assertNull(model.getOrNull(openingId))
        assertNull(model.getOrNull(startVertexId))
        assertNull(model.getOrNull(endVertexId))
        assertNull(state().planSnapshot[wallId])
        assertNull(state().planSnapshot[openingId])
        assertNull(state().planSnapshot[startVertexId])
        assertNull(state().planSnapshot[endVertexId])
        FloorPlan.validatePlan(model.snapshot())

        // Los vértices eliminados no son seleccionables ni candidatos de snap.
        assertNull(HitTester.hitVertex(model, Point2D(0.0, 0.0), 50.0))
        assertNull(HitTester.hitVertex(model, Point2D(1000.0, 0.0), 50.0))
        val snapStart = SnapEngine.snap(
            model,
            Point2D(0.0, 0.0),
            50.0,
            SnapContext(gridEnabled = false)
        )
        val snapEnd = SnapEngine.snap(
            model,
            Point2D(1000.0, 0.0),
            50.0,
            SnapContext(gridEnabled = false)
        )
        assertNull(snapStart.candidate)
        assertNull(snapEnd.candidate)

        // Undo restaura pared, hueco y ambos vértices con sus identidades exactas.
        assertTrue(state().canUndo)
        send(EditorIntent.Undo)
        assertEquals(beforeDelete, model.snapshot())
        assertNotNull(model.getOrNull(wallId))
        assertNotNull(model.getOrNull(openingId))
        assertNotNull(model.getOrNull(startVertexId))
        assertNotNull(model.getOrNull(endVertexId))
        assertTrue(state().canRedo)

        // Redo vuelve a eliminar pared, hueco y vértices huérfanos de forma atómica.
        send(EditorIntent.Redo)
        assertNull(model.getOrNull(wallId))
        assertNull(model.getOrNull(openingId))
        assertNull(model.getOrNull(startVertexId))
        assertNull(model.getOrNull(endVertexId))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedPreservaVerticesCompartidosYRelacionesDeHabitacion() {
        val firstWallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val secondWallId = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 0.0),
            Point2D(1000.0, 1000.0),
            200.0
        )
        val firstWall = model.get(firstWallId) as WallElement
        val freeVertexId = firstWall.startVertexId
        val sharedVertexId = firstWall.endVertexId
        assertTrue(
            sharedVertexId == (model.get(secondWallId) as WallElement).startVertexId ||
                sharedVertexId == (model.get(secondWallId) as WallElement).endVertexId
        )
        val roomRectangle = FloorPlan.createRectangle(
            model,
            Point2D(5000.0, 5000.0),
            Point2D(6000.0, 6000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val roomId = roomRectangle.roomId!!
        val roomOutlineBefore = (model.get(roomId) as RoomElement).outline
        val beforeDelete = model.snapshot()
        viewModel = EditorViewModel(model)
        canvas()

        send(EditorIntent.SetSelection(Selection.Wall(firstWallId)))
        send(EditorIntent.DeleteSelected)

        assertNull(state().errorMessage)
        assertNull(model.getOrNull(firstWallId))
        assertNull(model.getOrNull(freeVertexId))
        assertNotNull(model.getOrNull(sharedVertexId))
        assertNotNull(model.getOrNull(secondWallId))
        assertNotNull(model.getOrNull((model.get(secondWallId) as WallElement).endVertexId))
        assertNotNull(model.getOrNull(roomId))
        assertEquals(roomOutlineBefore, (model.get(roomId) as RoomElement).outline)
        FloorPlan.validatePlan(model.snapshot())
        assertEquals(sharedVertexId, HitTester.hitVertex(model, Point2D(1000.0, 0.0), 50.0)?.id)

        send(EditorIntent.Undo)
        assertEquals(beforeDelete, model.snapshot())
        send(EditorIntent.Redo)
        assertNull(model.getOrNull(freeVertexId))
        assertNotNull(model.getOrNull(sharedVertexId))
        assertNotNull(model.getOrNull(roomId))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun categoriasDeHerramientasYMedicionTemporal() {
        assertNull(state().selectedCategory)
        send(EditorIntent.SetToolCategory(ToolCategory.BUILD))
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        send(EditorIntent.SetMode(EditorMode.WALL))
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        send(EditorIntent.SetMode(EditorMode.GEOMETRY_RECTANGLE))
        assertEquals(ToolCategory.DRAWING, state().selectedCategory)
        send(EditorIntent.SetMode(EditorMode.MEASURE))
        assertEquals(ToolCategory.MEASURE, state().selectedCategory)
        canvas()

        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertNotNull(state().measureStart)
        assertNull(state().measureEnd)
        send(EditorIntent.Tap(screen(3000.0, 500.0)))
        assertNotNull(state().measureEnd)
        val start = state().measureStart!!
        val end = state().measureEnd!!
        assertEquals(kotlin.math.hypot(3000.0, 500.0), start.distanceTo(end), 1e-4)
        assertEquals(R.string.status_measure_distance, state().statusMessage?.resId)
        // La medición es temporal: no muta el modelo ni el historial.
        assertTrue(model.snapshot().isEmpty())
        assertFalse(state().canUndo)
    }

    @Test
    fun arrastreDeGripDeVerticeConSnapYUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val endVertexId = wall.endVertexId
        val initial = model.snapshot()
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))

        send(EditorIntent.BeginVertexDrag(endVertexId))
        assertEquals(endVertexId, state().dragVertexId)
        assertEquals(Selection.Vertex(endVertexId), state().selection)
        send(EditorIntent.UpdateVertexDrag(Point2D(1500.0, 0.0)))
        assertEquals(Point2D(1500.0, 0.0), state().dragPreviewPosition)
        val preview = state().dragPreviewPosition!!
        send(EditorIntent.EndVertexDrag)

        assertNull(state().dragVertexId)
        assertNull(state().errorMessage)
        val vertex = model.get(endVertexId) as VertexElement
        assertEquals(preview, vertex.position)
        assertEquals(1500.0, (model.get(wallId) as WallElement).lengthMm, 1e-4)

        send(EditorIntent.Undo)
        assertEquals(initial, model.snapshot())
        send(EditorIntent.Redo)
        assertEquals(Point2D(1500.0, 0.0), (model.get(endVertexId) as VertexElement).position)
    }

    @Test
    fun arrastreDeVerticeExcluyeParedYVerticeIncidentesPeroNoParedesAjenas() {
        val wallAId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wallA = model.get(wallAId) as WallElement
        val draggedVertexId = wallA.startVertexId
        FloorPlan.createWallAt(
            model,
            Point2D(0.0, 500.0),
            Point2D(1000.0, 500.0),
            200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetGrid(false, 100.0))

        send(EditorIntent.BeginVertexDrag(draggedVertexId))
        // Cerca del eje de la pared incidente (excluida): no debe engancharse.
        send(EditorIntent.UpdateVertexDrag(Point2D(505.0, 5.0)))
        assertEquals(Point2D(505.0, 5.0), state().dragPreviewPosition)
        assertNull(state().snapCandidate)

        // Cerca de una pared no incidente: conserva el snapping normal.
        send(EditorIntent.UpdateVertexDrag(Point2D(500.0, 505.0)))
        assertEquals(Point2D(500.0, 500.0), state().dragPreviewPosition)
        assertNotNull(state().snapCandidate)

        send(EditorIntent.CancelVertexDrag)
        assertNull(state().dragVertexId)
        assertNull(state().dragPreviewPosition)
        assertNull(state().snapCandidate)
    }
}
