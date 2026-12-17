package com.personal.laserplan.editor

import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Flujo de editor para creación de habitaciones por toque interior,
 * previsualización/confirmación, listados, edición de número/nombre y
 * recálculo de la etiqueta con Undo/Redo.
 */
class RoomListingsEditorTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun screen(world: Point2D): ScreenPoint =
        state().viewport.worldToScreen(world)

    private fun tapWorld(point: Point2D) {
        send(EditorIntent.Tap(screen(point)))
    }

    private fun canvas() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
    }

    private fun rooms(): List<RoomElement> =
        state().planSnapshot.values.filterIsInstance<RoomElement>()

    private fun createClosedRectangle(
        minX: Double,
        minY: Double,
        maxX: Double,
        maxY: Double
    ): List<com.personal.laserplan.geometry.GeometryId> {
        val corners = listOf(
            Point2D(minX, minY),
            Point2D(maxX, minY),
            Point2D(maxX, maxY),
            Point2D(minX, maxY)
        )
        val ids = ArrayList<com.personal.laserplan.geometry.GeometryId>()
        for (i in corners.indices) {
            ids.add(
                FloorPlan.createWallAt(
                    model,
                    corners[i],
                    corners[(i + 1) % corners.size],
                    200.0
                )
            )
        }
        return ids
    }

    private fun strictlyInside(points: List<Point2D>, point: Point2D): Boolean {
        if (!PlanGeometry.polygonContains(points, point)) return false
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            if (PlanGeometry.distancePointToSegment(point, Segment(a, b)) <=
                GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                return false
            }
        }
        return true
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun toqueInteriorPrevisualizaCancelaRechazaInvalidosYConfirmaConUndoRedo() {
        createClosedRectangle(0.0, 0.0, 4000.0, 3000.0)
        val wallsBefore = model.snapshot().values.filterIsInstance<WallElement>().toList()
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetMode(EditorMode.ROOM))

        // Toque interior: solo previsualiza; no muta modelo ni historial.
        tapWorld(Point2D(2000.0, 1500.0))
        assertNotNull(state().roomCreationPreview)
        assertEquals(Point2D(2000.0, 1500.0), state().roomCreationPoint)
        assertEquals(12.0, state().roomCreationPreview!!.areaM2(), 1e-6)
        assertNull(state().errorMessage)
        assertTrue(rooms().isEmpty())
        assertTrue(state().roomListings.isEmpty())
        assertFalse(state().canUndo)

        send(EditorIntent.CancelRoomCreation)
        assertNull(state().roomCreationPreview)
        assertNull(state().roomCreationPoint)
        assertTrue(rooms().isEmpty())

        // Sobre pared y fuera del recinto se rechazan sin previsualización.
        tapWorld(Point2D(2000.0, 0.0))
        assertNotNull(state().errorMessage)
        assertNull(state().roomCreationPreview)
        assertTrue(rooms().isEmpty())

        tapWorld(Point2D(8000.0, 1000.0))
        assertNotNull(state().errorMessage)
        assertNull(state().roomCreationPreview)
        assertTrue(rooms().isEmpty())

        // Confirmación con campos vacíos: número y nombre automáticos.
        tapWorld(Point2D(2000.0, 1500.0))
        assertNotNull(state().roomCreationPreview)
        assertNull(state().errorMessage)
        send(EditorIntent.ConfirmRoomCreation())
        assertNull(state().errorMessage)
        assertNull(state().roomCreationPreview)
        val created = rooms().single()
        assertEquals("001", created.number)
        assertEquals("Área 1", created.name)
        assertEquals(Selection.Room(created.id), state().selection)
        assertEquals(1, state().roomListings.size)
        assertEquals("001", state().roomListings.single().number)
        assertTrue(strictlyInside(created.outline, state().roomListings.single().labelPointMm))
        assertTrue(state().canUndo)

        // Duplicado sobre la misma cara: rechazo atómico.
        tapWorld(Point2D(1500.0, 1000.0))
        assertNotNull(state().errorMessage)
        assertNull(state().roomCreationPreview)
        assertEquals(1, rooms().size)

        // Undo elimina solo la habitación; Redo conserva identidad y metadatos.
        send(EditorIntent.Undo)
        assertNull(state().errorMessage)
        assertTrue(rooms().isEmpty())
        assertTrue(state().roomListings.isEmpty())
        assertEquals(
            wallsBefore.map { it.id }.toSet(),
            state().planSnapshot.values.filterIsInstance<WallElement>().map { it.id }.toSet()
        )
        send(EditorIntent.Redo)
        val restored = rooms().single()
        assertEquals(created.id, restored.id)
        assertEquals("001", restored.number)
        assertEquals("Área 1", restored.name)
        assertEquals(listOf("001"), state().roomListings.map { it.number })
    }

    @Test
    fun dosHabitacionesContiguasListadosEdicionSinDuplicadosYUndoRedo() {
        createClosedRectangle(0.0, 0.0, 4000.0, 3000.0)
        val partition = FloorPlan.createWallBetweenDetailed(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 3000.0)),
            200.0
        )
        val partitionId = partition.wallIds.single()
        val wallCountBefore = model.snapshot().values.count { it is WallElement }
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetMode(EditorMode.ROOM))

        tapWorld(Point2D(1000.0, 1500.0))
        send(EditorIntent.ConfirmRoomCreation("", ""))
        val leftId = rooms().single().id
        tapWorld(Point2D(3000.0, 1500.0))
        send(EditorIntent.ConfirmRoomCreation("005", "Salón"))
        assertEquals(2, rooms().size)
        val left = model.get(leftId) as RoomElement
        val right = rooms().first { it.id != leftId }
        assertEquals("001", left.number)
        assertEquals("Área 1", left.name)
        assertEquals("005", right.number)
        assertEquals("Salón", right.name)
        assertTrue(partitionId in left.wallIds)
        assertTrue(partitionId in right.wallIds)
        assertEquals(
            wallCountBefore,
            state().planSnapshot.values.count { it is WallElement }
        )

        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertFalse(state().isRoomsListingOpen)
        send(
            EditorIntent.ActivateModality(
                com.personal.laserplan.editor.navigation.EditorToolCatalog.roomsListingModalityId
            )
        )
        assertTrue(state().isRoomsListingOpen)
        assertEquals(listOf("001", "005"), state().roomListings.map { it.number })
        assertEquals(listOf("Área 1", "Salón"), state().roomListings.map { it.name })

        // Número duplicado rechazado sin modificar el modelo.
        val beforeDuplicate = model.snapshot()
        send(EditorIntent.UpdateRoom(right.id, "001", "Cocina"))
        assertNotNull(state().errorMessage)
        assertEquals(beforeDuplicate, model.snapshot())

        // Edición válida conserva identidad, paredes y contorno.
        val rightWalls = right.wallIds
        val rightOutline = right.outline
        send(EditorIntent.UpdateRoom(right.id, "006", "Cocina"))
        assertNull(state().errorMessage)
        val updated = model.get(right.id) as RoomElement
        assertEquals("006", updated.number)
        assertEquals("Cocina", updated.name)
        assertEquals(rightWalls, updated.wallIds)
        assertEquals(rightOutline, updated.outline)
        assertEquals(listOf("001", "006"), state().roomListings.map { it.number })

        send(EditorIntent.Undo)
        val undone = model.get(right.id) as RoomElement
        assertEquals("005", undone.number)
        assertEquals("Salón", undone.name)
        assertEquals(listOf("001", "005"), state().roomListings.map { it.number })
        send(EditorIntent.Redo)
        val redone = model.get(right.id) as RoomElement
        assertEquals("006", redone.number)
        assertEquals("Cocina", redone.name)

        // RenameRoom histórico sigue funcionando y conserva el número actual.
        send(EditorIntent.SetSelection(Selection.Room(right.id)))
        send(EditorIntent.RenameRoom("Comedor"))
        assertNull(state().errorMessage)
        val renamed = model.get(right.id) as RoomElement
        assertEquals("006", renamed.number)
        assertEquals("Comedor", renamed.name)

        // Nombre o número vacíos en edición se rechazan atómicamente.
        val beforeInvalid = model.snapshot()
        send(EditorIntent.UpdateRoom(right.id, "006", "   "))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())
        send(EditorIntent.UpdateRoom(right.id, "", "Comedor"))
        assertNotNull(state().errorMessage)
        assertEquals(beforeInvalid, model.snapshot())
    }

    @Test
    fun cambioGeometricoRecalculaPuntoDeEtiquetaYListadoConUndoRedo() {
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val roomId = rectangle.roomId!!
        viewModel = EditorViewModel(model)
        canvas()

        val labelBefore = state().roomListings.single().labelPointMm
        val outlineBefore = (model.get(roomId) as RoomElement).outline
        assertTrue(strictlyInside(outlineBefore, labelBefore))

        send(EditorIntent.SetSelection(Selection.Wall(rectangle.wallIds.first())))
        send(EditorIntent.SetWallLength(6000.0))
        assertNull(state().errorMessage)

        val roomAfter = model.get(roomId) as RoomElement
        val listingAfter = state().roomListings.single()
        assertNotEquals(outlineBefore, roomAfter.outline)
        assertNotEquals(labelBefore, listingAfter.labelPointMm)
        assertTrue(strictlyInside(roomAfter.outline, listingAfter.labelPointMm))
        assertEquals(roomAfter.areaM2(), listingAfter.areaM2, 1e-9)
        assertEquals(roomAfter.perimeterM(), listingAfter.perimeterM, 1e-9)

        send(EditorIntent.Undo)
        assertEquals(labelBefore, state().roomListings.single().labelPointMm)
        send(EditorIntent.Redo)
        assertEquals(listingAfter.labelPointMm, state().roomListings.single().labelPointMm)
    }
}
