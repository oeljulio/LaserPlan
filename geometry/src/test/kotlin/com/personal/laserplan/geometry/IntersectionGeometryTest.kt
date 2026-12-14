package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.edit.IntersectionDetector
import com.personal.laserplan.geometry.edit.IntersectionKind
import com.personal.laserplan.geometry.edit.SnapKind
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class IntersectionGeometryTest {

    @Test
    fun segmentIntersectionDetectaCruceInterior() {
        val a = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        val b = Segment(Point2D(500.0, -500.0), Point2D(500.0, 500.0))

        val point = assertNotNull(PlanGeometry.segmentIntersection(a, b))
        assertEquals(500.0, point.x, 1e-9)
        assertEquals(0.0, point.y, 1e-9)
    }

    @Test
    fun lineIntersectionDistingueRectasInfinitasDeSegmentos() {
        val a = Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
        val b = Segment(Point2D(200.0, -100.0), Point2D(200.0, 100.0))

        val linePoint = assertNotNull(PlanGeometry.lineIntersection(a, b))
        assertEquals(200.0, linePoint.x, 1e-9)
        assertEquals(0.0, linePoint.y, 1e-9)
        assertNull(PlanGeometry.segmentIntersection(a, b))
    }

    @Test
    fun segmentosParalelosColinealesYDebilesDevuelvenNull() {
        val horizontal = Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
        val parallel = Segment(Point2D(0.0, 50.0), Point2D(100.0, 50.0))
        val collinear = Segment(Point2D(50.0, 0.0), Point2D(200.0, 0.0))
        val degenerate = Segment(Point2D(0.0, 0.0), Point2D(0.0, 0.0))

        assertNull(PlanGeometry.lineIntersection(horizontal, parallel))
        assertNull(PlanGeometry.segmentIntersection(horizontal, parallel))
        assertNull(PlanGeometry.lineIntersection(horizontal, collinear))
        assertNull(PlanGeometry.segmentIntersection(horizontal, collinear))
        assertNull(PlanGeometry.lineIntersection(horizontal, degenerate))
        assertNull(PlanGeometry.segmentIntersection(horizontal, degenerate))
        assertEquals(0.0, PlanGeometry.acuteAngleDegrees(horizontal, degenerate), 1e-9)
    }

    @Test
    fun segmentIntersectionIncluyeExtremos() {
        val horizontal = Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
        val touching = Segment(Point2D(50.0, 0.0), Point2D(50.0, 50.0))

        val point = assertNotNull(PlanGeometry.segmentIntersection(horizontal, touching))
        assertEquals(50.0, point.x, 1e-9)
        assertEquals(0.0, point.y, 1e-9)
        assertTrue(PlanGeometry.pointOnSegment(horizontal, Point2D(0.0, 0.0)))
        assertTrue(PlanGeometry.pointOnSegment(horizontal, Point2D(100.0, 0.0)))
        assertTrue(!PlanGeometry.pointOnSegment(horizontal, Point2D(100.001, 0.0)))
    }

    @Test
    fun anguloAgudoEntreSegmentos() {
        val horizontal = Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
        val vertical = Segment(Point2D(0.0, 0.0), Point2D(0.0, 100.0))
        val diagonal = Segment(Point2D(0.0, 0.0), Point2D(100.0, 100.0))

        assertEquals(90.0, PlanGeometry.acuteAngleDegrees(horizontal, vertical), 1e-9)
        assertEquals(45.0, PlanGeometry.acuteAngleDegrees(horizontal, diagonal), 1e-9)
        assertEquals(45.0, PlanGeometry.acuteAngleDegrees(vertical, diagonal), 1e-9)
    }

    @Test
    fun proyeccionSobreRectaYVueltaSobreSegmento() {
        val segment = Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
        val point = Point2D(150.0, 50.0)

        val onLine = PlanGeometry.projectPointOnLine(segment, point)
        assertEquals(150.0, onLine.x, 1e-9)
        assertEquals(0.0, onLine.y, 1e-9)

        val onSegment = PlanGeometry.projectPointOnSegment(segment, point)
        assertEquals(100.0, onSegment.x, 1e-9)
        assertEquals(0.0, onSegment.y, 1e-9)
    }

    @Test
    fun clasificacionL_T_CROSS_Y_Oblique() {
        val horizontal = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        val corner = Segment(Point2D(1000.0, 0.0), Point2D(1000.0, 1000.0))
        val tee = Segment(Point2D(500.0, 0.0), Point2D(500.0, 1000.0))
        val cross = Segment(Point2D(500.0, -500.0), Point2D(500.0, 500.0))
        val oblique = Segment(Point2D(200.0, -100.0), Point2D(400.0, 100.0))

        val l = assertNotNull(
            IntersectionDetector.classify(
                GeometryId("a"), horizontal, GeometryId("b"), corner
            )
        )
        assertEquals(IntersectionKind.L, l.kind)
        assertEquals(90.0, l.angleDeg, 1e-9)
        assertTrue(l.aIsEndpoint)
        assertTrue(l.bIsEndpoint)

        val t = assertNotNull(
            IntersectionDetector.classify(
                GeometryId("a"), horizontal, GeometryId("b"), tee
            )
        )
        assertEquals(IntersectionKind.T, t.kind)
        assertTrue(!t.aIsEndpoint)
        assertTrue(t.bIsEndpoint)

        val x = assertNotNull(
            IntersectionDetector.classify(
                GeometryId("a"), horizontal, GeometryId("b"), cross
            )
        )
        assertEquals(IntersectionKind.CROSS, x.kind)
        assertTrue(!x.aIsEndpoint)
        assertTrue(!x.bIsEndpoint)

        val o = assertNotNull(
            IntersectionDetector.classify(
                GeometryId("a"), horizontal, GeometryId("b"), oblique
            )
        )
        assertEquals(IntersectionKind.OBLIQUE, o.kind)
        assertEquals(45.0, o.angleDeg, 1e-6)
    }

    @Test
    fun clasificacionDevuelveNullSiNoHayInterseccionDeSegmentos() {
        val a = Segment(Point2D(0.0, 0.0), Point2D(100.0, 0.0))
        val b = Segment(Point2D(200.0, -100.0), Point2D(200.0, 100.0))
        assertNull(
            IntersectionDetector.classify(GeometryId("a"), a, GeometryId("b"), b)
        )
    }

    @Test
    fun intersectionsWithPlanSoloDevuelveInterseccionesValidas() {
        val model = GeometryModel()
        val vertical = FloorPlan.createWallAt(
            model,
            Point2D(500.0, -500.0),
            Point2D(500.0, 500.0),
            100.0
        )
        val proposed = Segment(Point2D(0.0, 100.0), Point2D(1000.0, 100.0))

        val intersections = IntersectionDetector.intersectionsWithPlan(
            model.snapshot(),
            proposed
        )
        assertEquals(1, intersections.size)
        val intersection = intersections.first()
        assertEquals(IntersectionKind.CROSS, intersection.kind)
        assertEquals(500.0, intersection.point.x, 1e-9)
        assertEquals(100.0, intersection.point.y, 1e-9)
        assertEquals(vertical, intersection.wallA)
        assertNull(intersection.wallB)

        val proposedOutside = Segment(Point2D(300.0, 100.0), Point2D(300.0, 300.0))
        assertTrue(
            IntersectionDetector.intersectionsWithPlan(
                model.snapshot(),
                proposedOutside
            ).isEmpty()
        )
    }

    @Test
    fun intersectionsInPlanClasificaParesConOrdenDeterminista() {
        // Mapa sintético con cruce interior sin resolver para probar solo el detector.
        val horizontalId = GeometryId("horizontal")
        val verticalId = GeometryId("vertical")
        val horizontal = WallElement(
            id = horizontalId,
            startVertexId = GeometryId("h0"),
            endVertexId = GeometryId("h1"),
            thicknessMm = 100.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        )
        val vertical = WallElement(
            id = verticalId,
            startVertexId = GeometryId("v0"),
            endVertexId = GeometryId("v1"),
            thicknessMm = 100.0,
            axis = Segment(Point2D(500.0, -500.0), Point2D(500.0, 500.0))
        )
        val elements = mapOf(horizontal.id to horizontal, vertical.id to vertical)

        val intersections = IntersectionDetector.intersectionsInPlan(elements)
        assertEquals(1, intersections.size)
        val intersection = intersections.first()
        assertEquals(IntersectionKind.CROSS, intersection.kind)
        val expectedPair = listOf(horizontalId, verticalId).sortedBy { it.value }
        assertEquals(expectedPair[0], intersection.wallA)
        assertEquals(expectedPair[1], intersection.wallB)
    }

    @Test
    fun adjustPointAjustaAInterseccionOProyeccionDentroDeTolerancia() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val elements = model.snapshot()

        val onAxis = assertNotNull(
            IntersectionDetector.adjustPoint(elements, Point2D(300.0, 10.0), 20.0)
        )
        assertEquals(SnapKind.WALL_AXIS, onAxis.candidate?.kind)
        assertEquals(Point2D(300.0, 0.0), onAxis.point)

        val onFace = assertNotNull(
            IntersectionDetector.adjustPoint(elements, Point2D(300.0, 96.0), 20.0)
        )
        assertEquals(SnapKind.WALL_FACE, onFace.candidate?.kind)
        assertEquals(Point2D(300.0, 100.0), onFace.point)
        assertEquals(listOf(wallId), onFace.candidate?.sourceIds)

        assertNull(
            IntersectionDetector.adjustPoint(elements, Point2D(300.0, 300.0), 20.0)
        )
    }
}
