package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.edit.HitTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeometricPrimitiveTest {

    @Test
    fun rectanguloGeometricoSeCreaSinTopologiaYPasaValidacion() {
        val model = GeometryModel()
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        val snapshot = model.snapshot()
        val rectangle = snapshot[rectangleId] as RectangleElement
        assertEquals(2000.0, rectangle.widthMm, 1e-9)
        assertEquals(1000.0, rectangle.heightMm, 1e-9)
        assertEquals(2_000_000.0, rectangle.areaMm2(), 1e-9)
        assertEquals(6000.0, rectangle.perimeterMm(), 1e-9)
        assertEquals(4, rectangle.corners().size)
        assertTrue(snapshot.values.none { it is WallElement || it is VertexElement || it is RoomElement })
        FloorPlan.validatePlan(snapshot)
    }

    @Test
    fun rectanguloGeometricoRechazaDegeneradosYNoSeAceptaEnUpdateMetadataGeometrico() {
        val model = GeometryModel()
        try {
            FloorPlan.createGeometricRectangle(
                model,
                Point2D(0.0, 0.0),
                Point2D(0.5, 1000.0)
            )
            throw AssertionError("Debió rechazar rectángulo degenerado")
        } catch (_: InvalidGeometryException) {
            assertTrue(model.snapshot().isEmpty())
        }

        val id = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 500.0)
        )
        val updated = model.updateMetadata(id) { (it as RectangleElement).copy(visible = false) }
        assertFalse(updated.visible)
        try {
            model.updateMetadata(id) {
                (it as RectangleElement).copy(cornerB = Point2D(5000.0, 5000.0))
            }
            throw AssertionError("updateMetadata no debe cambiar geometría")
        } catch (_: InvalidGeometryException) {
            // esperado
        }
    }

    @Test
    fun segmentoGeometricoSeCreaValidaYEsNoTopologico() {
        val model = GeometryModel()
        val id = FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(300.0, 400.0))
        val segment = model.snapshot()[id] as SegmentElement
        assertEquals(500.0, segment.segment.length, 1e-9)
        assertTrue(segment is NonTopologicalElement)
        assertTrue(model.snapshot().values.none { it is WallElement || it is VertexElement })
        FloorPlan.validatePlan(model.snapshot())

        try {
            FloorPlan.createSegment(model, Point2D(0.0, 0.0), Point2D(0.5, 0.0))
            throw AssertionError("Debió rechazar línea degenerada")
        } catch (_: InvalidGeometryException) {
            assertEquals(1, model.snapshot().size)
        }
    }

    @Test
    fun hitTestSeleccionaRectanguloYSegmentoIndependientes() {
        val model = GeometryModel()
        val rectId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        val segmentId = FloorPlan.createSegment(
            model,
            Point2D(3000.0, 0.0),
            Point2D(4000.0, 0.0)
        )

        assertEquals(
            rectId,
            HitTester.hitRectangle(model, Point2D(1000.0, 500.0), 1.0)?.id
        )
        assertNull(HitTester.hitRectangle(model, Point2D(5000.0, 5000.0), 1.0))
        assertEquals(
            segmentId,
            HitTester.hitSegment(model, Point2D(3500.0, 2.0), 5.0)?.id
        )
        assertNull(HitTester.hitSegment(model, Point2D(3500.0, 200.0), 5.0))
        val hit = HitTester.hit(model, Point2D(1000.0, 500.0), 5.0)
        assertNotNull(hit)
        assertTrue(hit is com.personal.laserplan.geometry.edit.GeometryHit.Rectangle)
    }
}
