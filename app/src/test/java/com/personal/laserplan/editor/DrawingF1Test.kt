package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.edit.IntersectionKind
import com.personal.laserplan.geometry.edit.SnapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class DrawingF1Test {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun screen(worldX: Double, worldY: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(worldX, worldY))

    private fun setupCanvas() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun paredDe3000mmConEntradaNumericaComaDecimalYSegundoToque() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        send(EditorIntent.SetDraftLengthText("3000,0"))
        send(EditorIntent.SetDraftAngleText("0,0"))

        assertNull(state().errorMessage)
        assertEquals(3000.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(0.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)

        // El segundo toque confirma la pared con la longitud/ángulo fijados.
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        val walls = state().planSnapshot.values.filterIsInstance<WallElement>()
        assertEquals(1, walls.size)
        assertEquals(3000.0, walls.first().lengthMm, 0.001)
        assertEquals(3000.0, walls.first().axis.end.x, 0.001)
        assertEquals(0.0, walls.first().axis.end.y, 0.001)
        assertNull(state().errorMessage)
    }

    @Test
    fun paredDe3000mmConAngulo90Grados_precisionExacta() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.SetDraftLengthText("3000"))
        send(EditorIntent.SetDraftAngleText("90"))
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
        assertEquals(3000.0, wall.lengthMm, 0.001)
        assertEquals(0.0, wall.axis.end.x, 0.001)
        assertEquals(3000.0, wall.axis.end.y, 0.001)
    }

    @Test
    fun entradaNumericaInvalidaMuestraErrorYNoCreaPared() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        send(EditorIntent.SetDraftLengthText("-5"))
        assertNotNull(state().errorMessage)
        assertNull(state().draftLengthMm)
        assertNull(state().draftCurrent)

        send(EditorIntent.ConfirmDraft)
        assertNotNull(state().errorMessage)
        assertTrue(state().planSnapshot.isEmpty())

        send(EditorIntent.SetDraftLengthText("abc"))
        assertNotNull(state().errorMessage)
        assertNull(state().draftLengthMm)

        send(EditorIntent.SetDraftAngleText("xyz"))
        assertNotNull(state().errorMessage)
        assertNull(state().draftAngleDeg)
    }

    @Test
    fun entradaNumericaBloqueadaIgnoraLaDireccionDelToque() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.SetDraftLengthText("1500"))
        send(EditorIntent.SetDraftAngleText("90"))

        assertEquals(0.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(1500.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)

        // El toque en otra dirección no altera el punto bloqueado por longitud/ángulo
        send(EditorIntent.Tap(screen(2000.0, 200.0)))

        val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
        assertEquals(0.0, wall.axis.end.x, 0.001)
        assertEquals(1500.0, wall.axis.end.y, 0.001)
        assertEquals(1500.0, wall.lengthMm, 0.001)
    }

    @Test
    fun ortogonal0_45_90AlineaPrevisualizacionYPared() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.ToggleOrtho)
        assertTrue(state().orthoEnabled)

        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(1000.0, 50.0)))
        assertTrue(state().snapCandidate?.kind != SnapKind.ALIGNMENT)
        assertEquals(1000.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(0.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
        send(EditorIntent.DragEnd)

        val horizontal = state().planSnapshot.values.filterIsInstance<WallElement>().single()
        assertEquals(1000.0, horizontal.axis.end.x, 1e-6)
        assertEquals(0.0, horizontal.axis.end.y, 1e-6)

        // 45 grados desde el origen
        send(EditorIntent.CancelDraft)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(1000.0, 900.0)))
        assertTrue(state().snapCandidate?.kind != SnapKind.ALIGNMENT)
        val diagonalX = state().draftCurrent?.x ?: Double.NaN
        val diagonalY = state().draftCurrent?.y ?: Double.NaN
        assertEquals(950.0, diagonalX, 1e-6)
        assertEquals(950.0, diagonalY, 1e-6)
        send(EditorIntent.DragEnd)

        // 90 grados desde el origen
        send(EditorIntent.CancelDraft)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(50.0, 1000.0)))
        assertTrue(state().snapCandidate?.kind != SnapKind.ALIGNMENT)
        assertEquals(0.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(1000.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
        send(EditorIntent.DragEnd)

        val vertical = state().planSnapshot.values.filterIsInstance<WallElement>()
            .first {
                kotlin.math.abs(it.axis.end.x) < 1e-6 && it.axis.end.y > 900.0
            }
        assertEquals(0.0, vertical.axis.end.x, 1e-6)
        assertEquals(1000.0, vertical.axis.end.y, 1e-6)
    }

    @Test
    fun crearParedSobreInteriorDeOtraPrevisualizaTDivideYComparteVertice() {
        val localModel = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            localModel,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        model = localModel
        viewModel = EditorViewModel(localModel)
        setupCanvas()

        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.DragStart(screen(1000.0, 0.0)))
        send(EditorIntent.DragMove(screen(1000.0, 1000.0)))

        val preview = state().previewIntersections
        assertTrue(preview.isNotEmpty())
        val tIntersection = preview.first { it.kind == IntersectionKind.T }
        assertEquals(1000.0, tIntersection.point.x, 1e-6)
        assertEquals(0.0, tIntersection.point.y, 1e-6)
        assertEquals(horizontalId, tIntersection.wallA)

        send(EditorIntent.DragEnd)

        val wallList = state().planSnapshot.values.filterIsInstance<WallElement>()
        assertEquals(3, wallList.size)
        val vertices = state().planSnapshot.values.filterIsInstance<VertexElement>()
        assertEquals(4, vertices.size)
        assertNull(state().planSnapshot[horizontalId])
        val center = vertices.first {
            it.position.distanceTo(Point2D(1000.0, 0.0)) <= 1e-6
        }
        val horizontalParts = wallList.filter {
            kotlin.math.abs(it.axis.start.y) <= 1e-6 &&
                kotlin.math.abs(it.axis.end.y) <= 1e-6
        }
        assertEquals(2, horizontalParts.size)
        for (part in horizontalParts) {
            assertTrue(part.startVertexId == center.id || part.endVertexId == center.id)
            assertEquals(1000.0, part.lengthMm, 1e-6)
        }
        val vertical = wallList.first { it.axis.start.x == 1000.0 && it.axis.end.x == 1000.0 }
        assertEquals(center.id, vertical.startVertexId)
        assertTrue(state().previewIntersections.isEmpty())
        assertNull(state().errorMessage)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun undoRedoDeInterseccionTConHabitacionYHuecoRestauraTodo() {
        val localModel = GeometryModel()
        val rectangle = FloorPlan.createRectangle(
            localModel,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val bottomWall = localModel.snapshot().values.filterIsInstance<WallElement>()
            .first { it.id in rectangle.wallIds && kotlin.math.abs(it.axis.start.y) <= 1e-9 && kotlin.math.abs(it.axis.end.y) <= 1e-9 }
        val openingId = FloorPlan.addOpening(
            localModel,
            bottomWall.id,
            com.personal.laserplan.geometry.OpeningType.WINDOW,
            300.0,
            400.0,
            1200.0,
            com.personal.laserplan.geometry.WallFace.LEFT,
            frameDepthMm = 1.0
        )
        model = localModel
        viewModel = EditorViewModel(localModel)
        setupCanvas()
        val before = localModel.snapshot()

        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.DragStart(screen(1000.0, 0.0)))
        send(EditorIntent.DragMove(screen(1000.0, 1000.0)))
        send(EditorIntent.DragEnd)

        val after = localModel.snapshot()
        assertTrue(after != before)
        val roomAfter = after.values.filterIsInstance<RoomElement>().single()
        assertEquals(6, roomAfter.wallIds.size)
        assertEquals(2_000_000.0, roomAfter.areaMm2(), 0.001)
        val openingAfter = after[openingId] as com.personal.laserplan.geometry.WallOpeningElement
        val leftBottomPart = after.values.filterIsInstance<WallElement>().first {
            kotlin.math.abs(it.axis.start.y) <= 1e-9 &&
                kotlin.math.abs(it.axis.end.y) <= 1e-9 &&
                kotlin.math.abs(it.axis.start.x) <= 1e-9 &&
                kotlin.math.abs(it.axis.end.x - 1000.0) <= 1e-9
        }
        assertEquals(leftBottomPart.id, openingAfter.wallId)
        assertEquals(300.0, openingAfter.offsetFromStartMm, 1e-9)
        assertEquals(Point2D(300.0, 0.0), openingAfter.placement.start)
        assertEquals(Point2D(700.0, 0.0), openingAfter.placement.end)
        FloorPlan.validatePlan(after)

        send(EditorIntent.Undo)
        assertEquals(before, localModel.snapshot())
        assertEquals(before, state().planSnapshot)

        send(EditorIntent.Redo)
        assertEquals(after, localModel.snapshot())
        assertEquals(after, state().planSnapshot)
        FloorPlan.validatePlan(localModel.snapshot())
    }

    @Test
    fun undoRedoDeCruceCreaYRestauraCuatroParedesConVerticeComun() {
        val localModel = GeometryModel()
        FloorPlan.createWallAt(
            localModel,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        model = localModel
        viewModel = EditorViewModel(localModel)
        setupCanvas()
        val before = localModel.snapshot()

        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(1000.0, -1000.0)))
        send(EditorIntent.DragStart(screen(1000.0, -1000.0)))
        send(EditorIntent.DragMove(screen(1000.0, 1000.0)))
        send(EditorIntent.DragEnd)

        val after = localModel.snapshot()
        val walls = after.values.filterIsInstance<WallElement>()
        val vertices = after.values.filterIsInstance<VertexElement>()
        assertEquals(4, walls.size)
        assertEquals(5, vertices.size)
        val center = vertices.first { it.position.distanceTo(Point2D(1000.0, 0.0)) <= 1e-6 }
        assertEquals(4, walls.count { it.startVertexId == center.id || it.endVertexId == center.id })
        for (wall in walls) assertEquals(1000.0, wall.lengthMm, 1e-6)
        FloorPlan.validatePlan(after)

        send(EditorIntent.Undo)
        assertEquals(before, localModel.snapshot())
        send(EditorIntent.Redo)
        assertEquals(after, localModel.snapshot())
        FloorPlan.validatePlan(localModel.snapshot())
    }

    @Test
    fun dragCreaParedYUndoRedoConservanIdentidades() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))

        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(3000.0, 0.0)))
        assertEquals(3000.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        send(EditorIntent.DragEnd)

        val created = state().planSnapshot.values.filterIsInstance<WallElement>()
        assertEquals(1, created.size)
        assertEquals(3000.0, created.first().lengthMm, 0.001)
        val snapshotAfter = state().planSnapshot
        assertTrue(state().canUndo)

        send(EditorIntent.Undo)
        assertTrue(state().planSnapshot.isEmpty())
        assertTrue(state().canRedo)

        send(EditorIntent.Redo)
        assertEquals(snapshotAfter, state().planSnapshot)
    }

    @Test
    fun toqueToqueRectanguloCreaCuatroParedesYUndoRedo() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))

        val vertices = state().planSnapshot.values.filterIsInstance<VertexElement>()
        val walls = state().planSnapshot.values.filterIsInstance<WallElement>()
        assertEquals(4, vertices.size)
        assertEquals(4, walls.size)
        val vertexIds = vertices.map { it.id }.toSet()
        for (wall in walls) {
            assertTrue(vertexIds.contains(wall.startVertexId))
            assertTrue(vertexIds.contains(wall.endVertexId))
        }
        assertFalse(state().isDraftActive)
        assertNull(state().errorMessage)

        val snapshotAfter = state().planSnapshot
        send(EditorIntent.Undo)
        assertTrue(state().planSnapshot.isEmpty())
        send(EditorIntent.Redo)
        assertEquals(snapshotAfter, state().planSnapshot)
    }

    @Test
    fun arrastreDeRectanguloPrevisualizaYCreaCuatroParedes() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(1000.0, 2000.0)))
        assertEquals(1000.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(2000.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
        send(EditorIntent.DragEnd)

        assertEquals(4, state().planSnapshot.values.count { it is WallElement })
        assertEquals(4, state().planSnapshot.values.count { it is VertexElement })
    }

    @Test
    fun circuloCreadoYUndoRedoConservaRadioYTipo() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.CIRCLE))
        send(EditorIntent.DragStart(screen(1000.0, 1000.0)))
        send(EditorIntent.DragMove(screen(1500.0, 1000.0)))
        assertTrue(state().isDraftActive)
        send(EditorIntent.DragEnd)

        val circle = state().planSnapshot.values.filterIsInstance<CircleElement>().single()
        assertEquals(Point2D(1000.0, 1000.0), circle.center)
        assertEquals(500.0, circle.radiusMm, 0.001)
        assertFalse(state().isDraftActive)

        val snapshotAfter = state().planSnapshot
        send(EditorIntent.Undo)
        assertTrue(state().planSnapshot.isEmpty())
        send(EditorIntent.Redo)
        assertEquals(snapshotAfter, state().planSnapshot)
    }

    @Test
    fun cadenaCuadradaCierraContornoYMantieneHabitacion() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 1000.0)))
        send(EditorIntent.Tap(screen(0.0, 1000.0)))
        assertTrue(state().isDraftActive)
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        assertFalse(state().isDraftActive)
        assertEquals(EditorMessage(R.string.status_contour_closed), state().statusMessage)
        assertEquals(4, state().planSnapshot.values.count { it is WallElement })
        assertEquals(4, state().planSnapshot.values.count { it is VertexElement })
        assertNull(state().errorMessage)

        val closedSnapshot = state().planSnapshot
        send(EditorIntent.Undo)
        assertEquals(3, state().planSnapshot.values.count { it is WallElement })
        send(EditorIntent.Redo)
        assertEquals(closedSnapshot, state().planSnapshot)

        send(EditorIntent.SetMode(EditorMode.ROOM))
        send(EditorIntent.Tap(screen(500.0, 500.0)))
        assertNotNull(state().roomCreationPreview)
        send(EditorIntent.ConfirmRoomCreation())

        val room = state().planSnapshot.values.filterIsInstance<RoomElement>().single()
        assertEquals(1.0, room.areaM2(), 0.001)
        assertNull(state().errorMessage)
    }

    @Test
    fun cadenaDeUnaSolaParedRechazaCierreConParedDuplicada() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(1, state().planSnapshot.values.count { it is WallElement })

        send(EditorIntent.Tap(screen(0.0, 0.0)))

        assertNotNull(state().errorMessage)
        assertEquals(1, state().planSnapshot.values.count { it is WallElement })
        assertTrue(state().isDraftActive)
    }

    @Test
    fun cadenaDiezParedesSinVerticesDuplicados() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        for (i in 1..10) {
            send(EditorIntent.Tap(screen(i * 300.0, 0.0)))
        }

        assertEquals(10, state().planSnapshot.values.count { it is WallElement })
        val vertices = state().planSnapshot.values.filterIsInstance<VertexElement>()
        assertEquals(11, vertices.size)
        for (i in vertices.indices) {
            for (j in i + 1 until vertices.size) {
                assertTrue(
                    vertices[i].position.distanceTo(vertices[j].position) >
                        GeometryTolerances.VERTEX_IDENTITY_MM
                )
            }
        }
        assertNull(state().errorMessage)
    }

    @Test
    fun rectanguloDegeneradoYRadioInvalidoSeRechazan() {
        setupCanvas()
        send(EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        assertNotNull(state().errorMessage)
        assertTrue(state().planSnapshot.isEmpty())

        send(EditorIntent.CancelDraft)
        send(EditorIntent.SetMode(EditorMode.CIRCLE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        assertNotNull(state().errorMessage)
        assertTrue(state().planSnapshot.isEmpty())
    }

    @Test
    fun toleranciaTactil24DpYCambioDeZoom() {
        assertEquals(480.0, InteractionTolerances.snapToleranceMm(0.1, 2.0), 1e-9)
        assertEquals(48.0, InteractionTolerances.snapToleranceMm(1.0, 2.0), 1e-9)
        assertEquals(240.0, InteractionTolerances.snapToleranceMm(0.1, 1.0), 1e-9)
        assertEquals(
            GeometryTolerances.VERTEX_IDENTITY_MM,
            InteractionTolerances.snapToleranceMm(100.0, 1.0),
            1e-9
        )
        assertEquals(
            9600.0,
            InteractionTolerances.snapToleranceMm(Viewport.MIN_SCALE, 2.0),
            1e-9
        )

        setupCanvas()
        send(EditorIntent.SetDensity(2.0))
        val initialScale = state().viewport.scalePxPerMm
        val initialTolerance = InteractionTolerances.snapToleranceMm(
            initialScale,
            state().densityPxPerDp
        )
        send(EditorIntent.Zoom(2.0, ScreenPoint(500.0, 500.0)))
        val zoomedScale = state().viewport.scalePxPerMm
        val zoomedTolerance = InteractionTolerances.snapToleranceMm(
            zoomedScale,
            state().densityPxPerDp
        )
        assertEquals(initialScale * 2.0, zoomedScale, 1e-9)
        assertEquals(initialTolerance / 2.0, zoomedTolerance, 1e-9)
    }
}
