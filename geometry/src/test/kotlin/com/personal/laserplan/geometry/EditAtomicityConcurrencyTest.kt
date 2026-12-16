package com.personal.laserplan.geometry

import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Pruebas de atomicidad, rollback y concurrencia de las nuevas operaciones de
 * reutilización de paredes y ampliación de habitaciones.
 */
class EditAtomicityConcurrencyTest {

    @Test
    fun lectoresConcurrentesNoVenEstadoParcialEnReutilizacionFallida() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 0.0),
            200.0
        )
        FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            500.0,
            1500.0,
            2100.0,
            WallFace.LEFT
        )
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        val started = CountDownLatch(3)
        val stop = AtomicBoolean(false)
        val observed = AtomicInteger(0)

        val readers = List(2) {
            Thread {
                started.countDown()
                try {
                    while (!stop.get()) {
                        val snap = model.snapshot()
                        FloorPlan.validatePlan(snap)
                        if (snap != before) {
                            throw AssertionError("Estado parcial observado durante rollback")
                        }
                        observed.incrementAndGet()
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                }
            }
        }
        readers.forEach { it.start() }
        started.countDown()
        assertTrue(started.await(5, TimeUnit.SECONDS))
        val spinDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (observed.get() == 0 && System.nanoTime() < spinDeadline) Thread.yield()
        assertTrue(observed.get() > 0)

        repeat(50) {
            assertFailsWith<InvalidGeometryException> {
                FloorPlan.createRectangle(
                    model,
                    Point2D(1000.0, 0.0),
                    Point2D(2000.0, 1000.0),
                    200.0
                )
            }
        }
        stop.set(true)
        readers.forEach { it.join(5000) }
        assertTrue(errors.isEmpty(), "Errores de lectores concurrentes: $errors")
        assertTrue(observed.get() > 0)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
    }

    @Test
    fun lectoresConcurrentesSoloVenAntesODespuesEnAmpliacionAtomica() {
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
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        fun wallAt(ax: Double, ay: Double, bx: Double, by: Double): WallElement =
            walls.first { wall ->
                val s = wall.axis.start
                val e = wall.axis.end
                (s.x == ax && s.y == ay && e.x == bx && e.y == by) ||
                    (s.x == bx && s.y == by && e.x == ax && e.y == ay)
            }
        val leftId = FloorPlan.createRoom(
            model,
            listOf(
                wallAt(0.0, 0.0, 2000.0, 0.0).id,
                dividerId,
                wallAt(0.0, 3000.0, 2000.0, 3000.0).id,
                wallAt(0.0, 0.0, 0.0, 3000.0).id
            ),
            "Izquierda"
        )
        val rightId = FloorPlan.createRoom(
            model,
            listOf(
                wallAt(2000.0, 0.0, 4000.0, 0.0).id,
                wallAt(4000.0, 0.0, 4000.0, 3000.0).id,
                wallAt(2000.0, 3000.0, 4000.0, 3000.0).id,
                dividerId
            ),
            "Derecha"
        )
        FloorPlan.deleteRoom(model, leftId)
        val before = model.snapshot()
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())
        val started = CountDownLatch(3)
        val stop = AtomicBoolean(false)
        val observed = AtomicInteger(0)
        val readers = List(2) {
            Thread {
                started.countDown()
                try {
                    while (!stop.get()) {
                        val snap = model.snapshot()
                        FloorPlan.validatePlan(snap)
                        val room = snap[rightId] as? RoomElement
                        val area = room?.areaM2() ?: 0.0
                        if (kotlin.math.abs(area - 6.0) > 1e-9 &&
                            kotlin.math.abs(area - 12.0) > 1e-9
                        ) {
                            throw AssertionError("Área intermedia observada: $area")
                        }
                        observed.incrementAndGet()
                    }
                } catch (t: Throwable) {
                    errors.add(t)
                }
            }
        }
        readers.forEach { it.start() }
        started.countDown()
        assertTrue(started.await(5, TimeUnit.SECONDS))
        val spinDeadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5)
        while (observed.get() == 0 && System.nanoTime() < spinDeadline) Thread.yield()
        assertTrue(observed.get() > 0)

        FloorPlan.deleteWall(model, dividerId)
        stop.set(true)
        readers.forEach { it.join(5000) }
        assertTrue(errors.isEmpty(), "Errores de lectores concurrentes: $errors")
        assertTrue(observed.get() > 0)
        assertNull(model.getOrNull(dividerId))
        assertEquals(12.0, (model.get(rightId) as RoomElement).areaM2(), 1e-9)
        assertTrue(before != model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }
    @Test
    fun creacionConcurrenteDeHabitacionEnLaMismaCaraSoloConfirmaUna() {
        val model = GeometryModel()
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0
        )
        val start = CountDownLatch(2)
        val successes = Collections.synchronizedList(mutableListOf<GeometryId>())
        val failures = Collections.synchronizedList(mutableListOf<Throwable>())
        val threads = List(2) {
            Thread {
                try {
                    start.countDown()
                    assertTrue(start.await(5, TimeUnit.SECONDS))
                    successes.add(
                        FloorPlan.createRoomFromPoint(model, Point2D(2000.0, 1500.0))
                    )
                } catch (t: Throwable) {
                    failures.add(t)
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join(5000) }

        assertEquals(1, successes.size)
        assertEquals(1, failures.size)
        assertEquals(
            1,
            model.snapshot().values.count { it is RoomElement }
        )
        FloorPlan.validatePlan(model.snapshot())
    }

}
