package com.personal.laserplan.editor

import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.edit.SnapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.cos
import kotlin.math.sin

/**
 * F5.2.1: ORTO restringe dibujo y movimiento a incrementos de 45° sin
 * acoplarse a los candidatos de [com.personal.laserplan.geometry.edit.SnapEngine].
 */
class EditorF521OrthoTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun screen(worldX: Double, worldY: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(worldX, worldY))

    private fun prepare(gridEnabled: Boolean = false) {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetGrid(gridEnabled, 100.0))
    }

    private fun newViewModel() {
        viewModel = EditorViewModel(model)
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
        prepare()
    }

    @Test
    fun ortoActivaYDesactivaManteniendoGridIndependiente() {
        assertFalse(state().orthoEnabled)
        assertFalse(state().gridEnabled)

        send(EditorIntent.ToggleOrtho)
        assertTrue(state().orthoEnabled)
        assertFalse(state().gridEnabled)

        send(EditorIntent.SetGrid(true, 250.0))
        assertTrue(state().orthoEnabled)
        assertTrue(state().gridEnabled)
        assertEquals(250.0, state().gridMm, 0.0)

        send(EditorIntent.SetGrid(false, 100.0))
        assertTrue(state().orthoEnabled)
        assertFalse(state().gridEnabled)

        send(EditorIntent.ToggleOrtho)
        assertFalse(state().orthoEnabled)
        assertFalse(state().gridEnabled)
    }

    @Test
    fun ortoConLosOchoAngulosCreaParedesEnLaDireccionExacta() {
        AngularConstraintAngles.forEach { angleDeg ->
            model = GeometryModel()
            newViewModel()
            prepare()
            send(EditorIntent.SetMode(EditorMode.WALL))
            send(EditorIntent.ToggleOrtho)
            assertTrue(state().orthoEnabled)

            send(EditorIntent.Tap(screen(0.0, 0.0)))
            val radians = Math.toRadians(angleDeg)
            val ux = cleanCos(angleDeg)
            val uy = cleanSin(angleDeg)
            send(EditorIntent.Tap(screen(1000.0 * cos(radians), 1000.0 * sin(radians))))

            val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
            assertEquals("x en $angleDeg°", 1000.0 * ux, wall.axis.end.x, 1e-3)
            assertEquals("y en $angleDeg°", 1000.0 * uy, wall.axis.end.y, 1e-3)
            assertEquals(1000.0, wall.lengthMm, 1e-3)
        }
    }

    @Test
    fun ortoProyectaDireccionesIntermediasAlIncrementoMasCercano() {
        val cases = listOf(
            20.0 to 0.0,
            70.0 to 90.0,
            100.0 to 90.0,
            160.0 to 180.0,
            200.0 to 180.0,
            250.0 to 270.0,
            290.0 to 270.0,
            340.0 to 0.0
        )
        cases.forEach { (inputAngle, expectedAngle) ->
            model = GeometryModel()
            newViewModel()
            prepare()
            send(EditorIntent.SetMode(EditorMode.WALL))
            send(EditorIntent.ToggleOrtho)
            send(EditorIntent.Tap(screen(0.0, 0.0)))
            val radians = Math.toRadians(inputAngle)
            send(EditorIntent.Tap(screen(1000.0 * cos(radians), 1000.0 * sin(radians))))
            val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
            val expectedRadians = Math.toRadians(expectedAngle)
            val along = 1000.0 * cos(radians - expectedRadians)
            assertEquals(
                "x $inputAngle→$expectedAngle",
                along * cleanCos(expectedAngle),
                wall.axis.end.x,
                1e-3
            )
            assertEquals(
                "y $inputAngle→$expectedAngle",
                along * cleanSin(expectedAngle),
                wall.axis.end.y,
                1e-3
            )
        }
    }

    @Test
    fun ortoDesactivadoNoRestringeElDibujo() {
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        val radians = Math.toRadians(20.0)
        send(EditorIntent.Tap(screen(1000.0 * cos(radians), 1000.0 * sin(radians))))
        val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
        assertEquals(1000.0 * cos(radians), wall.axis.end.x, 1e-3)
        assertEquals(1000.0 * sin(radians), wall.axis.end.y, 1e-3)
        assertTrue(20.0 > 0.0 && kotlin.math.abs(wall.axis.end.y) > 1.0)
    }

    @Test
    fun alternarOrthoRecalculaLaPrevisualizacionConElCursorActual() {
        send(EditorIntent.SetMode(EditorMode.LINE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        val radians = Math.toRadians(20.0)
        send(EditorIntent.DragMove(screen(1000.0 * cos(radians), 1000.0 * sin(radians))))
        val before = state().draftCurrent
        assertEquals(1000.0 * cos(radians), before?.x ?: Double.NaN, 1e-3)
        assertEquals(1000.0 * sin(radians), before?.y ?: Double.NaN, 1e-3)

        send(EditorIntent.ToggleOrtho)
        assertTrue(state().orthoEnabled)
        val constrained = state().draftCurrent
        assertEquals(constrained?.y ?: Double.NaN, 0.0, 1e-6)
        assertTrue((constrained?.x ?: 0.0) > 900.0)

        send(EditorIntent.ToggleOrtho)
        assertFalse(state().orthoEnabled)
        val restored = state().draftCurrent
        assertEquals(1000.0 * cos(radians), restored?.x ?: Double.NaN, 1e-3)
        assertEquals(1000.0 * sin(radians), restored?.y ?: Double.NaN, 1e-3)
    }

    @Test
    fun ortoConSnapExplicitoMantieneElVerticeExistenteComoExtremo() {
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
        send(EditorIntent.ToggleOrtho)

        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1050.0, 340.0)))

        val createdWall = state().planSnapshot.values.filterIsInstance<WallElement>()
            .first { it.id != existingWallId }
        assertEquals(existingStartId, createdWall.endVertexId)
        val end = createdWall.axis.end
        assertEquals(1000.0, end.x, 1e-6)
        assertEquals(300.0, end.y, 1e-6)
        assertEquals(3, state().planSnapshot.values.count { it is VertexElement })
    }

    @Test
    fun entradaNumericaExplicitaDeAnguloNoSeModificaPorOrtho() {
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.SetDraftLengthText("1000"))
        send(EditorIntent.SetDraftAngleText("30"))
        send(EditorIntent.Tap(screen(0.0, 0.0)))

        val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
        assertEquals(1000.0 * kotlin.math.cos(Math.toRadians(30.0)), wall.axis.end.x, 1e-6)
        assertEquals(500.0, wall.axis.end.y, 1e-6)
    }

    @Test
    fun arrastreDeVerticeAplicaOrthoYConservaLoDemas() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val endVertexId = (model.get(wallId) as WallElement).endVertexId
        newViewModel()
        prepare()
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.BeginVertexDrag(endVertexId))

        send(EditorIntent.UpdateVertexDrag(Point2D(1300.0, 200.0)))
        val preview = state().dragPreviewPosition
        assertEquals(1250.0, preview?.x ?: Double.NaN, 1e-6)
        assertEquals(250.0, preview?.y ?: Double.NaN, 1e-6)

        send(EditorIntent.UpdateVertexDrag(Point2D(1300.0, -200.0)))
        val previewDown = state().dragPreviewPosition
        assertEquals(1250.0, previewDown?.x ?: Double.NaN, 1e-6)
        assertEquals(-250.0, previewDown?.y ?: Double.NaN, 1e-6)

        // El modelo no cambia hasta soltar.
        val originalEnd = (model.get(endVertexId) as VertexElement).position
        assertEquals(1000.0, originalEnd.x, 1e-6)
        assertEquals(0.0, originalEnd.y, 1e-6)

        send(EditorIntent.EndVertexDrag)
        val moved = model.get(endVertexId) as VertexElement
        assertEquals(1250.0, moved.position.x, 1e-3)
        assertEquals(-250.0, moved.position.y, 1e-3)
        assertEquals(Selection.Vertex(endVertexId), state().selection)
    }

    @Test
    fun arrastreDeVerticeSinOrthoNoRestringe() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val endVertexId = (model.get(wallId) as WallElement).endVertexId
        newViewModel()
        prepare()
        send(EditorIntent.BeginVertexDrag(endVertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1300.0, 200.0)))
        val preview = state().dragPreviewPosition
        assertEquals(1300.0, preview?.x ?: Double.NaN, 1e-6)
        assertEquals(200.0, preview?.y ?: Double.NaN, 1e-6)
    }

    @Test
    fun ortoTambienRestringeLineaRectanguloYCirculo() {
        // Línea
        send(EditorIntent.SetMode(EditorMode.LINE))
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 100.0)))
        val segment = model.snapshot().values.filterIsInstance<SegmentElement>().single()
        assertEquals(1000.0, segment.segment.end.x, 1e-3)
        assertEquals(0.0, segment.segment.end.y, 1e-3)
        send(EditorIntent.ExitTool)

        // Rectángulo geométrico: el opuesto diagonal se proyecta a 45°.
        send(EditorIntent.SetMode(EditorMode.GEOMETRY_RECTANGLE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))
        val rectangle = model.snapshot().values.filterIsInstance<RectangleElement>().single()
        assertEquals(1500.0, rectangle.widthMm, 1e-3)
        assertEquals(1500.0, rectangle.heightMm, 1e-3)
        send(EditorIntent.ExitTool)

        // Círculo: el punto del borde se restringe a 0°.
        send(EditorIntent.SetMode(EditorMode.CIRCLE))
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 300.0)))
        val circle = model.snapshot().values.filterIsInstance<CircleElement>().single()
        assertEquals(1000.0, circle.radiusMm, 1e-3)
    }

    @Test
    fun snapGridIndependienteDeOrthoYSeDescartaIndicadorSiOrthoMueveElPunto() {
        prepare(gridEnabled = true)
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        // La rejilla daría (900, 100); al proyectar ORTO a 0° el punto cambia
        // y el indicador de rejilla ya no representa el punto final.
        send(EditorIntent.DragMove(screen(930.0, 70.0)))
        assertNull(state().snapCandidate)
        assertEquals(900.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(0.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
        send(EditorIntent.DragEnd)
        val wall = state().planSnapshot.values.filterIsInstance<WallElement>().single()
        assertEquals(900.0, wall.axis.end.x, 1e-3)
        assertEquals(0.0, wall.axis.end.y, 1e-3)
    }

    @Test
    fun snapGridEnEjeConservaCandidatoConOrthoActivo() {
        prepare(gridEnabled = true)
        send(EditorIntent.SetMode(EditorMode.WALL))
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(930.0, 20.0)))
        assertEquals(SnapKind.GRID, state().snapCandidate?.kind)
        assertEquals(900.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(0.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
    }

    @Test
    fun arrastreDeParedConSnapExplicitoYOrthoPreservaElVertice() {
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
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(1050.0, 340.0)))

        assertEquals(SnapKind.VERTEX, state().snapCandidate?.kind)
        assertEquals(1000.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(300.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
        send(EditorIntent.DragEnd)

        val created = state().planSnapshot.values.filterIsInstance<WallElement>()
            .first { it.id != existingWallId }
        assertEquals(existingStartId, created.endVertexId)
        assertEquals(3, state().planSnapshot.values.count { it is VertexElement })
    }

    @Test
    fun arrastreDeVerticeConSnapExplicitoYOrthoPreservaLaReferencia() {
        val firstWallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val movableVertexId = (model.get(firstWallId) as WallElement).endVertexId
        FloorPlan.createWallAt(
            model,
            Point2D(1500.0, 700.0),
            Point2D(2500.0, 700.0),
            200.0
        )
        newViewModel()
        prepare()
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.BeginVertexDrag(movableVertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1520.0, 690.0)))

        assertEquals(SnapKind.VERTEX, state().snapCandidate?.kind)
        assertEquals(1500.0, state().dragPreviewPosition?.x ?: Double.NaN, 1e-6)
        assertEquals(700.0, state().dragPreviewPosition?.y ?: Double.NaN, 1e-6)

        send(EditorIntent.CancelVertexDrag)
        val original = model.get(movableVertexId) as VertexElement
        assertEquals(1000.0, original.position.x, 1e-6)
        assertEquals(0.0, original.position.y, 1e-6)
    }

    @Test
    fun ortoConRectanguloArquitectonicoProyectaElOpuesto() {
        send(EditorIntent.SetMode(EditorMode.RECTANGLE))
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))

        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(4, walls.size)
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        assertEquals(4, vertices.size)
        assertEquals(1500.0, vertices.maxOf { it.position.x }, 1e-3)
        assertEquals(1500.0, vertices.maxOf { it.position.y }, 1e-3)
        assertTrue(vertices.any { it.position.distanceTo(Point2D(1500.0, 1500.0)) < 1e-3 })
    }

    @Test
    fun dragDeRectanguloConOrthoYGridFueraDeEjeNoMuestraCandidatoInconsistente() {
        prepare(gridEnabled = true)
        send(EditorIntent.SetMode(EditorMode.GEOMETRY_RECTANGLE))
        send(EditorIntent.ToggleOrtho)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(930.0, 70.0)))

        assertNull(state().snapCandidate)
        assertEquals(900.0, state().draftCurrent?.x ?: Double.NaN, 1e-6)
        assertEquals(0.0, state().draftCurrent?.y ?: Double.NaN, 1e-6)
    }

    private val AngularConstraintAngles = listOf(
        0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0
    )

    private fun cleanCos(angleDeg: Double): Double = when (angleDeg.toInt()) {
        0, 360 -> 1.0
        45, 315 -> 1.0 / kotlin.math.sqrt(2.0)
        90, 270 -> 0.0
        135, 225 -> -1.0 / kotlin.math.sqrt(2.0)
        180 -> -1.0
        else -> cos(Math.toRadians(angleDeg))
    }

    private fun cleanSin(angleDeg: Double): Double = when (angleDeg.toInt()) {
        0, 180, 360 -> 0.0
        45, 135 -> 1.0 / kotlin.math.sqrt(2.0)
        90 -> 1.0
        225, 315 -> -1.0 / kotlin.math.sqrt(2.0)
        270 -> -1.0
        else -> sin(Math.toRadians(angleDeg))
    }
}
