package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Regresiones de reutilización de paredes al dibujar rectángulos interiores o
 * exteriores que comparten tramos parciales o completos de paredes existentes.
 */
class RectangleWallReuseTest {

    private fun walls(model: GeometryModel): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun vertices(model: GeometryModel): List<VertexElement> =
        model.snapshot().values.filterIsInstance<VertexElement>()

    private fun wallBetween(
        model: GeometryModel,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double
    ): WallElement? = walls(model).firstOrNull { wall ->
        val s = wall.axis.start
        val e = wall.axis.end
        (s.x == ax && s.y == ay && e.x == bx && e.y == by) ||
            (s.x == bx && s.y == by && e.x == ax && e.y == ay)
    }

    @Test
    fun rectanguloAdyacenteComparteParedCompletaSinDuplicar() {
        val model = GeometryModel()
        val first = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "A"
        )
        val shared = wallBetween(model, 2000.0, 0.0, 2000.0, 1000.0)
        assertNotNull(shared)
        val sharedId = shared.id

        val second = FloorPlan.createRectangle(
            model,
            Point2D(2000.0, 0.0),
            Point2D(4000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "B"
        )

        assertTrue(sharedId in second.wallIds)
        assertEquals(4, second.wallIds.size)
        assertEquals(7, walls(model).size)
        assertEquals(6, vertices(model).size)
        assertEquals(first.wallIds.size, walls(model).count {
            it.id in first.wallIds || it.id == sharedId
        })
        val roomA = model.get(first.roomId!!) as RoomElement
        val roomB = model.get(second.roomId!!) as RoomElement
        assertEquals(2.0, roomA.areaM2(), 1e-9)
        assertEquals(2.0, roomB.areaM2(), 1e-9)
        assertEquals(second.wallIds, roomB.wallIds)
        assertTrue(roomA.wallIds.contains(sharedId))
        assertEquals(1, walls(model).count {
            it.axis.start.distanceTo(Point2D(2000.0, 0.0)) == 0.0 &&
                it.axis.end.distanceTo(Point2D(2000.0, 1000.0)) == 0.0 ||
                it.axis.start.distanceTo(Point2D(2000.0, 1000.0)) == 0.0 &&
                it.axis.end.distanceTo(Point2D(2000.0, 0.0)) == 0.0
        })
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloInteriorComparteTramoParcialYActualizaHabitacionExistente() {
        val model = GeometryModel()
        val outer = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0,
            createRoom = true,
            roomName = "Exterior"
        )
        val bottomBefore = wallBetween(model, 0.0, 0.0, 4000.0, 0.0)!!

        val inner = FloorPlan.createRectangle(
            model,
            Point2D(1000.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "Interior"
        )

        val sharedSegment = wallBetween(model, 1000.0, 0.0, 2000.0, 0.0)
        assertNotNull(sharedSegment)
        assertTrue(sharedSegment.id in inner.wallIds)
        assertNull(model.getOrNull(bottomBefore.id))
        assertNotNull(wallBetween(model, 0.0, 0.0, 1000.0, 0.0))
        assertNotNull(wallBetween(model, 2000.0, 0.0, 4000.0, 0.0))
        assertEquals(9, walls(model).size)
        assertEquals(8, vertices(model).size)

        val outerAfter = model.get(outer.roomId!!) as RoomElement
        val innerAfter = model.get(inner.roomId!!) as RoomElement
        assertEquals(12.0, outerAfter.areaM2(), 1e-9)
        assertEquals(1.0, innerAfter.areaM2(), 1e-9)
        assertEquals(6, outerAfter.wallIds.size)
        assertEquals(4, innerAfter.wallIds.size)
        assertTrue(outerAfter.wallIds.contains(sharedSegment.id))
        assertEquals(inner.wallIds, innerAfter.wallIds)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloExteriorComparteTramoYConservaParedExistente() {
        val model = GeometryModel()
        val existingId = FloorPlan.createWallAt(
            model,
            Point2D(500.0, 0.0),
            Point2D(1500.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            existingId,
            OpeningType.WINDOW,
            200.0,
            400.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val before = model.snapshot()

        val result = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )

        assertNotNull(model.getOrNull(existingId))
        assertTrue(existingId in result.wallIds)
        assertEquals(6, walls(model).size)
        assertEquals(6, result.wallIds.size)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(existingId, opening.wallId)
        assertEquals(200.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(Point2D(700.0, 0.0), opening.placement.start)
        assertEquals(Point2D(1100.0, 0.0), opening.placement.end)
        assertNotNull(wallBetween(model, 0.0, 0.0, 500.0, 0.0))
        assertNotNull(wallBetween(model, 1500.0, 0.0, 2000.0, 0.0))
        assertTrue(before != model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloQueComparteParedCompletaConVariasParedesExistentes() {
        val model = GeometryModel()
        val first = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "A"
        )
        val second = FloorPlan.createRectangle(
            model,
            Point2D(1000.0, 0.0),
            Point2D(3000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "B"
        )

        val sharedBottom = wallBetween(model, 1000.0, 0.0, 2000.0, 0.0)!!
        val sharedTop = wallBetween(model, 1000.0, 1000.0, 2000.0, 1000.0)!!
        assertTrue(sharedBottom.id in second.wallIds)
        assertTrue(sharedTop.id in second.wallIds)
        assertTrue(sharedBottom.id in second.wallIds)
        assertNotNull(wallBetween(model, 2000.0, 0.0, 3000.0, 0.0))
        assertNotNull(wallBetween(model, 2000.0, 1000.0, 3000.0, 1000.0))
        assertNotNull(wallBetween(model, 1000.0, 0.0, 1000.0, 1000.0))
        assertNotNull(wallBetween(model, 3000.0, 0.0, 3000.0, 1000.0))

        val roomA = model.get(first.roomId!!) as RoomElement
        val roomB = model.get(second.roomId!!) as RoomElement
        assertEquals(2.0, roomA.areaM2(), 1e-9)
        assertEquals(2.0, roomB.areaM2(), 1e-9)
        assertTrue(roomA.wallIds.containsAll(listOf(sharedBottom.id, sharedTop.id)))
        assertEquals(second.wallIds, roomB.wallIds)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloQueDivideParedConHuecoFueraDelCorteConservaHueco() {
        val model = GeometryModel()
        val existingId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            existingId,
            OpeningType.DOOR,
            2200.0,
            400.0,
            2100.0,
            WallFace.RIGHT
        )
        val originalOpening = model.get(openingId) as WallOpeningElement

        val result = FloorPlan.createRectangle(
            model,
            Point2D(1000.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(originalOpening.placement, opening.placement)
        assertEquals(200.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(400.0, opening.widthMm, 1e-9)
        assertEquals(WallFace.RIGHT, opening.referenceFace)
        val owner = model.get(opening.wallId) as WallElement
        assertEquals(2000.0, owner.lengthMm, 1e-9)
        assertTrue(owner.id in walls(model).map { it.id })
        assertNotNull(wallBetween(model, 0.0, 0.0, 1000.0, 0.0))
        assertNotNull(wallBetween(model, 1000.0, 0.0, 2000.0, 0.0))
        assertEquals(6, walls(model).size)
        assertEquals(4, result.wallIds.size)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloQueAtraviesaHuecoSeRechazaAtomicamente() {
        val model = GeometryModel()
        val existingId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        FloorPlan.addOpening(
            model,
            existingId,
            OpeningType.DOOR,
            500.0,
            1500.0,
            2100.0,
            WallFace.LEFT
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRectangle(
                model,
                Point2D(1000.0, 0.0),
                Point2D(2000.0, 1000.0),
                200.0
            )
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloConEspesorIncompatibleSeRechazaAtomicamente() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRectangle(
                model,
                Point2D(2000.0, 0.0),
                Point2D(3000.0, 1000.0),
                100.0
            )
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloDuplicadoSeSigueRechazandoSinCambios() {
        val model = GeometryModel()
        val first = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.createRectangle(
                model,
                Point2D(0.0, 0.0),
                Point2D(2000.0, 1000.0),
                200.0
            )
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertEquals(4, first.wallIds.size)
        assertEquals(4, walls(model).size)
        FloorPlan.validatePlan(model.snapshot())
    }
    @Test
    fun rectanguloQueDivideLaMismaParedEnDosPuntosConservaHuecoYResultadoAtomico() {
        val model = GeometryModel()
        val originalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            originalId,
            OpeningType.WINDOW,
            1200.0,
            400.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )

        val result = FloorPlan.createRectangle(
            model,
            Point2D(1000.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )

        assertNull(model.getOrNull(originalId))
        assertNotNull(wallBetween(model, 0.0, 0.0, 1000.0, 0.0))
        val reused = wallBetween(model, 1000.0, 0.0, 2000.0, 0.0)
        assertNotNull(reused)
        assertNotNull(wallBetween(model, 2000.0, 0.0, 4000.0, 0.0))
        assertTrue(reused.id in result.wallIds)
        assertEquals(6, walls(model).size)
        assertEquals(4, result.wallIds.size)

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(reused.id, opening.wallId)
        assertEquals(200.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(400.0, opening.widthMm, 1e-9)
        assertEquals(Point2D(1200.0, 0.0), opening.placement.start)
        assertEquals(Point2D(1600.0, 0.0), opening.placement.end)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun rectanguloQueDivideLaMismaParedConHuecoExactamenteEntreCortes() {
        val model = GeometryModel()
        val originalId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            originalId,
            OpeningType.DOOR,
            1000.0,
            1000.0,
            2100.0,
            WallFace.RIGHT
        )

        val result = FloorPlan.createRectangle(
            model,
            Point2D(1000.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0
        )

        assertNull(model.getOrNull(originalId))
        val reused = wallBetween(model, 1000.0, 0.0, 2000.0, 0.0)
        assertNotNull(reused)
        assertTrue(reused.id in result.wallIds)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(reused.id, opening.wallId)
        assertEquals(0.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(1000.0, opening.widthMm, 1e-9)
        assertEquals(Point2D(1000.0, 0.0), opening.placement.start)
        assertEquals(Point2D(2000.0, 0.0), opening.placement.end)
        assertEquals(6, walls(model).size)
        FloorPlan.validatePlan(model.snapshot())
    }

}
