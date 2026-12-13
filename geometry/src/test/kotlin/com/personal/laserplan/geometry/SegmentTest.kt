package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SegmentTest {

    @Test
    fun longitudSegmentoDiagonal() {
        val segment = Segment(Point2D(0.0, 0.0), Point2D(3.0, 4.0))
        assertEquals(5.0, segment.length, 1e-9)
    }

    @Test
    fun longitudSegmentoHorizontal() {
        val segment = Segment(Point2D(-2.0, 5.0), Point2D(8.0, 5.0))
        assertEquals(10.0, segment.length, 1e-9)
    }

    @Test
    fun longitudSegmentoVertical() {
        val segment = Segment(Point2D(5.0, -2.0), Point2D(5.0, 8.0))
        assertEquals(10.0, segment.length, 1e-9)
    }

    @Test
    fun segmentoDegeneradoLongitudCero() {
        val punto = Point2D(3.0, -3.0)
        val segment = Segment(punto, punto)
        assertEquals(0.0, segment.length, 1e-9)
    }

    @Test
    fun puntoMedioCoordenadasPositivas() {
        val segment = Segment(Point2D(0.0, 0.0), Point2D(10.0, 10.0))
        assertEquals(Point2D(5.0, 5.0), segment.midpoint)
    }

    @Test
    fun puntoMedioCoordenadasNegativas() {
        val segment = Segment(Point2D(-10.0, -10.0), Point2D(0.0, 0.0))
        assertEquals(Point2D(-5.0, -5.0), segment.midpoint)
    }

    @Test
    fun puntoMedioCoordenadasMixtas() {
        val segment = Segment(Point2D(-4.0, 6.0), Point2D(4.0, -6.0))
        assertEquals(Point2D(0.0, 0.0), segment.midpoint)
    }

    @Test
    fun inmutabilidad() {
        val start = Point2D(1.0, 2.0)
        val end = Point2D(3.0, 4.0)
        val segment = Segment(start, end)
        assertEquals(Point2D(1.0, 2.0), segment.start)
        assertEquals(Point2D(3.0, 4.0), segment.end)
    }
}
