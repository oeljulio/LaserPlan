package com.personal.laserplan.geometry

import kotlin.math.abs
import kotlin.math.min
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Regresiones de creación de habitaciones por toque interior sobre la cara
 * topológica exacta, numeración/nombres, etiqueta interior y listados.
 */
class RoomCreationTest {

    private fun rooms(model: GeometryModel): List<RoomElement> =
        model.snapshot().values.filterIsInstance<RoomElement>()

    private fun walls(model: GeometryModel): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun createClosedRectangle(
        model: GeometryModel,
        minX: Double,
        minY: Double,
        maxX: Double,
        maxY: Double,
        thicknessMm: Double = 200.0
    ): List<GeometryId> {
        val corners = listOf(
            Point2D(minX, minY),
            Point2D(maxX, minY),
            Point2D(maxX, maxY),
            Point2D(minX, maxY)
        )
        val ids = ArrayList<GeometryId>()
        for (i in corners.indices) {
            ids.add(
                FloorPlan.createWallAt(
                    model,
                    corners[i],
                    corners[(i + 1) % corners.size],
                    thicknessMm
                )
            )
        }
        return ids
    }

    private fun createPolygonWalls(
        model: GeometryModel,
        points: List<Point2D>,
        thicknessMm: Double = 200.0
    ): List<GeometryId> {
        val ids = ArrayList<GeometryId>()
        for (i in points.indices) {
            ids.add(
                FloorPlan.createWallAt(
                    model,
                    points[i],
                    points[(i + 1) % points.size],
                    thicknessMm
                )
            )
        }
        return ids
    }

    private fun strictlyInside(points: List<Point2D>, point: Point2D): Boolean {
        if (!PlanGeometry.polygonContains(points, point)) return false
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            if (PlanGeometry.distancePointToSegment(point, Segment(a, b)) <=
                GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                return false
            }
        }
        return true
    }

    private fun distanceToBoundary(points: List<Point2D>, point: Point2D): Double {
        var best = Double.POSITIVE_INFINITY
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            best = min(best, PlanGeometry.distancePointToSegment(point, Segment(a, b)))
        }
        return best
    }

    @Test
    fun toqueInteriorPrevisualizaCaraExactaSinMutarYConfirmaConNumeracionAutomatica() {
        val model = GeometryModel()
        val wallIds = createClosedRectangle(model, 0.0, 0.0, 4000.0, 3000.0)
        val before = model.snapshot()

        val preview = FloorPlan.previewRoomAt(model, Point2D(2000.0, 1500.0))

        assertEquals(wallIds.toSet(), preview.wallIds.toSet())
        assertEquals(4, preview.outline.size)
        assertEquals(12.0, preview.areaM2(), 1e-6)
        assertEquals(14.0, preview.perimeterM(), 1e-6)
        assertTrue(strictlyInside(preview.outline, preview.labelPointMm()))
        assertEquals(before, model.snapshot())
        assertEquals(4, walls(model).size)

        val roomId = FloorPlan.createRoomFromPoint(
            model,
            Point2D(2000.0, 1500.0)
        )

        val room = model.get(roomId) as RoomElement
        assertEquals("001", room.number)
        assertEquals("Área 1", room.name)
        assertEquals(preview.wallIds, room.wallIds)
        assertEquals(preview.outline, room.outline)
        assertEquals(12.0, room.areaM2(), 1e-6)
        assertEquals(4, walls(model).size)
        assertEquals(before.values.filterIsInstance<VertexElement>().size,
            model.snapshot().values.filterIsInstance<VertexElement>().size)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rechazaPuntoExteriorPuntoSobreParedCaraAbiertaYRegionDuplicada() {
        val emptyModel = GeometryModel()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(emptyModel, Point2D(0.0, 0.0))
        }

        // Cadena abierta: no hay cara cerrada.
        val openModel = GeometryModel()
        FloorPlan.createWallAt(openModel, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        FloorPlan.createWallAt(openModel, Point2D(2000.0, 0.0), Point2D(2000.0, 2000.0), 200.0)
        FloorPlan.createWallAt(openModel, Point2D(2000.0, 2000.0), Point2D(0.0, 2000.0), 200.0)
        val openBefore = openModel.snapshot()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(openModel, Point2D(1000.0, 1000.0))
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRoomFromPoint(openModel, Point2D(1000.0, 1000.0))
        }
        assertEquals(openBefore, openModel.snapshot())

        val model = GeometryModel()
        createClosedRectangle(model, 0.0, 0.0, 2000.0, 2000.0)

        // Exterior.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, Point2D(3000.0, 1000.0))
        }
        // Sobre el eje de una pared: no es interior estricto.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, Point2D(1000.0, 0.0))
        }
        // Vértice.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, Point2D(0.0, 0.0))
        }

        FloorPlan.createRoomFromPoint(model, Point2D(1000.0, 1000.0))
        val afterFirst = model.snapshot()
        val duplicate = assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, Point2D(1500.0, 1500.0))
        }
        assertTrue(duplicate.message?.contains("ocupada") == true || duplicate.message?.contains("duplic") == true)
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRoomFromPoint(model, Point2D(1500.0, 1500.0), "002", "Otra")
        }
        assertEquals(1, rooms(model).size)
        assertEquals(afterFirst, model.snapshot())
    }

    @Test
    fun rechazaRegionAmbiguaConIslaInteriorYPermiteLaCaraSimpleInterior() {
        val model = GeometryModel()
        createClosedRectangle(model, 0.0, 0.0, 6000.0, 6000.0)
        createClosedRectangle(model, 2000.0, 2000.0, 4000.0, 4000.0)

        // La región anular entre ambos cuadrados no es una cara simple.
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, Point2D(1000.0, 1000.0))
        }
        // El cuadrado interior sí es una cara cerrada simple y no ambigua.
        val inner = FloorPlan.previewRoomAt(model, Point2D(3000.0, 3000.0))
        assertEquals(4.0, inner.areaM2(), 1e-6)
        val roomId = FloorPlan.createRoomFromPoint(model, Point2D(3000.0, 3000.0))
        assertEquals(roomId, rooms(model).single().id)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun caraConPuenteInteriorSeRechazaComoNoSimple() {
        val model = GeometryModel()
        createClosedRectangle(model, 0.0, 0.0, 4000.0, 4000.0)
        // Pared interior que nace de la pared izquierda y termina libremente.
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(0.0, 2000.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 2000.0)),
            200.0
        )
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.previewRoomAt(model, Point2D(3000.0, 3000.0))
        }
        assertTrue(rooms(model).isEmpty())
    }

    @Test
    fun carasContiguasConUnionTCompartenParedYConservanHuecos() {
        val model = GeometryModel()
        createClosedRectangle(model, 0.0, 0.0, 4000.0, 2000.0)
        val partition = FloorPlan.createWallBetweenDetailed(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 2000.0)),
            200.0
        )
        val partitionId = partition.wallIds.single()
        val openingId = FloorPlan.addOpening(
            model,
            partitionId,
            OpeningType.DOOR,
            500.0,
            900.0,
            2100.0,
            WallFace.LEFT
        )

        val previewLeft = FloorPlan.previewRoomAt(model, Point2D(1000.0, 1000.0))
        val previewRight = FloorPlan.previewRoomAt(model, Point2D(3000.0, 1000.0))
        assertTrue(partitionId in previewLeft.wallIds)
        assertTrue(partitionId in previewRight.wallIds)
        assertEquals(4.0, previewLeft.areaM2(), 1e-6)
        assertEquals(4.0, previewRight.areaM2(), 1e-6)

        val wallCount = walls(model).size
        val leftId = FloorPlan.createRoomFromPoint(model, Point2D(1000.0, 1000.0))
        val rightId = FloorPlan.createRoomFromPoint(
            model,
            Point2D(3000.0, 1000.0),
            number = "",
            name = ""
        )
        val left = model.get(leftId) as RoomElement
        val right = model.get(rightId) as RoomElement
        assertEquals("001", left.number)
        assertEquals("Área 1", left.name)
        assertEquals("002", right.number)
        assertEquals("Área 2", right.name)
        assertTrue(partitionId in left.wallIds)
        assertTrue(partitionId in right.wallIds)
        assertEquals(wallCount, walls(model).size)
        assertEquals(partitionId, (model.get(openingId) as WallOpeningElement).wallId)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun carasEnCruzYObliguanSeDetectanSinGeometriaDuplicada() {
        // Cruz: cuatro cuadrantes.
        val crossModel = GeometryModel()
        createClosedRectangle(crossModel, 0.0, 0.0, 4000.0, 4000.0)
        FloorPlan.createWallBetween(
            crossModel,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 4000.0)),
            200.0
        )
        FloorPlan.createWallBetween(
            crossModel,
            WallAnchor.NewPoint(Point2D(0.0, 2000.0)),
            WallAnchor.NewPoint(Point2D(4000.0, 2000.0)),
            200.0
        )
        val crossWallCount = walls(crossModel).size
        val quadrantPoints = listOf(
            Point2D(1000.0, 1000.0),
            Point2D(3000.0, 1000.0),
            Point2D(3000.0, 3000.0),
            Point2D(1000.0, 3000.0)
        )
        val crossRoomIds = quadrantPoints.map { point ->
            val preview = FloorPlan.previewRoomAt(crossModel, point)
            assertEquals(4.0, preview.areaM2(), 1e-6)
            FloorPlan.createRoomFromPoint(crossModel, point)
        }
        assertEquals(4, crossRoomIds.toSet().size)
        assertEquals(listOf("001", "002", "003", "004"), rooms(crossModel).map { it.number }.sorted())
        assertEquals(crossWallCount, walls(crossModel).size)
        assertEquals(16.0, rooms(crossModel).sumOf { it.areaM2() }, 1e-6)
        FloorPlan.validatePlan(crossModel.snapshot())

        // Oblicua: una diagonal entre esquinas divide el rectángulo en dos triángulos.
        val obliqueModel = GeometryModel()
        createClosedRectangle(obliqueModel, 0.0, 0.0, 4000.0, 3000.0)
        val diagonal = FloorPlan.createWallBetweenDetailed(
            obliqueModel,
            WallAnchor.NewPoint(Point2D(0.0, 0.0)),
            WallAnchor.NewPoint(Point2D(4000.0, 3000.0)),
            200.0
        )
        val diagonalId = diagonal.wallIds.single()
        val obliqueWallCount = walls(obliqueModel).size
        val lower = FloorPlan.previewRoomAt(obliqueModel, Point2D(2500.0, 500.0))
        val upper = FloorPlan.previewRoomAt(obliqueModel, Point2D(1000.0, 2500.0))
        assertEquals(3, lower.outline.size)
        assertEquals(3, upper.outline.size)
        assertTrue(diagonalId in lower.wallIds)
        assertTrue(diagonalId in upper.wallIds)
        val lowerId = FloorPlan.createRoomFromPoint(obliqueModel, Point2D(2500.0, 500.0))
        val upperId = FloorPlan.createRoomFromPoint(obliqueModel, Point2D(1000.0, 2500.0))
        val lowerRoom = obliqueModel.get(lowerId) as RoomElement
        val upperRoom = obliqueModel.get(upperId) as RoomElement
        assertEquals(6.0, lowerRoom.areaM2(), 1e-6)
        assertEquals(6.0, upperRoom.areaM2(), 1e-6)
        assertTrue(diagonalId in lowerRoom.wallIds)
        assertTrue(diagonalId in upperRoom.wallIds)
        assertEquals(obliqueWallCount, walls(obliqueModel).size)
        FloorPlan.validatePlan(obliqueModel.snapshot())
    }

    @Test
    fun habitacionIrregularEnLYEtiquetaEvitaCentroideExteriorOEnBorde() {
        val model = GeometryModel()
        val lShape = listOf(
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            Point2D(4000.0, 2000.0),
            Point2D(2000.0, 2000.0),
            Point2D(2000.0, 4000.0),
            Point2D(0.0, 4000.0)
        )
        createPolygonWalls(model, lShape)

        val preview = FloorPlan.previewRoomAt(model, Point2D(1000.0, 1000.0))
        assertEquals(6, preview.outline.size)
        assertEquals(12.0, preview.areaM2(), 1e-6)
        val roomId = FloorPlan.createRoomFromPoint(model, Point2D(1000.0, 1000.0))
        val room = model.get(roomId) as RoomElement

        val label = room.labelPointMm()
        assertTrue(strictlyInside(room.outline, label))
        // La media de vértices cae en el vértice cóncavo (2000, 2000), sobre el borde.
        val vertexAverage = Point2D(
            room.outline.sumOf { it.x } / room.outline.size,
            room.outline.sumOf { it.y } / room.outline.size
        )
        assertFalse(strictlyInside(room.outline, vertexAverage))
        assertTrue(distanceToBoundary(room.outline, label) > 1.0)
        val listing = room.listing()
        assertEquals(roomId, listing.roomId)
        assertEquals("001", listing.number)
        assertEquals("Área 1", listing.name)
        assertEquals(12.0, listing.areaM2, 1e-6)
        assertEquals(label, listing.labelPointMm)
    }

    @Test
    fun poleOfInaccessibilityQuedaDentroEnFormaEnUYEstrechaYSeRecalculaAlCambiarGeometria() {
        val uShape = listOf(
            Point2D(0.0, 0.0),
            Point2D(3000.0, 0.0),
            Point2D(3000.0, 3000.0),
            Point2D(2000.0, 3000.0),
            Point2D(2000.0, 1000.0),
            Point2D(1000.0, 1000.0),
            Point2D(1000.0, 3000.0),
            Point2D(0.0, 3000.0)
        )
        val vertexAverage = Point2D(
            uShape.sumOf { it.x } / uShape.size,
            uShape.sumOf { it.y } / uShape.size
        )
        assertFalse(strictlyInside(uShape, vertexAverage))
        val label = RoomLabelPlacement.labelPointMm(uShape)
        assertTrue(strictlyInside(uShape, label))
        assertTrue(distanceToBoundary(uShape, label) > 1.0)

        val narrow = listOf(
            Point2D(0.0, 0.0),
            Point2D(10000.0, 0.0),
            Point2D(10000.0, 200.0),
            Point2D(0.0, 200.0)
        )
        val narrowLabel = RoomLabelPlacement.labelPointMm(narrow)
        assertTrue(strictlyInside(narrow, narrowLabel))
        assertTrue(distanceToBoundary(narrow, narrowLabel) > 50.0)

        // Recalcular al cambiar la geometría de la habitación.
        val model = GeometryModel()
        val rectangle = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val roomId = rectangle.roomId!!
        val roomBefore = model.get(roomId) as RoomElement
        val labelBefore = roomBefore.labelPointMm()
        val farCorner = FloorPlan.findVertexAt(model, Point2D(4000.0, 3000.0), 1.0)!!
        FloorPlan.moveVertex(model, farCorner.id, Point2D(6000.0, 3000.0))
        val roomAfter = model.get(roomId) as RoomElement
        val labelAfter = roomAfter.labelPointMm()
        assertNotEquals(labelBefore, labelAfter)
        assertTrue(strictlyInside(roomAfter.outline, labelAfter))
        assertEquals(15.0, roomAfter.areaM2(), 1e-6)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun numeracionNombresAutomaticosDuplicadosYEdicionAtomica() {
        val model = GeometryModel()
        // Cuatro recintos independientes.
        createClosedRectangle(model, 0.0, 0.0, 2000.0, 2000.0)
        createClosedRectangle(model, 5000.0, 0.0, 7000.0, 2000.0)
        createClosedRectangle(model, 10000.0, 0.0, 12000.0, 2000.0)
        createClosedRectangle(model, 15000.0, 0.0, 17000.0, 2000.0)

        val r1 = FloorPlan.createRoomFromPoint(model, Point2D(1000.0, 1000.0))
        val r2 = FloorPlan.createRoomFromPoint(model, Point2D(6000.0, 1000.0))
        val r3 = FloorPlan.createRoomFromPoint(model, Point2D(11000.0, 1000.0))
        assertEquals("001", (model.get(r1) as RoomElement).number)
        assertEquals("Área 1", (model.get(r1) as RoomElement).name)
        assertEquals("002", (model.get(r2) as RoomElement).number)
        assertEquals("Área 2", (model.get(r2) as RoomElement).name)
        assertEquals("003", (model.get(r3) as RoomElement).number)
        assertEquals("Área 3", (model.get(r3) as RoomElement).name)

        // Eliminar una habitación no renumera las restantes.
        FloorPlan.deleteRoom(model, r2)
        assertEquals("001", (model.get(r1) as RoomElement).number)
        assertEquals("003", (model.get(r3) as RoomElement).number)
        assertEquals(listOf("001", "003"), rooms(model).map { it.number }.sorted())

        val r4 = FloorPlan.createRoomFromPoint(model, Point2D(16000.0, 1000.0))
        assertEquals("004", (model.get(r4) as RoomElement).number)
        assertEquals("Área 4", (model.get(r4) as RoomElement).name)

        // Quinto recinto: número duplicado rechazado atómicamente.
        createClosedRectangle(model, 20000.0, 0.0, 22000.0, 2000.0)
        val beforeDuplicate = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRoomFromPoint(
                model,
                Point2D(21000.0, 1000.0),
                number = "1",
                name = "Salón"
            )
        }
        assertEquals(beforeDuplicate, model.snapshot())

        // Número explícito normalizado ("010") y nombre explícito.
        val r5 = FloorPlan.createRoomFromPoint(
            model,
            Point2D(21000.0, 1000.0),
            number = "10",
            name = "Salón"
        )
        val room5 = model.get(r5) as RoomElement
        assertEquals("010", room5.number)
        assertEquals("Salón", room5.name)

        // Edición atómica de número y nombre conservando identidad y paredes.
        val wallsBefore = room5.wallIds
        val outlineBefore = room5.outline
        val updated = FloorPlan.updateRoom(model, r5, "011", "Cocina")
        assertEquals(r5, updated.id)
        assertEquals("011", updated.number)
        assertEquals("Cocina", updated.name)
        assertEquals(wallsBefore, updated.wallIds)
        assertEquals(outlineBefore, updated.outline)

        // Duplicado y vacíos rechazados sin modificar el modelo.
        val beforeInvalid = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.updateRoom(model, r5, "001", "Cocina")
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.updateRoom(model, r5, "", "Cocina")
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.updateRoom(model, r5, "011", "   ")
        }
        assertEquals(beforeInvalid, model.snapshot())

        // Listados derivados ordenados y sin perder superficies/perímetros.
        val listings = FloorPlan.roomListings(model.snapshot())
        assertEquals(listOf("001", "003", "004", "011"), listings.map { it.number })
        assertTrue(listings.all { it.areaM2 == 4.0 && it.perimeterM == 8.0 })
        assertNotNull(listings.firstOrNull { it.roomId == r5 })
        FloorPlan.validatePlan(model.snapshot())
    }
}
