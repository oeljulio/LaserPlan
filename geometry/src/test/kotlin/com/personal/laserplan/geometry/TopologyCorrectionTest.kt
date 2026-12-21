package com.personal.laserplan.geometry

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TopologyCorrectionTest {

    private fun walls(model: GeometryModel): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun vertices(model: GeometryModel): List<VertexElement> =
        model.snapshot().values.filterIsInstance<VertexElement>()

    private fun vertexAt(model: GeometryModel, x: Double, y: Double): VertexElement {
        return vertices(model).first {
            it.position.distanceTo(Point2D(x, y)) <= 1e-6
        }
    }

    private fun endpoints(wall: WallElement): List<GeometryId> =
        listOf(wall.startVertexId, wall.endVertexId)

    @Test
    fun esquinaLMantieneIdentidadCompartidaConAnclaNueva() {
        val model = GeometryModel()
        val wall1 = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val cornerId = (model.get(wall1) as WallElement).endVertexId

        val wall2 = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(500.0, 1000.0)),
            thicknessMm = 200.0
        )

        val second = model.get(wall2) as WallElement
        assertEquals(cornerId, second.startVertexId)
        assertEquals(2, walls(model).size)
        assertEquals(3, vertices(model).size)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun interseccionTSobreParedExistenteDivideComparteVerticeYConservaHueco() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            horizontalId,
            OpeningType.DOOR,
            100.0,
            300.0,
            2000.0,
            WallFace.LEFT
        )

        val verticalId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
            thicknessMm = 150.0
        )

        val wallList = walls(model)
        assertEquals(3, wallList.size)
        assertEquals(4, vertices(model).size)
        assertNull(model.getOrNull(horizontalId))
        assertNotNull(model.getOrNull(verticalId))

        val center = vertexAt(model, 1000.0, 0.0)
        val horizontalParts = wallList.filter { wall ->
            kotlin.math.abs(wall.axis.start.y) <= 1e-9 &&
                kotlin.math.abs(wall.axis.end.y) <= 1e-9
        }
        assertEquals(2, horizontalParts.size)
        for (part in horizontalParts) {
            assertTrue(endpoints(part).contains(center.id))
            assertEquals(200.0, part.thicknessMm, 1e-9)
            assertEquals(1000.0, part.lengthMm, 1e-6)
        }

        val vertical = model.get(verticalId) as WallElement
        assertEquals(center.id, vertical.startVertexId)
        assertEquals(150.0, vertical.thicknessMm, 1e-9)

        val opening = model.get(openingId) as WallOpeningElement
        val firstPart = horizontalParts.first { it.axis.start.x == 0.0 }
        assertEquals(firstPart.id, opening.wallId)
        assertEquals(100.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(300.0, opening.widthMm, 1e-9)
        assertEquals(2000.0, opening.heightMm, 1e-9)
        assertEquals(OpeningType.DOOR, opening.type)
        assertEquals(WallFace.LEFT, opening.referenceFace)
        assertEquals(Point2D(100.0, 0.0), opening.placement.start)
        assertEquals(Point2D(400.0, 0.0), opening.placement.end)

        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun interseccionTReubicaHuecoEnSegundaMitadConservandoPosicionFisica() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            horizontalId,
            OpeningType.WINDOW,
            1200.0,
            400.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 1.0
        )

        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
            100.0
        )

        val opening = model.get(openingId) as WallOpeningElement
        val secondPart = walls(model).first { wall ->
            kotlin.math.abs(wall.axis.start.y) <= 1e-9 &&
                kotlin.math.abs(wall.axis.end.y) <= 1e-9 &&
                wall.axis.start.x == 1000.0
        }
        assertEquals(secondPart.id, opening.wallId)
        assertEquals(200.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(400.0, opening.widthMm, 1e-9)
        assertEquals(1200.0, opening.heightMm, 1e-9)
        assertEquals(OpeningType.WINDOW, opening.type)
        assertEquals(WallFace.RIGHT, opening.referenceFace)
        assertEquals(Point2D(1200.0, 0.0), opening.placement.start)
        assertEquals(Point2D(1600.0, 0.0), opening.placement.end)
    }

    @Test
    fun corteQueAtraviesaHuecoSeRechazaSinModificarElModelo() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        FloorPlan.addOpening(
            model,
            horizontalId,
            OpeningType.DOOR,
            800.0,
            400.0,
            2000.0,
            WallFace.LEFT
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createWallBetween(
                model,
                WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
                WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
                100.0
            )
        }

        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun splitWallPublicoActualizaHuecoYRechazaCasosInvalidos() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            1200.0,
            400.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 1.0
        )

        val result = FloorPlan.splitWall(model, wallId, Point2D(500.0, 0.0))

        assertEquals(wallId, result.originalWallId)
        assertEquals(500.0, result.offsetMm, 1e-9)
        assertNull(model.getOrNull(wallId))
        val first = model.get(result.firstWallId) as WallElement
        val second = model.get(result.secondWallId) as WallElement
        assertEquals(500.0, first.lengthMm, 1e-9)
        assertEquals(1500.0, second.lengthMm, 1e-9)
        assertEquals(result.vertexId, first.endVertexId)
        assertEquals(result.vertexId, second.startVertexId)
        assertEquals(Point2D(500.0, 0.0), vertexAt(model, 500.0, 0.0).position)

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(second.id, opening.wallId)
        assertEquals(700.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(Point2D(1200.0, 0.0), opening.placement.start)
        assertEquals(Point2D(1600.0, 0.0), opening.placement.end)

        // Punto fuera de la pared y extremo: rechazo atómico.
        val before = model.snapshot()
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.splitWall(model, second.id, Point2D(1000.0, 500.0))
        }
        assertFailsWith<InvalidGeometryException> {
            FloorPlan.splitWall(model, second.id, Point2D(500.0, 0.0))
        }
        assertEquals(before, model.snapshot())
    }

    @Test
    fun interseccionCruzDivideAmbasParedesYComparteUnUnicoVertice() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )

        // createWallAt atraviesa la horizontal en (1000, 0): debe dividir ambas.
        FloorPlan.createWallAt(
            model,
            Point2D(1000.0, -1000.0),
            Point2D(1000.0, 1000.0),
            150.0
        )

        val wallList = walls(model)
        assertEquals(4, wallList.size)
        assertEquals(5, vertices(model).size)
        assertNull(model.getOrNull(horizontalId))

        val center = vertexAt(model, 1000.0, 0.0)
        val horizontalParts = wallList.filter { wall ->
            kotlin.math.abs(wall.axis.start.y) <= 1e-9 &&
                kotlin.math.abs(wall.axis.end.y) <= 1e-9
        }
        val verticalParts = wallList.filter { wall ->
            kotlin.math.abs(wall.axis.start.x - 1000.0) <= 1e-9 &&
                kotlin.math.abs(wall.axis.end.x - 1000.0) <= 1e-9
        }
        assertEquals(2, horizontalParts.size)
        assertEquals(2, verticalParts.size)
        for (wall in wallList) {
            assertTrue(endpoints(wall).contains(center.id), "Pared sin vértice central: $wall")
            assertEquals(1000.0, wall.lengthMm, 1e-6)
        }
        assertEquals(2, horizontalParts.count { it.thicknessMm == 200.0 })
        assertEquals(2, verticalParts.count { it.thicknessMm == 150.0 })

        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun interseccionOblicuaDivideAmbasParedesEnElCruce() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(800.0, -500.0)),
            WallAnchor.NewPoint(Point2D(1400.0, 100.0)),
            100.0
        )

        val wallList = walls(model)
        assertEquals(4, wallList.size)
        assertEquals(5, vertices(model).size)
        assertNull(model.getOrNull(horizontalId))

        val center = vertexAt(model, 1300.0, 0.0)
        val horizontalParts = wallList.filter { wall ->
            kotlin.math.abs(wall.axis.start.y) <= 1e-9 &&
                kotlin.math.abs(wall.axis.end.y) <= 1e-9
        }
        assertEquals(2, horizontalParts.size)
        assertEquals(
            listOf(700.0, 1300.0),
            horizontalParts.map { it.lengthMm }.sorted()
        )
        assertEquals(1300.0, horizontalParts.maxOf { it.lengthMm }, 1e-6)
        assertEquals(700.0, horizontalParts.minOf { it.lengthMm }, 1e-6)

        for (wall in wallList) {
            assertTrue(endpoints(wall).contains(center.id), "Pared sin vértice común: $wall")
        }

        val diagonalParts = wallList.filterNot { it in horizontalParts }
        assertEquals(2, diagonalParts.size)
        assertEquals(
            sqrt(500.0 * 500.0 + 500.0 * 500.0),
            diagonalParts.maxOf { it.lengthMm },
            1e-6
        )
        assertEquals(
            sqrt(100.0 * 100.0 + 100.0 * 100.0),
            diagonalParts.minOf { it.lengthMm },
            1e-6
        )

        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun interseccionTInversaDivideLaParedNuevaYReutilizaVerticeExistente() {
        val model = GeometryModel()
        val existingVertical = FloorPlan.createWallAt(
            model,
            Point2D(500.0, -1000.0),
            Point2D(500.0, 0.0),
            150.0
        )
        val existingCenterVertex = (model.get(existingVertical) as WallElement).endVertexId

        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(0.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            100.0
        )

        assertEquals(3, walls(model).size)
        assertEquals(4, vertices(model).size)
        val vertical = model.get(existingVertical) as WallElement
        assertEquals(existingCenterVertex, vertical.endVertexId)

        val horizontalParts = walls(model).filter { it.id != existingVertical }
        assertEquals(2, horizontalParts.size)
        for (part in horizontalParts) {
            assertTrue(endpoints(part).contains(existingCenterVertex))
            assertEquals(500.0, part.lengthMm, 1e-6)
        }
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun paredNuevaConMultiplesInterseccionesSeDivideEnTodosLosCruces() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(500.0, -1000.0), Point2D(500.0, 1000.0), 150.0)
        FloorPlan.createWallAt(model, Point2D(1500.0, -1000.0), Point2D(1500.0, 1000.0), 150.0)

        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(0.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            100.0
        )

        val wallList = walls(model)
        assertEquals(7, wallList.size) // 2 verticales x2 + 3 horizontales
        assertEquals(8, vertices(model).size)
        val crossing1 = vertexAt(model, 500.0, 0.0)
        val crossing2 = vertexAt(model, 1500.0, 0.0)

        val horizontalParts = wallList.filter { wall ->
            kotlin.math.abs(wall.axis.start.y) <= 1e-9 &&
                kotlin.math.abs(wall.axis.end.y) <= 1e-9
        }
        assertEquals(3, horizontalParts.size)
        assertEquals(
            listOf(500.0, 500.0, 1000.0),
            horizontalParts.map { it.lengthMm }.sorted()
        )
        assertEquals(4, wallList.count { endpoints(it).contains(crossing1.id) })
        assertEquals(4, wallList.count { endpoints(it).contains(crossing2.id) })
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloDuplicadoSeRechazaYNoModificaElModelo() {
        val model = GeometryModel()
        val first = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )
        val before = model.snapshot()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRectangle(
                model,
                Point2D(0.0, 0.0),
                Point2D(2000.0, 1000.0),
                200.0
            )
        }
        assertEquals(before, model.snapshot())
        assertEquals(4, first.wallIds.size)
        assertEquals(4, walls(model).size)
        assertEquals(4, vertices(model).size)
    }

    @Test
    fun rectanguloQueCruzaParedExistenteMantieneHabitacionYTopologia() {
        val model = GeometryModel()
        FloorPlan.createWallAt(
            model,
            Point2D(1000.0, -500.0),
            Point2D(1000.0, 1500.0),
            150.0
        )

        val result = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "Sala"
        )

        val wallList = walls(model)
        // Pared existente dividida en 3 (cruza borde inferior y superior) +
        // lados izq/der (2) + lados sup/inf divididos (4) = 9
        assertEquals(9, wallList.size)
        assertEquals(8, vertices(model).size)

        val bottomCross = vertexAt(model, 1000.0, 0.0)
        val topCross = vertexAt(model, 1000.0, 1000.0)
        assertTrue(wallList.count { endpoints(it).contains(bottomCross.id) } >= 3)
        assertTrue(wallList.count { endpoints(it).contains(topCross.id) } >= 3)

        val room = model.get(assertNotNull(result.roomId)) as RoomElement
        assertEquals(2_000_000.0, room.areaMm2(), 0.001)
        assertTrue(room.outline.contains(Point2D(1000.0, 0.0)))
        assertTrue(room.outline.contains(Point2D(1000.0, 1000.0)))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun paredCompartidaPorDosHabitacionesSeDividePreservandoOrdenYContorno() {
        val model = GeometryModel()
        val wBottomLeft = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val wBottomRight = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val wRight = FloorPlan.createWallAt(model, Point2D(400.0, 0.0), Point2D(400.0, 200.0), 100.0)
        val wTopRight = FloorPlan.createWallAt(model, Point2D(400.0, 200.0), Point2D(200.0, 200.0), 100.0)
        val wTopLeft = FloorPlan.createWallAt(model, Point2D(200.0, 200.0), Point2D(0.0, 200.0), 100.0)
        val wLeft = FloorPlan.createWallAt(model, Point2D(0.0, 200.0), Point2D(0.0, 0.0), 100.0)
        val sharedWall = FloorPlan.createWallAt(model, Point2D(200.0, 0.0), Point2D(200.0, 200.0), 100.0)

        val leftRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomLeft, sharedWall, wTopLeft, wLeft),
            "Izquierda"
        )
        val rightRoomId = FloorPlan.createRoom(
            model,
            listOf(wBottomRight, wRight, wTopRight, sharedWall),
            "Derecha"
        )
        val leftAreaBefore = (model.get(leftRoomId) as RoomElement).areaMm2()
        val rightAreaBefore = (model.get(rightRoomId) as RoomElement).areaMm2()

        val split = FloorPlan.splitWall(model, sharedWall, Point2D(200.0, 100.0))

        val left = model.get(leftRoomId) as RoomElement
        val right = model.get(rightRoomId) as RoomElement
        assertEquals(
            listOf(wBottomLeft, split.firstWallId, split.secondWallId, wTopLeft, wLeft),
            left.wallIds
        )
        assertEquals(
            listOf(wBottomRight, wRight, wTopRight, split.secondWallId, split.firstWallId),
            right.wallIds
        )
        assertEquals("Izquierda", left.name)
        assertEquals("Derecha", right.name)
        assertEquals(5, left.outline.size)
        assertEquals(5, right.outline.size)
        assertTrue(left.outline.contains(Point2D(200.0, 100.0)))
        assertTrue(right.outline.contains(Point2D(200.0, 100.0)))
        assertEquals(leftAreaBefore, left.areaMm2(), 1e-6)
        assertEquals(rightAreaBefore, right.areaMm2(), 1e-6)
        assertEquals(40_000.0, left.areaMm2(), 1e-6)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun validatePlanRechazaInterseccionSinVerticeCompartido() {
        val v0 = VertexElement(GeometryId("v0"), Point2D(0.0, 0.0))
        val v1 = VertexElement(GeometryId("v1"), Point2D(2000.0, 0.0))
        val v2 = VertexElement(GeometryId("v2"), Point2D(1000.0, -1000.0))
        val v3 = VertexElement(GeometryId("v3"), Point2D(1000.0, 1000.0))
        val w1 = WallElement(GeometryId("w1"), v0.id, v1.id, 100.0, Segment(v0.position, v1.position))
        val w2 = WallElement(GeometryId("w2"), v2.id, v3.id, 100.0, Segment(v2.position, v3.position))
        val elements = mapOf(
            v0.id to v0, v1.id to v1, v2.id to v2, v3.id to v3,
            w1.id to w1, w2.id to w2
        )

        val error = assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(elements)
        }
        assertTrue(error.message?.contains("Intersección sin resolver") == true)
    }

    @Test
    fun validatePlanRechazaParedesDuplicadasYSolapesColineales() {
        val v0 = VertexElement(GeometryId("v0"), Point2D(0.0, 0.0))
        val v1 = VertexElement(GeometryId("v1"), Point2D(1000.0, 0.0))
        val w1 = WallElement(GeometryId("w1"), v0.id, v1.id, 100.0, Segment(v0.position, v1.position))
        val w2 = WallElement(GeometryId("w2"), v0.id, v1.id, 100.0, Segment(v0.position, v1.position))
        val duplicateMap = mapOf(v0.id to v0, v1.id to v1, w1.id to w1, w2.id to w2)
        val duplicateError = assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(duplicateMap)
        }
        assertTrue(duplicateError.message?.contains("duplicadas") == true)

        val v2 = VertexElement(GeometryId("v2"), Point2D(500.0, 0.0))
        val v3 = VertexElement(GeometryId("v3"), Point2D(1500.0, 0.0))
        val overlapWall = WallElement(
            GeometryId("w3"),
            v2.id,
            v3.id,
            100.0,
            Segment(v2.position, v3.position)
        )
        val overlapMap = mapOf(
            v0.id to v0, v1.id to v1, v2.id to v2, v3.id to v3,
            w1.id to w1, overlapWall.id to overlapWall
        )
        val overlapError = assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(overlapMap)
        }
        assertTrue(overlapError.message?.contains("solapadas") == true)
    }

    @Test
    fun validatePlanRechazaVerticesDuplicadosYExtremoDesconectado() {
        val v0 = VertexElement(GeometryId("v0"), Point2D(0.0, 0.0))
        val v1 = VertexElement(GeometryId("v1"), Point2D(1000.0, 0.0))
        val v0Dup = VertexElement(GeometryId("v0dup"), Point2D(0.5, 0.0))
        val duplicateMap = mapOf(
            v0.id to v0, v1.id to v1, v0Dup.id to v0Dup
        )
        val duplicateError = assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(duplicateMap)
        }
        assertTrue(duplicateError.message?.contains("Vértices duplicados") == true)

        val w1 = WallElement(GeometryId("w1"), v0.id, v1.id, 100.0, Segment(v0.position, v1.position))
        val v2 = VertexElement(GeometryId("v2"), Point2D(500.0, 0.5))
        val v3 = VertexElement(GeometryId("v3"), Point2D(500.0, 1000.0))
        val dangling = WallElement(GeometryId("w2"), v2.id, v3.id, 100.0, Segment(v2.position, v3.position))
        val disconnectedMap = mapOf(
            v0.id to v0, v1.id to v1, v2.id to v2, v3.id to v3,
            w1.id to w1, dangling.id to dangling
        )
        val disconnectedError = assertFailsWith<TransactionException> {
            FloorPlan.validatePlan(disconnectedMap)
        }
        assertTrue(disconnectedError.message?.contains("Extremo desconectado") == true)
    }

    @Test
    fun validatePlanPermiteContinuacionColinealConVerticeCompartido() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 100.0)
        val secondId = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 0.0),
            Point2D(2000.0, 0.0),
            100.0
        )
        assertEquals(2, walls(model).size)
        assertEquals(3, vertices(model).size)
        val second = model.get(secondId) as WallElement
        assertEquals(vertexAt(model, 1000.0, 0.0).id, second.startVertexId)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun poligonoSimpleDetectaAutointerseccion() {
        val simple = listOf(
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            Point2D(1000.0, 1000.0),
            Point2D(0.0, 1000.0)
        )
        val bowtie = listOf(
            Point2D(0.0, 0.0),
            Point2D(1000.0, 1000.0),
            Point2D(1000.0, 0.0),
            Point2D(0.0, 1000.0)
        )
        assertTrue(PlanGeometry.isSimplePolygon(simple))
        assertFalse(PlanGeometry.isSimplePolygon(bowtie))
    }
}
