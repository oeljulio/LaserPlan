package com.personal.laserplan.editor

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.edit.GeometryHit
import com.personal.laserplan.geometry.edit.HitTester
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class HitTesterTest {

    private lateinit var model: GeometryModel

    @Before
    fun setUp() {
        model = GeometryModel()
    }

    @Test
    fun hitvertice_tienePrioridadSobrePared() {
        // Crear un vértice
        val vertexId = GeometryId.generate()
        val vertexPos = Point2D(100.0, 100.0)
        
        // Crear una pared que pase cerca del vértice
        try {
            FloorPlan.createWallAt(model, Point2D(0.0, 100.0), Point2D(200.0, 100.0), 200.0)
        } catch (_: Exception) {
            // Ignorar errores de validación
        }
        
        // Agregar el vértice manualmente para que exista
        val snapshot = model.snapshot()
        val tx = model.beginTransaction()
        // El vértice debería haberse creado, pero agreguemos uno explícitamente
        // Creamos un vértice separado
        val tx2 = model.beginTransaction()
        tx2.applyChange(com.personal.laserplan.geometry.VertexElement(vertexId, vertexPos))
        tx2.validateAll(emptyList(), emptyList())
        tx2.commit(model)
        
        // Punto justo en el vértice
        val hit = HitTester.hit(model, vertexPos, 10.0)
        
        assertTrue(hit is GeometryHit.Vertex)
    }

    @Test
    fun hitwall_detectaParedDentroDelEspesor() {
        // Crear una pared horizontal
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(200.0, 0.0),
            100.0
        )
        
        // Punto justo encima del eje de la pared (dentro del espesor)
        val point = Point2D(100.0, 25.0) // 50mm por encima del eje, dentro del espesor/2
        
        val hit = HitTester.hit(model, point, 10.0)
        
        assertTrue(hit is GeometryHit.Wall)
    }

    @Test
    fun hitwall_noDetectaFueraDelEspesor() {
        // Crear una pared horizontal
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(200.0, 0.0),
            100.0
        )
        
        // Punto fuera del espesor
        val point = Point2D(100.0, 200.0)
        
        val hit = HitTester.hit(model, point, 10.0)
        
        // El punto está lejos del eje y de los vértices: no debe detectarse nada
        assertTrue(hit is GeometryHit.None)
    }

    @Test
    fun hithopening_detectaHuecoCercano() {
        // Crear pared
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(200.0, 0.0),
            100.0
        )
        
        // Agregar un hueco
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            com.personal.laserplan.geometry.OpeningType.DOOR,
            50.0,
            80.0,
            2100.0,
            com.personal.laserplan.geometry.WallFace.LEFT
        )
        
        // Punto a 40 mm del placement (tolerancia 50)
        val point = Point2D(90.0, 40.0)
        
        val hit = HitTester.hit(model, point, 50.0)
        
        assertTrue(hit is GeometryHit.Opening)
    }

    @Test
    fun hitroom_detectaHabitacionPorPoligono() {
        // Crear un cuadrado de 4 paredes
        val w1 = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val w2 = FloorPlan.createWallAt(model, Point2D(400.0, 0.0), Point2D(400.0, 400.0), 100.0)
        val w3 = FloorPlan.createWallAt(model, Point2D(400.0, 400.0), Point2D(0.0, 400.0), 100.0)
        val w4 = FloorPlan.createWallAt(model, Point2D(0.0, 400.0), Point2D(0.0, 0.0), 100.0)

        // Crear habitación
        val roomId = FloorPlan.createRoom(model, listOf(w1, w2, w3, w4), "Cuadrado")

        // Punto en el centro, lejos del espesor de las paredes
        val point = Point2D(200.0, 200.0)
        
        val hit = HitTester.hit(model, point, 10.0)
        
        assertTrue(hit is GeometryHit.Room)
    }

    @Test
    fun hitvertice_dentroDeTolerancia() {
        val vertexId = GeometryId.generate()
        val vertexPos = Point2D(100.0, 100.0)
        
        val tx = model.beginTransaction()
        tx.applyChange(com.personal.laserplan.geometry.VertexElement(vertexId, vertexPos))
        tx.validateAll(emptyList(), emptyList())
        tx.commit(model)
        
        val point = Point2D(105.0, 105.0)
        
        val hit = HitTester.hit(model, point, 10.0)
        
        assertTrue(hit is GeometryHit.Vertex)
    }

    @Test
    fun hit_nadaSeleccionadoFueraDeTodos() {
        // Modelo vacío
        val point = Point2D(1000.0, 1000.0)
        
        val hit = HitTester.hit(model, point, 10.0)
        
        assertTrue(hit is GeometryHit.None)
    }
}