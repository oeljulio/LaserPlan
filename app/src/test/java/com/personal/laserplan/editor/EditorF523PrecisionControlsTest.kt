package com.personal.laserplan.editor

import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.ui.EditorPanelKind
import com.personal.laserplan.editor.ui.EditorPanelPolicy
import com.personal.laserplan.editor.ui.EditorPropertySheetPolicy
import com.personal.laserplan.editor.ui.PropertyField
import com.personal.laserplan.editor.ui.PropertySheetState
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.FillStyle
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.edit.SnapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * F5.2.3: controles GRID/ORTO/SNAP independientes y edición desde el panel
 * de propiedades respetando selección, transacciones y Undo/Redo.
 */
class EditorF523PrecisionControlsTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun newViewModel() {
        viewModel = EditorViewModel(model)
    }

    private fun prepare(gridEnabled: Boolean = false) {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetGrid(gridEnabled, 100.0))
    }

    private fun screen(worldX: Double, worldY: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(worldX, worldY))

    private fun tapWorld(x: Double, y: Double) {
        send(EditorIntent.Tap(screen(x, y)))
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
        prepare()
    }

    @Test
    fun snapActivaYDesactivaIndependienteDeGridYOrtho() {
        assertTrue(state().snapEnabled)
        assertFalse(state().gridEnabled)
        assertFalse(state().orthoEnabled)

        send(EditorIntent.ToggleSnap)
        assertFalse(state().snapEnabled)
        assertFalse(state().gridEnabled)
        assertFalse(state().orthoEnabled)

        send(EditorIntent.ToggleOrtho)
        assertTrue(state().orthoEnabled)
        assertFalse(state().snapEnabled)
        assertFalse(state().gridEnabled)

        send(EditorIntent.SetGrid(true, 250.0))
        assertTrue(state().gridEnabled)
        assertTrue(state().orthoEnabled)
        assertFalse(state().snapEnabled)

        send(EditorIntent.ToggleSnap)
        assertTrue(state().snapEnabled)
        assertTrue(state().gridEnabled)
        assertTrue(state().orthoEnabled)

        send(EditorIntent.ToggleSnap)
        assertFalse(state().snapEnabled)
        assertTrue(state().gridEnabled)
        assertTrue(state().orthoEnabled)

        send(EditorIntent.SetGrid(false, 100.0))
        assertFalse(state().gridEnabled)
        assertFalse(state().snapEnabled)
        assertTrue(state().orthoEnabled)
    }

    @Test
    fun snapActivoAtraeAlVerticeExistenteYSnapDesactivadoNo() {
        val existingWallId = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 300.0),
            Point2D(2000.0, 300.0),
            200.0
        )
        val existingStartId = (model.get(existingWallId) as WallElement).startVertexId
        newViewModel()
        prepare()

        send(EditorIntent.SetMode(EditorMode.WALL))
        tapWorld(0.0, 0.0)
        tapWorld(1050.0, 340.0)

        val snappedWall = state().planSnapshot.values
            .filterIsInstance<WallElement>()
            .first { it.id != existingWallId }
        assertEquals(existingStartId, snappedWall.endVertexId)
        assertEquals(1000.0, snappedWall.axis.end.x, 1e-6)
        assertEquals(300.0, snappedWall.axis.end.y, 1e-6)
        send(EditorIntent.ExitTool)

        // Escenario sin SNAP: mismo cursor cerca del vértice existente.
        model = GeometryModel()
        val otherWallId = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 300.0),
            Point2D(2000.0, 300.0),
            200.0
        )
        val otherStartId = (model.get(otherWallId) as WallElement).startVertexId
        newViewModel()
        prepare()
        send(EditorIntent.ToggleSnap)
        assertFalse(state().snapEnabled)

        send(EditorIntent.SetMode(EditorMode.WALL))
        tapWorld(0.0, 0.0)
        tapWorld(1050.0, 340.0)

        val rawWall = state().planSnapshot.values
            .filterIsInstance<WallElement>()
            .first { it.id != otherWallId }
        assertNotEquals(otherStartId, rawWall.endVertexId)
        assertEquals(1050.0, rawWall.axis.end.x, 1e-3)
        assertEquals(340.0, rawWall.axis.end.y, 1e-3)
        assertNull(state().snapCandidate)
        assertEquals(4, state().planSnapshot.values.count { it is VertexElement })
    }

    @Test
    fun gridSigueSiendoFallbackConSnapDesactivado() {
        send(EditorIntent.SetGrid(true, 100.0))
        send(EditorIntent.ToggleSnap)
        assertFalse(state().snapEnabled)
        send(EditorIntent.SetMode(EditorMode.MEASURE))

        tapWorld(1430.0, 770.0)
        assertEquals(SnapKind.GRID, state().snapCandidate?.kind)
        val start = state().measureStart
        assertEquals(1400.0, start?.x ?: Double.NaN, 1e-6)
        assertEquals(800.0, start?.y ?: Double.NaN, 1e-6)
    }

    @Test
    fun snapDesactivadoTambienSeAplicaAlArrastreDeVertices() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val endVertexId = (model.get(wallId) as WallElement).endVertexId
        FloorPlan.createWallAt(
            model,
            Point2D(1500.0, 700.0),
            Point2D(2500.0, 700.0),
            200.0
        )
        newViewModel()
        prepare()
        send(EditorIntent.ToggleSnap)
        send(EditorIntent.BeginVertexDrag(endVertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1520.0, 690.0)))
        assertEquals(1520.0, state().dragPreviewPosition?.x ?: Double.NaN, 1e-6)
        assertEquals(690.0, state().dragPreviewPosition?.y ?: Double.NaN, 1e-6)
        assertNull(state().snapCandidate)
        send(EditorIntent.CancelVertexDrag)

        send(EditorIntent.ToggleSnap)
        send(EditorIntent.BeginVertexDrag(endVertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1520.0, 690.0)))
        assertEquals(SnapKind.VERTEX, state().snapCandidate?.kind)
        assertEquals(1500.0, state().dragPreviewPosition?.x ?: Double.NaN, 1e-6)
        assertEquals(700.0, state().dragPreviewPosition?.y ?: Double.NaN, 1e-6)
        send(EditorIntent.CancelVertexDrag)
    }

    @Test
    fun panelDeParedEditaCamposDePrincipalYCompletoConUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        newViewModel()
        prepare()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertEquals(EditorPanelKind.PROPERTIES, EditorPanelPolicy.panelFor(state()))
        val principal = EditorPropertySheetPolicy.fieldsFor(
            state().selection,
            PropertySheetState.PRINCIPAL
        )
        assertTrue(PropertyField.WALL_LENGTH in principal)
        assertFalse(PropertyField.WALL_HEIGHT in principal)
        assertTrue(
            PropertyField.WALL_HEIGHT in EditorPropertySheetPolicy.fieldsFor(
                state().selection,
                PropertySheetState.COMPLETO
            )
        )

        send(EditorIntent.ApplyThickness(250.0))
        send(EditorIntent.SetWallLength(3000.0))
        send(EditorIntent.SetWallHeight(2800.0))
        send(EditorIntent.SetWallAngle(90.0))
        send(EditorIntent.SetWallPosition(100.0, 200.0))
        assertNull(state().errorMessage)
        assertEquals(Selection.Wall(wallId), state().selection)

        val edited = model.get(wallId) as WallElement
        assertEquals(250.0, edited.thicknessMm, 1e-6)
        assertEquals(2800.0, edited.heightMm, 1e-6)
        assertEquals(100.0, edited.axis.start.x, 1e-6)
        assertEquals(200.0, edited.axis.start.y, 1e-6)
        assertEquals(0.0, edited.axis.end.x, 1e-4)
        assertEquals(3000.0, edited.axis.end.y, 1e-4)
        assertEquals(
            edited.axis.start.distanceTo(edited.axis.end),
            edited.lengthMm,
            1e-4
        )

        send(EditorIntent.ReverseWall)
        val reversed = model.get(wallId) as WallElement
        assertEquals(edited.axis.end, reversed.axis.start)
        assertEquals(edited.axis.start, reversed.axis.end)
        assertEquals(Selection.Wall(wallId), state().selection)

        send(EditorIntent.Undo)
        val afterUndo = model.get(wallId) as WallElement
        assertEquals(edited, afterUndo)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, EditorPanelPolicy.panelFor(state()))

        send(EditorIntent.Redo)
        assertEquals(reversed, model.get(wallId) as WallElement)
        assertEquals(Selection.Wall(wallId), state().selection)
    }

    @Test
    fun panelDeHuecoHabitacionCirculoRectanguloYCotaEditanConUndoRedo() {
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val wallId = rectangle.wallIds.first()
        val roomId = rectangle.roomId!!
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val circleId = FloorPlan.createCircle(model, Point2D(2000.0, 1500.0), 300.0)
        val geometricRectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(500.0, 500.0),
            Point2D(1000.0, 900.0)
        )
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        val bottomLeft = vertices.minByOrNull { it.position.x + it.position.y }!!
        val bottomRight = vertices.maxByOrNull { it.position.x - it.position.y }!!
        newViewModel()
        prepare()
        send(
            EditorIntent.CreateDimension(
                VertexRef(bottomLeft.id),
                VertexRef(bottomRight.id),
                DimensionOrientation.HORIZONTAL,
                offsetMm = 300.0
            )
        )
        val dimensionId = (state().selection as Selection.Dimension).id

        // Hueco
        send(EditorIntent.SetSelection(Selection.Opening(openingId)))
        send(EditorIntent.ApplyOpeningWidth(700.0))
        send(EditorIntent.SetOpeningOffset(300.0))
        send(EditorIntent.FlipOpeningFace)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(700.0, opening.widthMm, 1e-6)
        assertEquals(300.0, opening.offsetFromStartMm, 1e-6)
        assertEquals(WallFace.RIGHT, opening.referenceFace)
        assertEquals(Selection.Opening(openingId), state().selection)
        send(EditorIntent.Undo)
        assertEquals(WallFace.LEFT, (model.get(openingId) as WallOpeningElement).referenceFace)
        send(EditorIntent.Redo)
        assertEquals(WallFace.RIGHT, (model.get(openingId) as WallOpeningElement).referenceFace)

        // Habitación
        send(EditorIntent.SetSelection(Selection.Room(roomId)))
        send(EditorIntent.UpdateRoom(roomId, "001", "Salón"))
        val room = model.get(roomId) as RoomElement
        assertEquals("001", room.number)
        assertEquals("Salón", room.name)
        assertEquals(Selection.Room(roomId), state().selection)
        send(EditorIntent.Undo)
        assertEquals("Sala", (model.get(roomId) as RoomElement).name)
        send(EditorIntent.Redo)
        assertEquals("Salón", (model.get(roomId) as RoomElement).name)

        // Círculo
        val fill = FillStyle(0x802E7D32L)
        send(EditorIntent.SetSelection(Selection.Circle(circleId)))
        send(EditorIntent.SetCircleRadius(450.0))
        send(EditorIntent.SetCircleCenter(1800.0, 1400.0))
        send(EditorIntent.SetCircleFill(fill))
        val circle = model.get(circleId) as CircleElement
        assertEquals(450.0, circle.radiusMm, 1e-6)
        assertEquals(Point2D(1800.0, 1400.0), circle.center)
        assertEquals(fill, circle.fill)
        assertEquals(Selection.Circle(circleId), state().selection)
        send(EditorIntent.Undo)
        assertNull((model.get(circleId) as CircleElement).fill)
        send(EditorIntent.Redo)
        assertEquals(fill, (model.get(circleId) as CircleElement).fill)

        // Rectángulo geométrico
        send(EditorIntent.SetSelection(Selection.Rectangle(geometricRectangleId)))
        send(EditorIntent.SetRectangleFill(fill))
        assertEquals(fill, (model.get(geometricRectangleId) as RectangleElement).fill)
        assertEquals(Selection.Rectangle(geometricRectangleId), state().selection)
        send(EditorIntent.Undo)
        assertNull((model.get(geometricRectangleId) as RectangleElement).fill)
        send(EditorIntent.Redo)
        assertEquals(fill, (model.get(geometricRectangleId) as RectangleElement).fill)

        // Cota
        send(EditorIntent.SetSelection(Selection.Dimension(dimensionId)))
        send(EditorIntent.SetDimensionOffset(700.0))
        send(EditorIntent.SetDimensionTier(2))
        send(EditorIntent.FlipDimensionSide)
        val dimension = model.get(dimensionId) as DimensionElement
        assertEquals(-700.0, dimension.offsetMm, 1e-6)
        assertEquals(2, dimension.tier)
        assertEquals(Selection.Dimension(dimensionId), state().selection)
        send(EditorIntent.Undo)
        assertEquals(700.0, (model.get(dimensionId) as DimensionElement).offsetMm, 1e-6)
        send(EditorIntent.Redo)
        assertEquals(-700.0, (model.get(dimensionId) as DimensionElement).offsetMm, 1e-6)
        FloorPlan.validatePlan(model.snapshot())
    }
}
