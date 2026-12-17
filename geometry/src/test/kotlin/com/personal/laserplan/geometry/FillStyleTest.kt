package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.edit.GeometryHit
import com.personal.laserplan.geometry.edit.HitTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FillStyleTest {

    @Test
    fun rectanguloYcirculoTienenRellenoNullPorDefecto() {
        val model = GeometryModel()
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        val circleId = FloorPlan.createCircle(model, Point2D(3000.0, 500.0), 400.0)

        assertNull((model.get(rectangleId) as RectangleElement).fill)
        assertNull((model.get(circleId) as CircleElement).fill)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun fillStyleValidaArgbYConservaValor() {
        assertEquals(FillStyle.DEFAULT_COLOR_ARGB, FillStyle().colorArgb)
        assertEquals(0xFF112233L, FillStyle(0xFF112233L).colorArgb)
        assertEquals(0x00000000L, FillStyle(0x00000000L).colorArgb)

        assertFailsWith<IllegalArgumentException> {
            FillStyle(-1L)
        }
        assertFailsWith<IllegalArgumentException> {
            FillStyle(0x1_0000_0000L)
        }
    }

    @Test
    fun creacionAceptaRellenoOpcionalYLoConservaEnElModelo() {
        val model = GeometryModel()
        val fill = FillStyle(0x80AABBCCL)
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            fill = fill
        )
        val circleId = FloorPlan.createCircle(
            model,
            Point2D(3000.0, 500.0),
            400.0,
            fill = fill
        )

        assertEquals(fill, (model.get(rectangleId) as RectangleElement).fill)
        assertEquals(fill, (model.get(circleId) as CircleElement).fill)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun updateMetadataPermiteCambiarRellenoSinCambiarGeometria() {
        val model = GeometryModel()
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        val circleId = FloorPlan.createCircle(model, Point2D(3000.0, 500.0), 400.0)
        val fill = FillStyle(0xFF336699L)

        val rectUpdated = model.updateMetadata(rectangleId) { element ->
            (element as RectangleElement).copy(fill = fill)
        } as RectangleElement
        val circleUpdated = model.updateMetadata(circleId) { element ->
            (element as CircleElement).copy(fill = fill)
        } as CircleElement

        assertEquals(fill, rectUpdated.fill)
        assertEquals(fill, circleUpdated.fill)
        assertEquals(Point2D(0.0, 0.0), rectUpdated.cornerA)
        assertEquals(Point2D(2000.0, 1000.0), rectUpdated.cornerB)
        assertEquals(Point2D(3000.0, 500.0), circleUpdated.center)
        assertEquals(400.0, circleUpdated.radiusMm, 1e-9)

        // La geometría sigue protegida por updateMetadata.
        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(circleId) { element ->
                (element as CircleElement).copy(radiusMm = 500.0)
            }
        }
    }

    @Test
    fun rellenarNoAlteraHitTestingNiValidacion() {
        val model = GeometryModel()
        val rectangleId = FloorPlan.createGeometricRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0)
        )
        val circleId = FloorPlan.createCircle(model, Point2D(3000.0, 500.0), 400.0)
        assertEquals(
            GeometryHit.Rectangle(rectangleId),
            HitTester.hitRectangle(model, Point2D(1000.0, 500.0), 1.0)
        )
        assertEquals(
            GeometryHit.Circle(circleId),
            HitTester.hitCircle(model, Point2D(3000.0, 500.0), 1.0)
        )

        val fill = FillStyle(0xAA123456L)
        val tx = model.beginTransaction()
        tx.applyChange((model.get(rectangleId) as RectangleElement).copy(fill = fill))
        tx.applyChange((model.get(circleId) as CircleElement).copy(fill = fill))
        tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
        tx.commit(model)

        assertEquals(
            GeometryHit.Rectangle(rectangleId),
            HitTester.hitRectangle(model, Point2D(1000.0, 500.0), 1.0)
        )
        assertEquals(
            GeometryHit.Circle(circleId),
            HitTester.hitCircle(model, Point2D(3000.0, 500.0), 1.0)
        )
        assertTrue(model.snapshot().values.none { it is WallElement || it is VertexElement })
        assertFalse(HitTester.hitRectangle(model, Point2D(5000.0, 5000.0), 1.0) != null)
        assertNull(HitTester.hitCircle(model, Point2D(0.0, 0.0), 1.0))
        FloorPlan.validatePlan(model.snapshot())
    }

    private inline fun <reified T : Throwable> assertFailsWith(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Se esperaba ${T::class.simpleName}")
        } catch (e: Throwable) {
            if (e is AssertionError) throw e
            assertTrue("Se esperaba ${T::class.simpleName}, fue ${e::class.simpleName}", e is T)
        }
    }
}
