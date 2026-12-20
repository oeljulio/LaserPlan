package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class FloorPlanF1Test {

    @Test
    fun createWallBetweenConAnclasExistentesConservaIdentidades() {
        val model = GeometryModel()
        val wallA = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )
        val wallB = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 1000.0),
            Point2D(2000.0, 1000.0),
            100.0
        )
        val startVertex = (model.get(wallA) as WallElement).endVertexId
        val endVertex = (model.get(wallB) as WallElement).startVertexId

        val newWallId = FloorPlan.createWallBetween(
            model,
            WallAnchor.ExistingVertex(startVertex),
            WallAnchor.ExistingVertex(endVertex),
            thicknessMm = 250.0
        )

        val wall = model.get(newWallId) as WallElement
        assertEquals(startVertex, wall.startVertexId)
        assertEquals(endVertex, wall.endVertexId)
        assertEquals(250.0, wall.thicknessMm, 1e-9)
        assertEquals(1000.0, wall.lengthMm, 0.001)
        assertEquals(7, model.elementCount()) // 4 vértices + 3 paredes
    }

    @Test
    fun createWallBetweenReutilizaVerticeDentroDeToleranciaYNoDuplica() {
        val model = GeometryModel()
        val existingWall = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )
        val existingStartId = (model.get(existingWall) as WallElement).startVertexId

        val wallId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(0.4, 0.2)),
            WallAnchor.NewPoint(Point2D(0.0, 2000.0)),
            thicknessMm = 100.0
        )

        val wall = model.get(wallId) as WallElement
        assertEquals(existingStartId, wall.startVertexId)
        assertEquals(Point2D(0.0, 0.0), wall.axis.start)
        assertEquals(2000.0, wall.lengthMm, 0.001)
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        assertEquals(3, vertices.size)
    }

    @Test
    fun paredDe3000mmConAnclasNuevas_precisionExacta() {
        val model = GeometryModel()

        val wallId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(0.0, 0.0)),
            WallAnchor.NewPoint(Point2D(3000.0, 0.0)),
            thicknessMm = 200.0
        )

        val wall = model.get(wallId) as WallElement
        assertEquals(3000.0, wall.lengthMm, 0.001)
        assertEquals(3000.0, wall.axis.end.x, 0.001)
        assertEquals(0.0, wall.axis.end.y, 0.001)
        assertEquals(2, model.snapshot().values.count { it is VertexElement })
        assertEquals(1, model.snapshot().values.count { it is WallElement })
    }

    @Test
    fun createWallBetweenRechazaDegeneradosYNoModificaElModelo() {
        val model = GeometryModel()
        val before = model.snapshot()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallBetween(
                model,
                WallAnchor.NewPoint(Point2D(0.0, 0.0)),
                WallAnchor.NewPoint(Point2D(0.5, 0.0)),
                thicknessMm = 200.0
            )
        }
        assertEquals(before, model.snapshot())

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallBetween(
                model,
                WallAnchor.NewPoint(Point2D(0.0, 0.0)),
                WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
                thicknessMm = 0.0
            )
        }
        assertEquals(before, model.snapshot())

        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )
        val wall = model.get(wallId) as WallElement
        val afterWall = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallBetween(
                model,
                WallAnchor.ExistingVertex(wall.startVertexId),
                WallAnchor.ExistingVertex(wall.startVertexId),
                thicknessMm = 100.0
            )
        }
        assertEquals(afterWall, model.snapshot())
    }

    @Test
    fun createRectangleGeneraExactamenteCuatroVerticesYCuatroParedesCompartidas() {
        val model = GeometryModel()

        val result = FloorPlan.createRectangle(
            model = model,
            cornerA = Point2D(0.0, 0.0),
            cornerB = Point2D(2000.0, 1000.0),
            thicknessMm = 200.0
        )

        assertEquals(4, result.vertexIds.size)
        assertEquals(4, result.vertexIds.toSet().size)
        assertEquals(4, result.wallIds.size)
        assertEquals(4, result.wallIds.toSet().size)
        assertEquals(null, result.roomId)

        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(4, vertices.size)
        assertEquals(4, walls.size)

        val vertexIdSet = result.vertexIds.toSet()
        for (wall in walls) {
            assertTrue(vertexIdSet.contains(wall.startVertexId))
            assertTrue(vertexIdSet.contains(wall.endVertexId))
            assertTrue(wall.lengthMm == 2000.0 || wall.lengthMm == 1000.0)
        }
        assertEquals(6000.0, walls.map { it.lengthMm }.sum(), 0.001)
    }

    @Test
    fun createRectangleConHabitacionCalculaAreaYValida() {
        val model = GeometryModel()

        val result = FloorPlan.createRectangle(
            model = model,
            cornerA = Point2D(0.0, 0.0),
            cornerB = Point2D(2000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Salón"
        )

        val roomId = assertNotNull(result.roomId)
        val room = model.get(roomId) as RoomElement
        assertEquals("Salón", room.name)
        assertEquals(result.wallIds, room.wallIds)
        assertEquals(4, room.outline.size)
        assertEquals(2_000_000.0, room.areaMm2(), 0.001)
        assertEquals(9, model.elementCount()) // 4 vértices + 4 paredes + habitación
    }

    @Test
    fun createRectangleRechazaDegeneradosYNoModificaElModelo() {
        val model = GeometryModel()
        val before = model.snapshot()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRectangle(
                model,
                Point2D(0.0, 0.0),
                Point2D(0.0, 1000.0),
                thicknessMm = 200.0
            )
        }
        assertEquals(before, model.snapshot())

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRectangle(
                model,
                Point2D(0.0, 0.0),
                Point2D(0.5, 1000.0),
                thicknessMm = 200.0
            )
        }
        assertEquals(before, model.snapshot())
    }

    @Test
    fun createRectangleReutilizaVerticeExistenteSinDuplicar() {
        val model = GeometryModel()
        val existingWall = FloorPlan.createWallAt(
            model,
            Point2D(-1000.0, 0.0),
            Point2D(0.0, 0.0),
            100.0
        )
        val sharedVertexId = (model.get(existingWall) as WallElement).endVertexId

        val result = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            thicknessMm = 200.0
        )

        assertTrue(result.vertexIds.contains(sharedVertexId))
        val nearOrigin = model.snapshot().values.filterIsInstance<VertexElement>()
            .count { it.position.distanceTo(Point2D(0.0, 0.0)) <= GeometryTolerances.VERTEX_IDENTITY_MM }
        assertEquals(1, nearOrigin)
        assertEquals(5, model.snapshot().values.count { it is VertexElement })
        assertEquals(5, model.snapshot().values.count { it is WallElement })
    }

    @Test
    fun circleElementEsIndependienteNoTopologicoYValida() {
        val model = GeometryModel()
        model.ensureTestLayer(LayerId("pilares"))
        val circleId = FloorPlan.createCircle(
            model,
            center = Point2D(1000.0, 500.0),
            radiusMm = 250.0
        )

        val circle = model.get(circleId) as CircleElement
        assertEquals(Point2D(1000.0, 500.0), circle.center)
        assertEquals(250.0, circle.radiusMm, 1e-9)
        val bounds = circle.bounds()
        assertEquals(500.0, bounds.width(), 1e-9)
        assertEquals(500.0, bounds.height(), 1e-9)
        assertEquals(750.0, bounds.min.x, 1e-9)
        assertEquals(1250.0, bounds.max.x, 1e-9)
        assertEquals(250.0, bounds.min.y, 1e-9)
        assertEquals(750.0, bounds.max.y, 1e-9)

        val updated = model.updateMetadata(circleId) { element ->
            (element as CircleElement).copy(layerId = LayerId("pilares"))
        } as CircleElement
        assertEquals(LayerId("pilares"), updated.layerId)
        assertEquals(250.0, updated.radiusMm, 1e-9)

        assertFailsWith<InvalidGeometryException> {
            model.updateMetadata(circleId) { element ->
                (element as CircleElement).copy(radiusMm = 300.0)
            }
        }
    }

    @Test
    fun circleElementNoAlteraParedesNiHabitaciones() {
        val model = GeometryModel()
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Estancia"
        )
        val wallsBefore = rectangle.wallIds
        val roomBefore = model.get(assertNotNull(rectangle.roomId))

        val circleId = FloorPlan.createCircle(model, Point2D(1000.0, 500.0), 100.0)

        assertEquals(wallsBefore, rectangle.wallIds)
        assertEquals(roomBefore, model.get(assertNotNull(rectangle.roomId)))
        assertNotNull(model.get(circleId) as? CircleElement)
        assertEquals(10, model.elementCount()) // 9 + círculo
    }

    @Test
    fun createCircleRechazaRadioInvalido() {
        val model = GeometryModel()
        val before = model.snapshot()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createCircle(model, Point2D(0.0, 0.0), 0.0)
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createCircle(model, Point2D(0.0, 0.0), -10.0)
        }
        assertEquals(before, model.snapshot())
    }
}
