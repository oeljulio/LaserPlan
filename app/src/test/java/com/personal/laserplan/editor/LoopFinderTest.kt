package com.personal.laserplan.editor

import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.edit.LoopFinder
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class LoopFinderTest {

    private lateinit var model: GeometryModel

    @Before
    fun setUp() {
        model = GeometryModel()
    }

    @Test
    fun cuadradoCuatroParedes_devuelveCicloDeCuatro() {
        // Crear un cuadrado de 4 paredes
        val w1 = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        val w2 = FloorPlan.createWallAt(model, Point2D(100.0, 0.0), Point2D(100.0, 100.0), 100.0)
        val w3 = FloorPlan.createWallAt(model, Point2D(100.0, 100.0), Point2D(0.0, 100.0), 100.0)
        val w4 = FloorPlan.createWallAt(model, Point2D(0.0, 100.0), Point2D(0.0, 0.0), 100.0)
        
        val loop = LoopFinder.findLoop(model, w1)
        
        assertNotNull(loop)
        assertEquals(4, loop?.size)
        assertTrue(loop?.contains(w1) ?: false)
        assertTrue(loop?.contains(w2) ?: false)
        assertTrue(loop?.contains(w3) ?: false)
        assertTrue(loop?.contains(w4) ?: false)
    }

    @Test
    fun cadenaAbierta_devuelveNull() {
        // Crear una cadena de 2 paredes sin cerrar
        val w1 = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        val w2 = FloorPlan.createWallAt(model, Point2D(100.0, 0.0), Point2D(200.0, 0.0), 100.0)
        
        val loop = LoopFinder.findLoop(model, w1)
        
        assertNull(loop)
    }

    @Test
    fun paredIndividual_devuelveNull() {
        val w1 = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        
        val loop = LoopFinder.findLoop(model, w1)
        
        assertNull(loop)
    }

    @Test
    fun cicloPentagono_devuelveCincoParedes() {
        // Crear un pentágono regular aproximado
        val pts = listOf(
            Point2D(0.0, 0.0),
            Point2D(100.0, 0.0),
            Point2D(120.0, 86.0),
            Point2D(50.0, 120.0),
            Point2D(-20.0, 86.0)
        )
        
        val walls = mutableListOf<GeometryId>()
        for (i in 0 until pts.size) {
            val w = if (i < pts.size - 1) {
                FloorPlan.createWallAt(model, pts[i], pts[i + 1], 100.0)
            } else {
                FloorPlan.createWallAt(model, pts[i], pts[0], 100.0)
            }
            walls.add(w)
        }
        
        val loop = LoopFinder.findLoop(model, walls[0])
        
        assertNotNull(loop)
        assertEquals(5, loop?.size)
    }

    @Test
    fun cicloConTresParedes_triangulo() {
        // Crear un triángulo
        val w1 = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(100.0, 0.0), 100.0)
        val w2 = FloorPlan.createWallAt(model, Point2D(100.0, 0.0), Point2D(50.0, 86.0), 100.0)
        val w3 = FloorPlan.createWallAt(model, Point2D(50.0, 86.0), Point2D(0.0, 0.0), 100.0)
        
        val loop = LoopFinder.findLoop(model, w1)
        
        assertNotNull(loop)
        assertEquals(3, loop?.size)
    }

    @Test
    fun paredNoExistente_devuelveNull() {
        val fakeId = GeometryId("no-existe")
        
        val loop = LoopFinder.findLoop(model, fakeId)
        
        assertNull(loop)
    }
}