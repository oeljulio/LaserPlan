package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallJoinResolver
import com.personal.laserplan.geometry.WallJoinResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Regresiones de la variante de [HitTester] que reutiliza un snapshot y la
 * unión RAW_UNION ya capturados. Debe coincidir exactamente con la API sobre
 * [GeometryModel] y conservar los desempates deterministas.
 */
class HitTesterSnapshotTest {

    private fun scene(): Triple<GeometryModel, Map<GeometryId, GeometryElement>, WallJoinResult> {
        val model = GeometryModel()
        val wallA = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val wallB = FloorPlan.createWallAt(model, Point2D(2000.0, 0.0), Point2D(2000.0, 2000.0), 200.0)
        val wallC = FloorPlan.createWallAt(model, Point2D(2000.0, 2000.0), Point2D(0.0, 2000.0), 200.0)
        val wallD = FloorPlan.createWallAt(model, Point2D(0.0, 2000.0), Point2D(0.0, 0.0), 200.0)
        FloorPlan.createRoom(model, listOf(wallA, wallB, wallC, wallD), "Sala")
        FloorPlan.addOpening(
            model,
            wallA,
            OpeningType.DOOR,
            500.0,
            800.0,
            2100.0,
            WallFace.LEFT
        )
        val wallAElement = model.get(wallA) as WallElement
        val startVertex = wallAElement.startVertexId
        val endVertex = wallAElement.endVertexId
        DimensionPlan.create(
            model,
            VertexRef(startVertex),
            VertexRef(endVertex),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 600.0
        )
        model.add(CircleElement(GeometryId("circle"), Point2D(1000.0, 1000.0), 50.0))
        model.add(
            RectangleElement(
                GeometryId("rectangle"),
                Point2D(1300.0, 1300.0),
                Point2D(1500.0, 1500.0)
            )
        )
        model.add(
            SegmentElement(
                GeometryId("segment"),
                Segment(Point2D(1600.0, 1600.0), Point2D(1900.0, 1600.0))
            )
        )
        val snapshot = model.snapshot()
        val joinResult = WallJoinResolver.resolve(snapshot)
        check(joinResult is WallJoinResult.Success)
        return Triple(model, snapshot, joinResult)
    }

    @Test
    fun varianteSnapshotCoincideConModeloEnTodosLosTipos() {
        val (model, snapshot, joinResult) = scene()
        val cases = listOf(
            Point2D(0.0, 0.0) to GeometryHit.Vertex::class,
            Point2D(900.0, 0.0) to GeometryHit.Opening::class,
            Point2D(1000.0, 600.0) to GeometryHit.Dimension::class,
            Point2D(300.0, 0.0) to GeometryHit.Wall::class,
            Point2D(1050.0, 1000.0) to GeometryHit.Circle::class,
            Point2D(1400.0, 1400.0) to GeometryHit.Rectangle::class,
            Point2D(1750.0, 1600.0) to GeometryHit.Segment::class,
            Point2D(1000.0, 800.0) to GeometryHit.Room::class
        )
        for ((point, expectedType) in cases) {
            val expected = HitTester.hit(model, point, 10.0, joinResult)
            assertTrue(
                expectedType.isInstance(expected),
                "Se esperaba $expectedType en $point, obtenido $expected"
            )
            val actual = HitTester.hit(snapshot, point, 10.0, joinResult)
            assertEquals(expected, actual, "La variante con snapshot difiere en $point")
        }
        assertEquals(
            HitTester.hit(model, Point2D(1000.0, 800.0), 10.0),
            HitTester.hit(snapshot, Point2D(1000.0, 800.0), 10.0)
        )
    }

    @Test
    fun desempateDeVerticesYRectangulosUsaElIdMenorIndependientementeDelOrden() {
        val vertices = linkedMapOf<GeometryId, GeometryElement>()
        vertices[GeometryId("b")] = VertexElement(GeometryId("b"), Point2D(10.0, 0.0))
        vertices[GeometryId("a")] = VertexElement(GeometryId("a"), Point2D(-10.0, 0.0))
        assertEquals(
            GeometryHit.Vertex(GeometryId("a")),
            HitTester.hitVertex(vertices, Point2D(0.0, 0.0), 20.0)
        )

        val rectangles = linkedMapOf<GeometryId, GeometryElement>()
        val point = Point2D(500.0, 500.0)
        rectangles[GeometryId("z")] = RectangleElement(
            GeometryId("z"),
            Point2D(0.0, 0.0),
            Point2D(1000.0, 1000.0)
        )
        rectangles[GeometryId("a")] = RectangleElement(
            GeometryId("a"),
            Point2D(400.0, 400.0),
            Point2D(600.0, 600.0)
        )
        assertEquals(
            GeometryHit.Rectangle(GeometryId("a")),
            HitTester.hitRectangle(rectangles, point, 10.0)
        )
        assertTrue(HitTester.hit(rectangles, point, 10.0) is GeometryHit.Rectangle)
    }
}
