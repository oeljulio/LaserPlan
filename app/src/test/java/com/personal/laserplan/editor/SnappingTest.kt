package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.edit.Snapping
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class SnappingTest {

    private lateinit var model: GeometryModel

    @Before
    fun setUp() {
        model = GeometryModel()
    }

    @Test
    fun snapToGrid_redondeaAlMultiploMasCercano() {
        val point = Point2D(123.0, 456.0)
        val gridMm = 100.0
        
        val snapped = Snapping.snapToGrid(point, gridMm)
        
        assertEquals(100.0, snapped.x, 0.001)
        assertEquals(500.0, snapped.y, 0.001)
    }

    @Test
    fun snapToGrid_gridCero_devuelvePuntoOriginal() {
        val point = Point2D(123.0, 456.0)
        
        val snapped = Snapping.snapToGrid(point, 0.0)
        
        assertEquals(point, snapped)
    }

    @Test
    fun snap_prioridadVerticeSobreRejilla() {
        // Crear un vértice en (100, 100)
        val vertexId = GeometryId.generate()
        val vertex = VertexElement(vertexId, Point2D(100.0, 100.0))
        model.add(vertex)
        
        // Punto cerca del vértice
        val point = Point2D(102.0, 102.0)
        
        val snapped = Snapping.snap(
            model,
            point,
            gridMm = 50.0,
            gridEnabled = true,
            vertexToleranceMm = 10.0
        )
        
        // Debe snapear al vértice, no a la cuadrícula
        assertEquals(Point2D(100.0, 100.0), snapped)
    }

    @Test
    fun snap_sinVerticesNiRejilla_devuelvePuntoOriginal() {
        val point = Point2D(123.0, 456.0)
        
        val snapped = Snapping.snap(
            model,
            point,
            gridMm = 50.0,
            gridEnabled = false,
            vertexToleranceMm = 10.0
        )
        
        assertEquals(point, snapped)
    }

    @Test
    fun snapToVertex_devuelveVerticeMasCercano() {
        // Crear dos vértices
        val v1Id = GeometryId.generate()
        val v2Id = GeometryId.generate()
        model.add(VertexElement(v1Id, Point2D(100.0, 100.0)))
        model.add(VertexElement(v2Id, Point2D(200.0, 200.0)))
        
        // Punto cerca del primer vértice
        val point = Point2D(105.0, 105.0)
        
        val snapped = Snapping.snapToVertex(model, point, 10.0)
        
        assertNotNull(snapped)
        assertEquals(Point2D(100.0, 100.0), snapped)
    }

    @Test
    fun snapToVertex_empatePorIdMenor() {
        // Crear dos vértices a la misma distancia (simulado con IDs)
        val id1 = GeometryId("abc")
        val id2 = GeometryId("def")
        
        // Vértice 1 en (100, 100), vértice 2 en (100, 200)
        // Punto en (100, 150) está a 50 de ambos
        model.add(VertexElement(id1, Point2D(100.0, 100.0)))
        model.add(VertexElement(id2, Point2D(100.0, 200.0)))
        
        val point = Point2D(100.0, 150.0)
        
        val snapped = Snapping.snapToVertex(model, point, 100.0)
        
        // Debe elegir el de ID menor
        assertNotNull(snapped)
        assertEquals(Point2D(100.0, 100.0), snapped)
    }

    @Test
    fun snapToVertex_fueraDeTolerancia_devuelveNulo() {
        val vertexId = GeometryId.generate()
        model.add(VertexElement(vertexId, Point2D(0.0, 0.0)))
        
        val point = Point2D(100.0, 100.0)
        
        val snapped = Snapping.snapToVertex(model, point, 10.0)
        
        assertNull(snapped)
    }
}