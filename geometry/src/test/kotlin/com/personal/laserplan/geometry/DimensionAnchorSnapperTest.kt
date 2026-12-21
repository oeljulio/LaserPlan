package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.edit.DimensionAnchorSnapper
import com.personal.laserplan.geometry.edit.GeometryHit
import com.personal.laserplan.geometry.edit.HitTester
import com.personal.laserplan.geometry.edit.SnapKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DimensionAnchorSnapperTest {

    private fun setup(): Triple<GeometryModel, WallElement, GeometryId> {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            offsetFromStartMm = 1000.0,
            widthMm = 900.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )
        return Triple(model, wall, openingId)
    }

    private fun resolvedPoint(
        model: GeometryModel,
        anchor: DimensionAnchor
    ): Point2D {
        val res = DimensionResolver.resolveAnchor(anchor, model.snapshot())
        assertTrue("El ancla debe resolver: $res", res is DimensionAnchorResolution.Resolved)
        return (res as DimensionAnchorResolution.Resolved).point
    }

    @Test
    fun snapPriorizaVerticeYBordeDeHueco() {
        val (model, wall, openingId) = setup()
        val vertexSnap = DimensionAnchorSnapper.snap(
            model,
            wall.axis.start,
            50.0
        )!!
        assertEquals(SnapKind.VERTEX, vertexSnap.kind)
        assertEquals(VertexRef(wall.startVertexId), vertexSnap.anchor)
        assertEquals(wall.axis.start, vertexSnap.point)

        val opening = model.get(openingId) as WallOpeningElement
        val openingStart = DimensionAnchorSnapper.snap(
            model,
            opening.placement.start,
            50.0
        )!!
        assertEquals(SnapKind.OPENING_EDGE, openingStart.kind)
        assertEquals(
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            openingStart.anchor
        )
        assertEquals(opening.placement.start, openingStart.point)

        val openingEnd = DimensionAnchorSnapper.snap(
            model,
            opening.placement.end,
            50.0
        )!!
        assertEquals(SnapKind.OPENING_EDGE, openingEnd.kind)
        assertEquals(
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            openingEnd.anchor
        )
    }

    @Test
    fun snapDistingueCaraYEjeDeParedYResuelveAlMismoPunto() {
        val (model, wall, _) = setup()
        val facePoint = PlanGeometry.facePoint(
            wall,
            Point2D(3000.0, 0.0),
            WallFace.LEFT
        )
        val faceSnap = DimensionAnchorSnapper.snap(model, facePoint, 50.0)!!
        assertEquals(SnapKind.WALL_FACE, faceSnap.kind)
        assertTrue(faceSnap.anchor is WallFaceRef)
        val faceAnchor = faceSnap.anchor as WallFaceRef
        assertEquals(wall.id, faceAnchor.elementId)
        assertEquals(WallFace.LEFT, faceAnchor.face)
        assertEquals(3000.0, faceAnchor.offsetFromStartMm, 1e-9)
        assertEquals(faceSnap.point, resolvedPoint(model, faceAnchor))
        assertEquals(facePoint, faceSnap.point)

        val axisCursor = Point2D(3000.0, 0.0)
        val axisSnap = DimensionAnchorSnapper.snap(model, axisCursor, 50.0)!!
        assertEquals(SnapKind.WALL_AXIS, axisSnap.kind)
        assertTrue(axisSnap.anchor is WallPointRef)
        val axisAnchor = axisSnap.anchor as WallPointRef
        assertEquals(wall.id, axisAnchor.elementId)
        assertEquals(3000.0, axisAnchor.offsetFromStartMm, 1e-9)
        assertEquals(axisSnap.point, resolvedPoint(model, axisAnchor))
    }

    @Test
    fun snapEsIndependienteDelOrdenDelMapaYDesempataPorId() {
        val elements = linkedMapOf<GeometryId, GeometryElement>(
            GeometryId("b") to VertexElement(GeometryId("b"), Point2D(10.0, 0.0)),
            GeometryId("a") to VertexElement(GeometryId("a"), Point2D(-10.0, 0.0))
        )
        val snap = DimensionAnchorSnapper.snap(elements, Point2D(0.0, 0.0), 20.0)
        assertEquals(VertexRef(GeometryId("a")), snap?.anchor)
        assertEquals(Point2D(-10.0, 0.0), snap?.point)
    }

    @Test
    fun snapDevuelveNullLejosDeCualquierAncla() {
        val (model, _, _) = setup()
        assertNull(DimensionAnchorSnapper.snap(model, Point2D(2000.0, 5000.0), 50.0))
    }

    @Test
    fun cotaEsSeleccionablePorHitTestYSeIgnoraSiEstaHuerfana() {
        val (model, wall, _) = setup()
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        val dim = model.get(dimId) as DimensionElement
        val res = DimensionResolver.resolveDimension(dim, model)
        val midpoint = res.lineStart!!.let { start ->
            Point2D(
                (start.x + res.lineEnd!!.x) / 2.0,
                (start.y + res.lineEnd!!.y) / 2.0
            )
        }
        assertTrue(HitTester.hit(model, midpoint, 10.0) is GeometryHit.Dimension)
        assertEquals(dimId, (HitTester.hit(model, midpoint, 10.0) as GeometryHit.Dimension).id)

        // En el eje de la pared, la cota no interfiere con la pared.
        val wallHit = HitTester.hit(model, Point2D(3000.0, 0.0), 10.0)
        assertTrue(wallHit is GeometryHit.Wall)

        // Al eliminar sus anclas la cota queda huérfana y deja de ser golpeable.
        FloorPlan.deleteWall(model, wall.id)
        assertNull(HitTester.hitDimension(model, midpoint, 10.0))
        assertTrue(HitTester.hit(model, midpoint, 10.0) is GeometryHit.None)
    }
}
