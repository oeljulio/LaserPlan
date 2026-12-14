package com.personal.laserplan.editor

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class EditorSessionTest {

    private lateinit var session: EditorSession

    @Before
    fun setUp() {
        session = EditorSession(GeometryModel())
    }

    @Test
    fun dosTapsEnModoPared_creaUnaPared() {
        session.setCanvasSize(1000.0, 1000.0)
        
        session.setMode(EditorMode.WALL)
        
        // Primer tap en (500, 500) = world (0, 0): solo fija el inicio de la cadena
        session.tap(ScreenPoint(500.0, 500.0))
        assertEquals(0, session.model.snapshot().values.count { it is com.personal.laserplan.geometry.VertexElement })
        
        // Segundo tap en (600, 500) = world (100, 0)
        session.tap(ScreenPoint(600.0, 500.0))
        
        val wallCount = session.model.snapshot().values.count { it is com.personal.laserplan.geometry.WallElement }
        assertEquals(1, wallCount)
    }

    @Test
    fun tresTapsEnModoPared_creaDosParedesCompartiendoVertice() {
        session.setCanvasSize(1000.0, 1000.0)
        session.setMode(EditorMode.WALL)

        // Primer tap: (0, 0), solo fija el inicio de la cadena
        session.tap(ScreenPoint(500.0, 500.0))
        var vertices = session.model.snapshot().values.count { it is com.personal.laserplan.geometry.VertexElement }
        assertEquals(0, vertices)
        
        // Segundo tap: (100, 0) - crea primera pared
        session.tap(ScreenPoint(600.0, 500.0))
        var walls = session.model.snapshot().values.count { it is com.personal.laserplan.geometry.WallElement }
        assertEquals(1, walls)
        
        // Tercer tap: (100, 100) - crea segunda pared compartiendo vértice
        session.tap(ScreenPoint(600.0, 400.0))
        walls = session.model.snapshot().values.count { it is com.personal.laserplan.geometry.WallElement }
        assertEquals(2, walls)
        
        vertices = session.model.snapshot().values.count { it is com.personal.laserplan.geometry.VertexElement }
        assertEquals(3, vertices) // inicio, intermedio compartido y fin
    }

    @Test
    fun modoHabitacion_sobreParedDeCuadrado_creaHabitacionConAreaEsperada() {
        session.setCanvasSize(1000.0, 1000.0)
        session.setMode(EditorMode.ROOM)
        
        // Crear un cuadrado usando FloorPlan directamente (más fiable para el test)
        val w1 = FloorPlan.createWallAt(session.model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        val w2 = FloorPlan.createWallAt(session.model, Point2D(100.0, 0.0), Point2D(100.0, 100.0), 100.0)
        val w3 = FloorPlan.createWallAt(session.model, Point2D(100.0, 100.0), Point2D(0.0, 100.0), 100.0)
        val w4 = FloorPlan.createWallAt(session.model, Point2D(0.0, 100.0), Point2D(0.0, 0.0), 100.0)
        
        val walls = session.model.snapshot().values.filterIsInstance<com.personal.laserplan.geometry.WallElement>()
        assertEquals(4, walls.size)
        
        // Encontrar el bucle correcto
        val loop = LoopFinder.findLoop(session.model, w1)
        assertNotNull(loop)
        assertTrue(loop!!.size >= 3)
        
        // Crear la habitación
        val roomId = FloorPlan.createRoom(session.model, loop!!, "Habitación 1")
        
        val rooms = session.model.snapshot().values.filterIsInstance<com.personal.laserplan.geometry.RoomElement>()
        assertEquals(1, rooms.size)
        
        val room = rooms.first()
        assertEquals("Habitación 1", room.name)
        
        // Área = 100mm x 100mm = 10000 mm² = 0.01 m²
        val areaM2 = room.areaM2()
        assertEquals(0.01, areaM2, 0.001)
    }

    @Test
    fun modoPuerta_colocaHuecoConOffsetCorrecto() {
        session.setCanvasSize(1000.0, 1000.0)
        
        // Crear una pared horizontal
        val wallId = FloorPlan.createWallAt(session.model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        
        // Agregar un hueco manualmente
        val openingId = FloorPlan.addOpening(
            session.model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            50.0,  // offset
            80.0,  // width
            2100.0, // height
            com.personal.laserplan.geometry.WallFace.LEFT
        )
        
        val openings = session.model.snapshot().values.filterIsInstance<com.personal.laserplan.geometry.WallOpeningElement>()
        assertEquals(1, openings.size)
        
        val opening = openings.first()
        assertEquals(50.0, opening.offsetFromStartMm, 0.001)
        assertEquals(80.0, opening.widthMm, 0.001)
    }

    @Test
    fun modoPuerta_colocaHuecoAlTocarPared() {
        session.setCanvasSize(1000.0, 1000.0)
        val wallId = FloorPlan.createWallAt(session.model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        session.setMode(EditorMode.DOOR)

        // Mundo (1000, 0) con centro (0,0), escala 0.1 y canvas 1000x1000 → pantalla (600, 500)
        session.tap(ScreenPoint(600.0, 500.0))

        val openings = session.model.snapshot().values
            .filterIsInstance<com.personal.laserplan.geometry.WallOpeningElement>()
        assertEquals(1, openings.size)
        val opening = openings.first()
        assertEquals(wallId, opening.wallId)
        // Centro del hueco (900 mm de ancho) en 1000 mm ⇒ offset 550 mm
        assertEquals(550.0, opening.offsetFromStartMm, 0.001)
        assertTrue(session.state.selection is Selection.Opening)
    }

    @Test
    fun aplicarEspesor_actualizaParedSeleccionada() {
        session.setCanvasSize(1000.0, 1000.0)
        session.setMode(EditorMode.WALL)
        
        // Crear una pared
        session.tap(ScreenPoint(500.0, 500.0))
        session.tap(ScreenPoint(600.0, 500.0))
        
        val walls = session.model.snapshot().values.filterIsInstance<com.personal.laserplan.geometry.WallElement>()
        val wallId = walls.first().id
        session.setSelection(Selection.Wall(wallId))
        
        session.applyThickness(300.0)
        
        val updatedWall = session.model.snapshot().get(wallId) as com.personal.laserplan.geometry.WallElement
        assertEquals(300.0, updatedWall.thicknessMm, 0.001)
    }

    @Test
    fun fitToContent_conModeloVacio_centraEnOrigen() {
        session.setCanvasSize(1000.0, 1000.0)
        
        session.fitToContent()
        
        val viewport = session.state.viewport
        assertEquals(0.0, viewport.center.x, 0.001)
        assertEquals(0.0, viewport.center.y, 0.001)
        assertEquals(0.1, viewport.scalePxPerMm, 0.001)
    }

    @Test
    fun fitToContent_conElementos_ajustaViewport() {
        session.setCanvasSize(1000.0, 1000.0)
        
        // Crear una pared alejada del origen
        FloorPlan.createWallAt(session.model, Point2D(500.0, 500.0), Point2D(700.0, 500.0), 100.0)
        
        session.fitToContent()
        
        // El centro debe estar cerca de la pared creada
        val viewport = session.state.viewport
        assertEquals(600.0, viewport.center.x, 0.001)
        assertEquals(500.0, viewport.center.y, 0.001)
        assertTrue(viewport.scalePxPerMm > 0.0)
    }

    @Test
    fun deleteSelected_eliminaHuecoSeleccionado() {
        session.setCanvasSize(1000.0, 1000.0)
        val wallId = FloorPlan.createWallAt(session.model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
        val openingId = FloorPlan.addOpening(
            session.model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            com.personal.laserplan.geometry.WallFace.LEFT
        )
        session.setSelection(Selection.Opening(openingId))
        val before = session.model.elementCount()

        session.deleteSelected()

        assertEquals(before - 1, session.model.elementCount())
        assertTrue(session.state.selection is Selection.None)
    }

    @Test
    fun applyThickness_rechazaValorInvalidoSinRomperElModelo() {
        session.setCanvasSize(1000.0, 1000.0)
        val wallId = FloorPlan.createWallAt(session.model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 100.0)
        session.setSelection(Selection.Wall(wallId))

        session.applyThickness(-50.0)

        val wall = session.model.get(wallId) as com.personal.laserplan.geometry.WallElement
        assertEquals(100.0, wall.thicknessMm, 0.001)
        assertNotNull(session.state.errorMessage)
    }
}