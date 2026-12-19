package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Regresiones del índice derivado de contornos RAW_UNION.
 *
 * El índice debe conservar exactamente la semántica de búsqueda lineal previa
 * (primer contorno con el wallId, null si no existe) también tras copiar la
 * geometría inmutable.
 */
class WallJoinGeometryLookupTest {

    private fun sampleGeometry(): Pair<GeometryModel, WallJoinGeometry> {
        val model = GeometryModel()
        val horizontal = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(3000.0, 0.0),
            200.0
        )
        FloorPlan.createWallBetween(
            model,
            WallAnchor.ExistingVertex((model.get(horizontal) as WallElement).endVertexId),
            WallAnchor.NewPoint(Point2D(3000.0, 1500.0)),
            thicknessMm = 100.0
        )
        val result = WallJoinResolver.resolve(model.snapshot())
        assertTrue(result is WallJoinResult.Success)
        return model to (result as WallJoinResult.Success).geometry
    }

    @Test
    fun outlineForDevuelveElMismoContornoYNullParaIdDesconocido() {
        val (_, geometry) = sampleGeometry()
        assertTrue(geometry.outlines.isNotEmpty())
        for (outline in geometry.outlines) {
            assertSame(outline, geometry.outlineFor(outline.wallId))
        }
        assertNull(geometry.outlineFor(GeometryId("inexistente")))
    }

    @Test
    fun boundarySegmentsForWallReutilizaLaMismaListaYConservaContenido() {
        val (_, geometry) = sampleGeometry()
        val wallId = geometry.outlines.first().wallId
        val first = geometry.boundarySegmentsForWall(wallId)
        val second = geometry.boundarySegmentsForWall(wallId)
        assertSame(first, second)
        assertEquals(
            first,
            geometry.boundarySegmentsForWall(wallId)
        )
        assertTrue(first.isNotEmpty())
        assertTrue(geometry.boundarySegmentsForWall(GeometryId("inexistente")).isEmpty())
    }

    @Test
    fun copiaDeGeometriaConservaIndiceYResultados() {
        val (_, geometry) = sampleGeometry()
        val copied = geometry.copy()
        for (outline in geometry.outlines) {
            assertEquals(
                geometry.outlineFor(outline.wallId)?.areaMm2(),
                copied.outlineFor(outline.wallId)?.areaMm2()
            )
            assertSame(outline, copied.outlineFor(outline.wallId))
        }
        assertNull(copied.outlineFor(GeometryId("inexistente")))
    }
}
