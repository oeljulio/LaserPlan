package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class Point2DTest {

    @Test
    fun distanciaEntrePuntosTriangulo345() {
        val p1 = Point2D(0.0, 0.0)
        val p2 = Point2D(3.0, 4.0)
        assertEquals(5.0, p1.distanceTo(p2), 1e-9)
    }

    @Test
    fun coordenadasNegativas() {
        val p1 = Point2D(-3.0, -4.0)
        val p2 = Point2D(0.0, 0.0)
        assertEquals(5.0, p1.distanceTo(p2), 1e-9)
    }

    @Test
    fun puntosCoincidentesDistanciaCero() {
        val p1 = Point2D(2.5, -7.5)
        val p2 = Point2D(2.5, -7.5)
        assertEquals(0.0, p1.distanceTo(p2), 1e-9)
    }

    @Test
    fun distanciaHorizontal() {
        val p1 = Point2D(0.0, 10.0)
        val p2 = Point2D(10.0, 10.0)
        assertEquals(10.0, p1.distanceTo(p2), 1e-9)
    }

    @Test
    fun distanciaVertical() {
        val p1 = Point2D(10.0, 0.0)
        val p2 = Point2D(10.0, 10.0)
        assertEquals(10.0, p1.distanceTo(p2), 1e-9)
    }

    @Test
    fun igualdadPorValor() {
        val p1 = Point2D(1.5, 2.5)
        val p2 = Point2D(1.5, 2.5)
        assertTrue(p1 == p2)
    }

    @Test
    fun rechazaCoordenadaXNaN() {
        assertFailsWith<IllegalArgumentException> {
            Point2D(Double.NaN, 0.0)
        }
    }

    @Test
    fun rechazaCoordenadaYNaN() {
        assertFailsWith<IllegalArgumentException> {
            Point2D(0.0, Double.NaN)
        }
    }

    @Test
    fun rechazaCoordenadaXInfinitoPositivo() {
        assertFailsWith<IllegalArgumentException> {
            Point2D(Double.POSITIVE_INFINITY, 0.0)
        }
    }

    @Test
    fun rechazaCoordenadaYInfinitoNegativo() {
        assertFailsWith<IllegalArgumentException> {
            Point2D(0.0, Double.NEGATIVE_INFINITY)
        }
    }
}
