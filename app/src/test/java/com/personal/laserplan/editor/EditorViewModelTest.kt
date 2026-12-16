package com.personal.laserplan.editor

import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class EditorViewModelTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun dosTapsEnModoPared_creaUnaPared() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetMode(EditorMode.WALL))

        // Primer tap en (500, 500) = world (0, 0): solo fija el inicio de la cadena
        send(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        assertEquals(
            0,
            state().planSnapshot.values.count { it is VertexElement }
        )

        // Segundo tap en (600, 500) = world (100, 0)
        send(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        val wallCount = state().planSnapshot.values.count { it is WallElement }
        assertEquals(1, wallCount)
        assertTrue(state().canUndo)
        assertFalse(state().canRedo)
    }

    @Test
    fun tresTapsEnModoPared_creaDosParedesCompartiendoVertice() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetMode(EditorMode.WALL))

        // Primer tap: (0, 0), solo fija el inicio de la cadena
        send(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        assertEquals(
            0,
            state().planSnapshot.values.count { it is VertexElement }
        )

        // Segundo tap: (100, 0) - crea primera pared
        send(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))
        assertEquals(
            1,
            state().planSnapshot.values.count { it is WallElement }
        )

        // Tercer tap: (100, 100) - crea segunda pared compartiendo vértice
        send(EditorIntent.Tap(ScreenPoint(600.0, 400.0)))
        assertEquals(
            2,
            state().planSnapshot.values.count { it is WallElement }
        )
        assertEquals(
            3,
            state().planSnapshot.values.count { it is VertexElement }
        )
    }

    @Test
    fun modoHabitacion_toqueInteriorPrevisualizaYConfirmaConAreaEsperada() {
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(100.0, 0.0), Point2D(100.0, 100.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(100.0, 100.0), Point2D(0.0, 100.0), 100.0)
        FloorPlan.createWallAt(model, Point2D(0.0, 100.0), Point2D(0.0, 0.0), 100.0)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))

        assertEquals(
            4,
            state().planSnapshot.values.count { it is WallElement }
        )

        send(EditorIntent.SetMode(EditorMode.ROOM))

        // Toque interior: world (50, 50).
        val interior = state().viewport.worldToScreen(Point2D(50.0, 50.0))
        send(EditorIntent.Tap(interior))
        assertNotNull(state().roomCreationPreview)
        assertEquals(0, state().planSnapshot.values.count { it is RoomElement })

        send(EditorIntent.ConfirmRoomCreation())

        val rooms = state().planSnapshot.values.filterIsInstance<RoomElement>()
        assertEquals(1, rooms.size)
        val room = rooms.first()
        assertEquals("Área 1", room.name)
        assertEquals("001", room.number)
        // Área = 100mm x 100mm = 10000 mm² = 0.01 m²
        assertEquals(0.01, room.areaM2(), 0.001)
        assertTrue(state().selection is Selection.Room)
    }

    @Test
    fun modoPuerta_colocaHuecoConOffsetCorrecto() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            50.0,
            80.0,
            2100.0,
            WallFace.LEFT
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))

        val openings = state().planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
        assertEquals(1, openings.size)
        val opening = openings.first()
        assertEquals(openingId, opening.id)
        assertEquals(50.0, opening.offsetFromStartMm, 0.001)
        assertEquals(80.0, opening.widthMm, 0.001)
    }

    @Test
    fun modoPuerta_colocaHuecoAlTocarPared() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        send(EditorIntent.SetMode(EditorMode.DOOR))

        // Mundo (1000, 0) con centro (0,0), escala 0.1 y canvas 1000x1000 → pantalla (600, 500)
        send(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        val openings = state().planSnapshot.values
            .filterIsInstance<WallOpeningElement>()
        assertEquals(1, openings.size)
        val opening = openings.first()
        assertEquals(wallId, opening.wallId)
        // Centro del hueco (900 mm de ancho) en 1000 mm ⇒ offset 550 mm
        assertEquals(550.0, opening.offsetFromStartMm, 0.001)
        assertTrue(state().selection is Selection.Opening)
    }

    @Test
    fun aplicarEspesor_actualizaParedSeleccionada() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetMode(EditorMode.WALL))

        send(EditorIntent.Tap(ScreenPoint(500.0, 500.0)))
        send(EditorIntent.Tap(ScreenPoint(600.0, 500.0)))

        val walls = state().planSnapshot.values.filterIsInstance<WallElement>()
        val wallId = walls.first().id
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))

        send(EditorIntent.ApplyThickness(300.0))

        val updatedWall = state().planSnapshot[wallId] as WallElement
        assertEquals(300.0, updatedWall.thicknessMm, 0.001)
        assertTrue(state().canUndo)
    }

    @Test
    fun fitToContent_conModeloVacio_centraEnOrigen() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))

        send(EditorIntent.FitToContent)

        val viewport = state().viewport
        assertEquals(0.0, viewport.center.x, 0.001)
        assertEquals(0.0, viewport.center.y, 0.001)
        assertEquals(0.1, viewport.scalePxPerMm, 0.001)
    }

    @Test
    fun fitToContent_conElementos_ajustaViewport() {
        FloorPlan.createWallAt(model, Point2D(500.0, 500.0), Point2D(700.0, 500.0), 100.0)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))

        send(EditorIntent.FitToContent)

        val viewport = state().viewport
        assertEquals(600.0, viewport.center.x, 0.001)
        assertEquals(500.0, viewport.center.y, 0.001)
        assertTrue(viewport.scalePxPerMm > 0.0)
    }

    @Test
    fun deleteSelected_eliminaHuecoSeleccionado() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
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
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetSelection(Selection.Opening(openingId)))
        val before = state().planSnapshot.size

        send(EditorIntent.DeleteSelected)

        assertEquals(before - 1, state().planSnapshot.size)
        assertTrue(state().selection is Selection.None)
        assertTrue(state().canUndo)
    }

    @Test
    fun setCanvasSize_cambioDeOrientacion_actualizaViewportYConservaCentroEscala() {
        send(EditorIntent.SetCanvasSize(1080.0, 1920.0))
        val portrait = state().viewport

        send(EditorIntent.SetCanvasSize(1920.0, 1080.0))
        val landscape = state().viewport

        assertEquals(1920.0, landscape.widthPx, 0.001)
        assertEquals(1080.0, landscape.heightPx, 0.001)
        assertEquals(portrait.center, landscape.center)
        assertEquals(portrait.scalePxPerMm, landscape.scalePxPerMm, 0.001)
    }

    @Test
    fun setCanvasSize_areaUtilReducidaPorInsets_actualizaViewportYMapeaToques() {
        send(EditorIntent.SetCanvasSize(1080.0, 2400.0))
        send(EditorIntent.SetCanvasSize(1080.0, 2160.0))
        send(EditorIntent.SetMode(EditorMode.WALL))

        val viewport = state().viewport
        assertEquals(1080.0, viewport.widthPx, 0.001)
        assertEquals(2160.0, viewport.heightPx, 0.001)

        // Centro del área útil: mundo (0, 0) con la vista inicial.
        send(EditorIntent.Tap(ScreenPoint(540.0, 1080.0)))
        // Desplazamiento de 100 px a escala 0.1 => 1000 mm sobre el eje X.
        send(EditorIntent.Tap(ScreenPoint(640.0, 1080.0)))

        val walls = state().planSnapshot.values.filterIsInstance<WallElement>()
        assertEquals(1, walls.size)
        assertEquals(1000.0, walls.first().lengthMm, 0.001)
    }

    @Test
    fun applyThickness_rechazaValorInvalidoSinRomperElModelo() {
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))

        send(EditorIntent.ApplyThickness(-50.0))

        val wall = state().planSnapshot[wallId] as WallElement
        assertEquals(100.0, wall.thicknessMm, 0.001)
        assertNotNull(state().errorMessage)
        assertFalse(state().canUndo)
    }
}
