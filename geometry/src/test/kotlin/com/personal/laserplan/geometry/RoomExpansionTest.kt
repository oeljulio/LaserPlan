package com.personal.laserplan.geometry

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Regresiones de eliminación de habitaciones y ampliación segura al eliminar
 * explícitamente una pared divisoria.
 */
class RoomExpansionTest {

    private data class TwoRoomsSetup(
        val model: GeometryModel,
        val dividerId: GeometryId,
        val leftRoomId: GeometryId,
        val rightRoomId: GeometryId
    )

    private fun walls(model: GeometryModel): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun wallAt(
        model: GeometryModel,
        ax: Double,
        ay: Double,
        bx: Double,
        by: Double
    ): WallElement = walls(model).first { wall ->
        val s = wall.axis.start
        val e = wall.axis.end
        (s.x == ax && s.y == ay && e.x == bx && e.y == by) ||
            (s.x == bx && s.y == by && e.x == ax && e.y == ay)
    }

    private fun setupTwoRooms(withDividerOpening: Boolean = false): TwoRoomsSetup {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0
        )
        val dividerId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 3000.0)),
            200.0
        )
        if (withDividerOpening) {
            FloorPlan.addOpening(
                model,
                dividerId,
                OpeningType.DOOR,
                1000.0,
                800.0,
                2100.0,
                WallFace.LEFT
            )
        }
        val leftLoop = listOf(
            wallAt(model, 0.0, 0.0, 2000.0, 0.0).id,
            dividerId,
            wallAt(model, 0.0, 3000.0, 2000.0, 3000.0).id,
            wallAt(model, 0.0, 0.0, 0.0, 3000.0).id
        )
        val rightLoop = listOf(
            wallAt(model, 2000.0, 0.0, 4000.0, 0.0).id,
            wallAt(model, 4000.0, 0.0, 4000.0, 3000.0).id,
            wallAt(model, 2000.0, 3000.0, 4000.0, 3000.0).id,
            dividerId
        )
        val left = FloorPlan.createRoom(model, leftLoop, "Izquierda")
        val right = FloorPlan.createRoom(model, rightLoop, "Derecha")
        return TwoRoomsSetup(model, dividerId, left, right)
    }

    @Test
    fun eliminarHabitacionNoBorraParedesNiModificaVecinas() {
        val setup = setupTwoRooms()
        val model = setup.model
        val before = model.snapshot()
        val wallsBefore = before.values.filterIsInstance<WallElement>().toSet()
        val rightBefore = before[setup.rightRoomId] as RoomElement

        FloorPlan.deleteRoom(model, setup.leftRoomId)

        val after = model.snapshot()
        assertNull(after[setup.leftRoomId])
        assertEquals(wallsBefore, after.values.filterIsInstance<WallElement>().toSet())
        assertEquals(rightBefore, after[setup.rightRoomId])
        assertEquals(1, after.values.count { it is RoomElement })
        FloorPlan.validatePlan(after)
    }

    @Test
    fun eliminarParedDivisoriaTrasLiberarHabitacionAmpliaLaVecina() {
        val setup = setupTwoRooms(withDividerOpening = true)
        val model = setup.model
        FloorPlan.deleteRoom(model, setup.leftRoomId)
        val openingId = model.snapshot().values
            .filterIsInstance<WallOpeningElement>()
            .single { it.wallId == setup.dividerId }
            .id
        val rightBefore = model.get(setup.rightRoomId) as RoomElement
        assertEquals(6.0, rightBefore.areaM2(), 1e-9)

        FloorPlan.deleteWall(model, setup.dividerId)

        val rightAfter = model.get(setup.rightRoomId) as RoomElement
        assertNull(model.getOrNull(setup.dividerId))
        assertNull(model.getOrNull(openingId))
        assertEquals(12.0, rightAfter.areaM2(), 1e-9)
        assertEquals(6, rightAfter.wallIds.size)
        assertEquals("Derecha", rightAfter.name)
        assertTrue(PlanGeometry.polygonContains(rightAfter.outline, Point2D(1000.0, 1500.0)))
        assertTrue(PlanGeometry.polygonContains(rightAfter.outline, Point2D(3000.0, 1500.0)))
        assertTrue(rightAfter.wallIds.all { id -> model.getOrNull(id) is WallElement })
        assertTrue(rightAfter.wallIds.contains(wallAt(model, 0.0, 0.0, 2000.0, 0.0).id))
        assertTrue(rightAfter.wallIds.contains(wallAt(model, 2000.0, 0.0, 4000.0, 0.0).id))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedDivisoriaSinHabitacionVecinaLiberadaAmpliaSoloElEspacioLibre() {
        val setup = setupTwoRooms()
        val model = setup.model
        FloorPlan.deleteRoom(model, setup.leftRoomId)
        FloorPlan.deleteWall(model, setup.dividerId)
        val right = model.get(setup.rightRoomId) as RoomElement
        assertEquals(12.0, right.areaM2(), 1e-9)
        assertEquals(6, right.wallIds.size)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedDivisoriaEntreDosHabitacionesSeRechazaAtomicamente() {
        val setup = setupTwoRooms()
        val model = setup.model
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.deleteWall(model, setup.dividerId)
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedExteriorDeHabitacionSeRechazaAtomicamente() {
        val model = GeometryModel()
        val room = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1000.0),
            200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.deleteWall(model, room.wallIds.first())
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun eliminarParedDivisoriaConVecinaSeparadaPorOtraParedConservaLaOtraHabitacion() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(6000.0, 3000.0),
            200.0
        )
        val dividerLeft = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 3000.0)),
            200.0
        )
        val dividerRight = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(4000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(4000.0, 3000.0)),
            200.0
        )
        val leftLoop = listOf(
            wallAt(model, 0.0, 0.0, 2000.0, 0.0).id,
            dividerLeft,
            wallAt(model, 0.0, 3000.0, 2000.0, 3000.0).id,
            wallAt(model, 0.0, 0.0, 0.0, 3000.0).id
        )
        val rightLoop = listOf(
            wallAt(model, 4000.0, 0.0, 6000.0, 0.0).id,
            wallAt(model, 6000.0, 0.0, 6000.0, 3000.0).id,
            wallAt(model, 4000.0, 3000.0, 6000.0, 3000.0).id,
            dividerRight
        )
        val leftId = FloorPlan.createRoom(model, leftLoop, "Izquierda")
        val rightId = FloorPlan.createRoom(model, rightLoop, "Derecha")
        val rightBefore = model.get(rightId) as RoomElement

        FloorPlan.deleteWall(model, dividerLeft)

        val leftAfter = model.get(leftId) as RoomElement
        val rightAfter = model.get(rightId) as RoomElement
        assertEquals(12.0, leftAfter.areaM2(), 1e-9)
        assertEquals(rightBefore, rightAfter)
        assertNotNull(model.getOrNull(dividerRight))
        FloorPlan.validatePlan(model.snapshot())
    }
    @Test
    fun eliminarParedDivisoriaConEspacioAdyacenteOcupadoPorOtraHabitacionSeRechaza() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0
        )
        val divider = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 3000.0)),
            200.0
        )
        val leftLoop = listOf(
            wallAt(model, 0.0, 0.0, 2000.0, 0.0).id,
            divider,
            wallAt(model, 0.0, 3000.0, 2000.0, 3000.0).id,
            wallAt(model, 0.0, 0.0, 0.0, 3000.0).id
        )
        val leftRoom = FloorPlan.createRoom(model, leftLoop, "Izquierda")
        // Habitación independiente dentro del espacio libre al otro lado.
        FloorPlan.createRectangle(
            model,
            Point2D(2800.0, 1000.0),
            Point2D(3600.0, 2000.0),
            100.0,
            createRoom = true,
            roomName = "Interior"
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        assertFailsWith<InvalidGeometryException> {
            FloorPlan.deleteWall(model, divider)
        }
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertNotNull(model.getOrNull(leftRoom))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun ampliacionConParedesDeHabitacionPreviamenteDivididasYContornoInvertido() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0
        )
        val divider = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(2000.0, 0.0)),
            WallAnchor.NewPoint(Point2D(2000.0, 3000.0)),
            200.0
        )
        // Un ramal exterior divide la pared superior derecha antes de crear la
        // habitación; la habitación debe reflejar los tramos divididos.
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(3000.0, 3000.0)),
            WallAnchor.NewPoint(Point2D(3000.0, 4000.0)),
            100.0
        )
        val leftLoop = listOf(
            wallAt(model, 0.0, 0.0, 2000.0, 0.0).id,
            divider,
            wallAt(model, 0.0, 3000.0, 2000.0, 3000.0).id,
            wallAt(model, 0.0, 0.0, 0.0, 3000.0).id
        )
        val rightLoop = listOf(
            wallAt(model, 2000.0, 0.0, 4000.0, 0.0).id,
            wallAt(model, 4000.0, 0.0, 4000.0, 3000.0).id,
            wallAt(model, 3000.0, 3000.0, 4000.0, 3000.0).id,
            wallAt(model, 2000.0, 3000.0, 3000.0, 3000.0).id,
            divider
        )
        val leftRoom = FloorPlan.createRoom(model, leftLoop, "Izquierda")
        // Contorno recorrido en sentido contrario para cubrir orientación CW.
        val rightRoom = FloorPlan.createRoom(
            model,
            rightLoop.reversed(),
            "Derecha"
        )
        FloorPlan.deleteRoom(model, leftRoom)

        FloorPlan.deleteWall(model, divider)

        val rightAfter = model.get(rightRoom) as RoomElement
        assertEquals(12.0, rightAfter.areaM2(), 1e-9)
        assertEquals(7, rightAfter.wallIds.size)
        assertTrue(rightAfter.outline.contains(Point2D(3000.0, 3000.0)))
        FloorPlan.validatePlan(model.snapshot())
    }

}
