package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BoundingBoxTest {

    @Test
    fun limitesInvertidosEnEjeXRechazados() {
        assertFailsWith<IllegalArgumentException> {
            BoundingBox(Point2D(10.0, 0.0), Point2D(0.0, 5.0))
        }
    }

    @Test
    fun limitesInvertidosEnEjeYRechazados() {
        assertFailsWith<IllegalArgumentException> {
            BoundingBox(Point2D(0.0, 10.0), Point2D(5.0, 0.0))
        }
    }

    @Test
    fun limitesInvertidosEnAmbosEjesRechazados() {
        assertFailsWith<IllegalArgumentException> {
            BoundingBox(Point2D(10.0, 10.0), Point2D(0.0, 0.0))
        }
    }

    @Test
    fun cajaDegeneradaEsValida() {
        val punto = Point2D(7.0, -3.0)
        val box = BoundingBox(punto, punto)
        assertEquals(punto, box.min)
        assertEquals(punto, box.max)
        assertEquals(0.0, box.width(), 1e-9)
        assertEquals(0.0, box.height(), 1e-9)
    }

    @Test
    fun cajaConCoordenadasNegativasEsValida() {
        val box = BoundingBox(Point2D(-10.0, -20.0), Point2D(-1.0, -2.0))
        assertEquals(Point2D(-10.0, -20.0), box.min)
        assertEquals(Point2D(-1.0, -2.0), box.max)
        assertEquals(9.0, box.width(), 1e-9)
        assertEquals(18.0, box.height(), 1e-9)
    }

    @Test
    fun cajaConUnSoloPuntoTieneDimensionesCero() {
        val origen = Point2D(0.0, 0.0)
        val box = BoundingBox(origen, origen)
        assertTrue(box.width() == 0.0)
        assertTrue(box.height() == 0.0)
    }
}
