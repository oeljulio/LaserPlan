package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Pruebas permanentes de las observaciones pendientes de F1:
 * divisiones sucesivas, paredes compartidas por más de dos habitaciones y
 * huecos cortados exactamente en sus límites.
 */
class FloorPlanF1ObservationsTest {

    private fun walls(model: GeometryModel): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun horizontalWallAt(model: GeometryModel, xStart: Double, xEnd: Double): WallElement =
        walls(model).first { wall ->
            kotlin.math.abs(wall.axis.start.y) <= 1e-6 &&
                kotlin.math.abs(wall.axis.end.y) <= 1e-6 &&
                kotlin.math.abs(minOf(wall.axis.start.x, wall.axis.end.x) - xStart) <= 1e-6 &&
                kotlin.math.abs(maxOf(wall.axis.start.x, wall.axis.end.x) - xEnd) <= 1e-6
        }

    @Test
    fun contratoCreateWallBetweenYDetailed() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            100.0
        )
        val detailed = FloorPlan.createWallBetweenDetailed(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, -500.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 500.0)),
            thicknessMm = 150.0
        )
        assertEquals(2, detailed.wallIds.size)
        assertEquals(1, detailed.splitWallIds.size)
        assertTrue(horizontalId in detailed.splitWallIds)
        val first = model.get(detailed.wallIds.first()) as WallElement
        val second = model.get(detailed.wallIds.last()) as WallElement
        assertEquals(Point2D(1000.0, -500.0), first.axis.start)
        assertEquals(Point2D(1000.0, 0.0), first.axis.end)
        assertEquals(Point2D(1000.0, 0.0), second.axis.start)
        assertEquals(Point2D(1000.0, 500.0), second.axis.end)
        assertFalse(model.contains(horizontalId))

        val model2 = GeometryModel()
        val verticalId = FloorPlan.createWallAt(
            model2,
            Point2D(1000.0, -500.0),
            Point2D(1000.0, 500.0),
            100.0
        )
        val firstWallId = FloorPlan.createWallBetween(
            model2,
            WallAnchor.NewPoint(Point2D(0.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            thicknessMm = 200.0
        )
        val returned = model2.get(firstWallId) as WallElement
        assertEquals(Point2D(0.0, 0.0), returned.axis.start)
        assertEquals(Point2D(1000.0, 0.0), returned.axis.end)
        assertFalse(model2.contains(verticalId))
        val horizontalSegments = walls(model2).filter {
            kotlin.math.abs(it.axis.start.y) <= 1e-6 &&
                kotlin.math.abs(it.axis.end.y) <= 1e-6
        }
        assertEquals(2, horizontalSegments.size)
        FloorPlan.validatePlan(model2.snapshot())
    }

    @Test
    fun divisionesSucesivasConservanTopologiaYPosicionFisicaDeHuecos() {
        val model = GeometryModel()
        val horizontalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        val openingDoor = FloorPlan.addOpening(
            model,
            horizontalId,
            OpeningType.DOOR,
            200.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val openingWindow = FloorPlan.addOpening(
            model,
            horizontalId,
            OpeningType.WINDOW,
            1500.0,
            300.0,
            1200.0,
            WallFace.RIGHT,
            frameDepthMm = 1.0
        )
        val openingThird = FloorPlan.addOpening(
            model,
            horizontalId,
            OpeningType.DOOR,
            3100.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val expectedPlacements = listOf(openingDoor, openingWindow, openingThird).associateWith {
            (model.get(it) as WallOpeningElement).placement
        }

        val firstInsertion = FloorPlan.createWallBetweenDetailed(
            model,
            WallAnchor.NewPoint(Point2D(1000.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
            thicknessMm = 200.0
        )
        assertEquals(2, firstInsertion.wallIds.size)
        assertTrue(horizontalId in firstInsertion.splitWallIds)
        assertNotNull(horizontalWallAt(model, 0.0, 1000.0))
        val middleWall = horizontalWallAt(model, 1000.0, 4000.0)

        val secondInsertion = FloorPlan.createWallBetweenDetailed(
            model,
            WallAnchor.NewPoint(Point2D(3000.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(3000.0, 1000.0)),
            thicknessMm = 150.0
        )
        assertEquals(2, secondInsertion.wallIds.size)
        assertTrue(middleWall.id in secondInsertion.splitWallIds)
        val middleShort = horizontalWallAt(model, 1000.0, 3000.0)
        assertNotNull(horizontalWallAt(model, 3000.0, 4000.0))

        // Tercera división directa sobre un tramo ya dividido.
        val directSplit = FloorPlan.splitWall(
            model,
            middleShort.id,
            Point2D(2000.0, 0.0)
        )
        assertNotNull(horizontalWallAt(model, 1000.0, 2000.0))
        assertNotNull(horizontalWallAt(model, 2000.0, 3000.0))
        assertFalse(model.contains(middleShort.id))

        // Los huecos conservan identidad y posición física exacta.
        for ((openingId, placement) in expectedPlacements) {
            val opening = model.get(openingId) as WallOpeningElement
            assertEquals(placement.start.x, opening.placement.start.x, 1e-6)
            assertEquals(placement.start.y, opening.placement.start.y, 1e-6)
            assertEquals(placement.end.x, opening.placement.end.x, 1e-6)
            assertEquals(placement.end.y, opening.placement.end.y, 1e-6)
            assertNotNull(model.getOrNull(opening.wallId))
        }
        val door = model.get(openingDoor) as WallOpeningElement
        assertEquals(horizontalWallAt(model, 0.0, 1000.0).id, door.wallId)
        assertEquals(200.0, door.offsetFromStartMm, 1e-6)

        val window = model.get(openingWindow) as WallOpeningElement
        assertEquals(horizontalWallAt(model, 1000.0, 2000.0).id, window.wallId)
        assertEquals(500.0, window.offsetFromStartMm, 1e-6)

        val third = model.get(openingThird) as WallOpeningElement
        assertEquals(horizontalWallAt(model, 3000.0, 4000.0).id, third.wallId)
        assertEquals(100.0, third.offsetFromStartMm, 1e-6)

        // 4 tramos horizontales + 2+2 tramos verticales = 8 paredes y 9 vértices.
        assertEquals(8, walls(model).size)
        assertEquals(9, model.snapshot().values.count { it is VertexElement })
        assertEquals(1000.0, directSplit.offsetMm, 1e-6)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun paredCompartidaPorTresHabitacionesSeActualizaAlDividir() {
        val model = GeometryModel()
        val sharedWallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            100.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            sharedWallId,
            OpeningType.DOOR,
            100.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )

        // Habitación superior.
        val upperRight = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 0.0),
            Point2D(1000.0, 1000.0),
            100.0
        )
        val upperTop = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 1000.0),
            Point2D(0.0, 1000.0),
            100.0
        )
        val upperLeft = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 1000.0),
            Point2D(0.0, 0.0),
            100.0
        )
        val roomUpper = FloorPlan.createRoom(
            model,
            listOf(sharedWallId, upperRight, upperTop, upperLeft),
            "Superior"
        )

        // Habitación inferior (ciclo independiente que comparte el mismo tabique).
        val lowerRight = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, 0.0),
            Point2D(1000.0, -1000.0),
            100.0
        )
        val lowerBottom = FloorPlan.createWallAt(
            model,
            Point2D(1000.0, -1000.0),
            Point2D(0.0, -1000.0),
            100.0
        )
        val lowerLeft = FloorPlan.createWallAt(
            model,
            Point2D(0.0, -1000.0),
            Point2D(0.0, 0.0),
            100.0
        )
        val roomLower = FloorPlan.createRoom(
            model,
            listOf(sharedWallId, lowerRight, lowerBottom, lowerLeft),
            "Inferior"
        )
        // Tercera habitación que también referencia el mismo tabique compartido.
        val roomLowerAux = FloorPlan.createRoom(
            model,
            listOf(sharedWallId, lowerRight, lowerBottom, lowerLeft),
            "Inferior auxiliar"
        )

        val split = FloorPlan.splitWall(model, sharedWallId, Point2D(500.0, 0.0))
        assertFalse(model.contains(sharedWallId))

        val roomIds = listOf(roomUpper, roomLower, roomLowerAux)
        val splitVertex = Point2D(500.0, 0.0)
        for (roomId in roomIds) {
            val room = model.get(roomId) as RoomElement
            assertTrue(room.wallIds.contains(split.firstWallId))
            assertTrue(room.wallIds.contains(split.secondWallId))
            assertFalse(room.wallIds.contains(sharedWallId))
            assertTrue(room.outline.any { it.distanceTo(splitVertex) <= 1e-6 })
            assertEquals(5, room.wallIds.size)
        }
        for (roomId in roomIds) {
            val room = model.get(roomId) as RoomElement
            assertEquals(split.firstWallId, room.wallIds.first())
            assertEquals(split.secondWallId, room.wallIds[1])
        }
        assertEquals(3, roomIds.size)

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(split.firstWallId, opening.wallId)
        assertEquals(100.0, opening.offsetFromStartMm, 1e-6)
        assertEquals(Point2D(100.0, 0.0), opening.placement.start)
        assertEquals(Point2D(400.0, 0.0), opening.placement.end)

        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun huecosCortadosExactamenteEnSusLimitesSeRepartenSinPerderse() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            100.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )

        // Corte exactamente en el inicio del hueco (offset 100).
        val atStart = FloorPlan.splitWall(model, wallId, Point2D(100.0, 0.0))
        assertEquals(100.0, atStart.offsetMm, 1e-6)
        val firstPart = model.get(atStart.firstWallId) as WallElement
        val secondPart = model.get(atStart.secondWallId) as WallElement
        assertEquals(100.0, firstPart.lengthMm, 1e-6)
        assertEquals(900.0, secondPart.lengthMm, 1e-6)
        val openingAfterStart = model.get(openingId) as WallOpeningElement
        assertEquals(atStart.secondWallId, openingAfterStart.wallId)
        assertEquals(0.0, openingAfterStart.offsetFromStartMm, 1e-6)
        assertEquals(Point2D(100.0, 0.0), openingAfterStart.placement.start)
        assertEquals(Point2D(400.0, 0.0), openingAfterStart.placement.end)

        // Corte exactamente en el fin del hueco (x = 400, offset 300 del tramo).
        val atEnd = FloorPlan.splitWall(model, atStart.secondWallId, Point2D(400.0, 0.0))
        assertEquals(300.0, atEnd.offsetMm, 1e-6)
        val leftPart = model.get(atEnd.firstWallId) as WallElement
        val rightPart = model.get(atEnd.secondWallId) as WallElement
        assertEquals(300.0, leftPart.lengthMm, 1e-6)
        assertEquals(600.0, rightPart.lengthMm, 1e-6)
        val openingAfterEnd = model.get(openingId) as WallOpeningElement
        assertEquals(atEnd.firstWallId, openingAfterEnd.wallId)
        assertEquals(0.0, openingAfterEnd.offsetFromStartMm, 1e-6)
        assertEquals(Point2D(100.0, 0.0), openingAfterEnd.placement.start)
        assertEquals(Point2D(400.0, 0.0), openingAfterEnd.placement.end)

        assertEquals(3, walls(model).size)
        assertEquals(4, model.snapshot().values.count { it is VertexElement })
        FloorPlan.validatePlan(model.snapshot())
    }
}
