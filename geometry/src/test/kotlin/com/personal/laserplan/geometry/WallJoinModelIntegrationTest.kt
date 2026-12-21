package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.jts.OverlayBoundaryRing
import com.personal.laserplan.geometry.jts.OverlayResult
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Integración del motor RAW_UNION con el modelo real: habitaciones, huecos,
 * alturas, paredes compartidas, divisiones, moveVertex, caché y rendimiento.
 */
class WallJoinModelIntegrationTest {

    private fun setHeights(model: GeometryModel, heights: Map<GeometryId, Double>) {
        if (heights.isEmpty()) return
        val snapshot = model.snapshot()
        val tx = model.beginTransaction()
        for ((id, height) in heights) {
            val wall = snapshot[id] as WallElement
            tx.applyChange(wall.copy(heightMm = height))
        }
        tx.validateAll(emptyList(), listOf({ elements -> FloorPlan.validatePlan(elements) }))
        tx.commit(model)
    }

    private fun success(
        snapshot: Map<GeometryId, GeometryElement>,
        options: WallJoinOptions = WallJoinOptions()
    ): WallJoinGeometry {
        val result = WallJoinResolver.resolve(snapshot, options)
        assertTrue(result is WallJoinResult.Success, "Se esperaba Success: $result")
        return (result as WallJoinResult.Success).geometry
    }

    private fun assertOpeningUnchanged(
        before: WallOpeningElement,
        after: WallOpeningElement
    ) {
        assertEquals(before.id, after.id)
        assertEquals(before.wallId, after.wallId)
        assertEquals(before.type, after.type)
        assertEquals(before.offsetFromStartMm, after.offsetFromStartMm, 1e-9)
        assertEquals(before.widthMm, after.widthMm, 1e-9)
        assertEquals(before.heightMm, after.heightMm, 1e-9)
        assertEquals(before.referenceFace, after.referenceFace)
        assertEquals(before.placement.start, after.placement.start)
        assertEquals(before.placement.end, after.placement.end)
    }

    private fun assertGeometryConsistency(
        snapshot: Map<GeometryId, GeometryElement>,
        geometry: WallJoinGeometry
    ) {
        val visibleWalls = snapshot.values.filterIsInstance<WallElement>().filter { it.visible }
        assertEquals(visibleWalls.size, geometry.outlines.size)
        assertEquals(visibleWalls.map { it.id }.toSet(), geometry.outlines.map { it.wallId }.toSet())
        assertEquals(geometry.unionAreaMm2!!, geometry.totalAreaMm2, 1e-2)
        assertFalse(geometry.isFallback)
        assertTrue(geometry.boundaryLoops.isNotEmpty())
        for (loop in geometry.boundaryLoops) {
            assertTrue(loop.wallIds.isNotEmpty())
            assertTrue(loop.wallIds.all { id -> geometry.outlineFor(id) != null })
        }
    }

    private fun scenarioAdjacentRooms(): Pair<GeometryModel, Map<String, GeometryId>> {
        val m = GeometryModel()
        val p00 = Point2D(0.0, 0.0)
        val p10 = Point2D(3000.0, 0.0)
        val p20 = Point2D(6000.0, 0.0)
        val p01 = Point2D(0.0, 4000.0)
        val p11 = Point2D(3000.0, 4000.0)
        val p21 = Point2D(6000.0, 4000.0)
        val bottomLeft = FloorPlan.createWallAt(m, p00, p10, 240.0)
        val bottomRight = FloorPlan.createWallAt(m, p10, p20, 240.0)
        val right = FloorPlan.createWallAt(m, p20, p21, 240.0)
        val topRight = FloorPlan.createWallAt(m, p21, p11, 240.0)
        val topLeft = FloorPlan.createWallAt(m, p11, p01, 240.0)
        val left = FloorPlan.createWallAt(m, p01, p00, 240.0)
        val partition = FloorPlan.createWallAt(m, p10, p11, 120.0)
        val roomLeft = FloorPlan.createRoom(m, listOf(bottomLeft, partition, topLeft, left), "Sala izquierda")
        val roomRight = FloorPlan.createRoom(m, listOf(bottomRight, right, topRight, partition), "Sala derecha")
        val normalDoor = FloorPlan.addOpening(m, partition, OpeningType.DOOR, 1000.0, 900.0, 2100.0, WallFace.RIGHT)
        val nearWindow = FloorPlan.addOpening(m, partition, OpeningType.WINDOW, 20.0, 300.0, 1200.0, WallFace.LEFT, frameDepthMm = 1.0)
        val wallWindow = FloorPlan.addOpening(m, bottomLeft, OpeningType.WINDOW, 200.0, 800.0, 1200.0, WallFace.LEFT, frameDepthMm = 1.0)
        setHeights(m, mapOf(
            bottomLeft to 2800.0, bottomRight to 2800.0, right to 2800.0,
            topRight to 2800.0, topLeft to 2800.0, left to 2800.0, partition to 2400.0
        ))
        FloorPlan.validatePlan(m.snapshot())
        return m to mapOf(
            "partition" to partition,
            "roomLeft" to roomLeft,
            "roomRight" to roomRight,
            "normalDoor" to normalDoor,
            "nearWindow" to nearWindow,
            "wallWindow" to wallWindow
        )
    }

    @Test
    fun habitacionesContiguasConservanRelacionesYSinMutarModelo() {
        val (model, ids) = scenarioAdjacentRooms()
        val before = model.snapshot()
        val geometry = success(before)
        val after = model.snapshot()
        assertEquals(before, after, "El cálculo de unión no debe mutar el modelo")
        FloorPlan.validatePlan(after)
        assertGeometryConsistency(before, geometry)

        assertEquals(2, geometry.roomRelations.size)
        assertEquals(2, geometry.boundaryLoops.count { it.isHole })
        val partitionId = ids.getValue("partition")
        assertEquals(2, geometry.roomsForWall(partitionId).size)
        assertEquals(
            listOf(ids.getValue("roomLeft"), ids.getValue("roomRight")).toSet(),
            geometry.roomsForWall(partitionId).toSet()
        )
        for (relation in geometry.roomRelations) {
            val room = after[relation.roomId] as RoomElement
            assertEquals(room.wallIds, relation.wallIds)
            assertEquals(4, relation.wallIds.size)
        }

        // Hueco normal: sin diagnóstico. Hueco junto a unión: diagnosticado, no alterado.
        val diagnostics = geometry.diagnostics.filter { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN }
        assertEquals(1, diagnostics.size)
        val near = diagnostics.single()
        assertEquals(ids.getValue("nearWindow"), near.openingId)
        assertEquals(partitionId, near.wallId)
        assertTrue(near.coverageFraction != null && near.coverageFraction!! < 0.95)
        assertEquals(setOf(ids.getValue("nearWindow"), partitionId), near.elementIds.toSet())
        assertTrue(geometry.diagnostics.none { it.openingId == ids.getValue("normalDoor") })
        assertTrue(geometry.diagnostics.none { it.openingId == ids.getValue("wallWindow") })

        // Placement, offset, dimensiones, cara, tipo y wallId intactos.
        val nearOpening = after[ids.getValue("nearWindow")] as WallOpeningElement
        assertOpeningUnchanged(
            before.getValue(ids.getValue("nearWindow")) as WallOpeningElement,
            nearOpening
        )
        assertOpeningUnchanged(
            before.getValue(ids.getValue("normalDoor")) as WallOpeningElement,
            after.getValue(ids.getValue("normalDoor")) as WallOpeningElement
        )
        val partition = after[partitionId] as WallElement
        val expectedSpan = PlanGeometry.openingSpan(partition, nearOpening)
        assertEquals(expectedSpan.start, nearOpening.placement.start)
        assertEquals(expectedSpan.end, nearOpening.placement.end)
    }

    private fun scenarioThreeRooms(): Pair<GeometryModel, Map<String, GeometryId>> {
        val m = GeometryModel()
        val xs = listOf(0.0, 3000.0, 6000.0, 9000.0)
        val y0 = 0.0
        val y1 = 3000.0
        fun v(i: Int, y: Double) = Point2D(xs[i], y)
        val b = (0..2).map { i -> FloorPlan.createWallAt(m, v(i, y0), v(i + 1, y0), 200.0) }
        val t = (0..2).map { i -> FloorPlan.createWallAt(m, v(i + 1, y1), v(i, y1), 200.0) }
        val left = FloorPlan.createWallAt(m, v(0, y1), v(0, y0), 200.0)
        val right = FloorPlan.createWallAt(m, v(3, y0), v(3, y1), 200.0)
        val part1 = FloorPlan.createWallAt(m, v(1, y0), v(1, y1), 150.0)
        val part2 = FloorPlan.createWallAt(m, v(2, y0), v(2, y1), 100.0)
        val r1 = FloorPlan.createRoom(m, listOf(b[0], part1, t[0], left), "Izquierda")
        val r2 = FloorPlan.createRoom(m, listOf(b[1], part2, t[1], part1), "Central")
        val r3 = FloorPlan.createRoom(m, listOf(b[2], right, t[2], part2), "Derecha")
        val near = FloorPlan.addOpening(m, part1, OpeningType.WINDOW, 50.0, 500.0, 1200.0, WallFace.LEFT, frameDepthMm = 1.0)
        val door = FloorPlan.addOpening(m, part1, OpeningType.DOOR, 1000.0, 900.0, 2100.0, WallFace.LEFT)
        setHeights(m, mapOf(
            b[0] to 2800.0, b[1] to 2800.0, b[2] to 2800.0,
            t[0] to 2800.0, t[1] to 2800.0, t[2] to 2800.0,
            left to 2800.0, right to 2800.0, part1 to 2500.0, part2 to 2700.0
        ))
        FloorPlan.validatePlan(m.snapshot())
        return m to mapOf(
            "part1" to part1, "part2" to part2,
            "r1" to r1, "r2" to r2, "r3" to r3,
            "near" to near, "door" to door
        )
    }

    @Test
    fun tresHabitacionesEnFilaConservanParedesCompartidas() {
        val (model, ids) = scenarioThreeRooms()
        val before = model.snapshot()
        val geometry = success(before)
        assertEquals(before, model.snapshot())
        assertGeometryConsistency(before, geometry)
        assertEquals(3, geometry.roomRelations.size)
        assertEquals(3, geometry.boundaryLoops.count { it.isHole })

        val part1 = ids.getValue("part1")
        val part2 = ids.getValue("part2")
        assertEquals(2, geometry.roomsForWall(part1).size)
        assertEquals(2, geometry.roomsForWall(part2).size)
        assertEquals(
            setOf(ids.getValue("r1"), ids.getValue("r2")),
            geometry.roomsForWall(part1).toSet()
        )
        assertEquals(
            setOf(ids.getValue("r2"), ids.getValue("r3")),
            geometry.roomsForWall(part2).toSet()
        )
        val nearDiag = geometry.diagnostics.single { it.openingId == ids.getValue("near") }
        assertEquals(WallJoinDiagnosticCode.OPENING_NEAR_JOIN, nearDiag.code)
        assertTrue(nearDiag.coverageFraction!! in 0.85..0.95)
        assertTrue(geometry.diagnostics.none { it.openingId == ids.getValue("door") })
        for (openingId in listOf(ids.getValue("near"), ids.getValue("door"))) {
            assertOpeningUnchanged(
                before.getValue(openingId) as WallOpeningElement,
                model.snapshot().getValue(openingId) as WallOpeningElement
            )
        }
    }

    @Test
    fun cuatroHabitacionesConCruzCentralYHuecos() {
        val m = GeometryModel()
        val xs = listOf(0.0, 3000.0, 6000.0)
        val ys = listOf(0.0, 3000.0, 6000.0)
        val h = Array(3) { r -> Array(2) { c ->
            val t = if (r == 1) 160.0 else 240.0
            FloorPlan.createWallAt(m, Point2D(xs[c], ys[r]), Point2D(xs[c + 1], ys[r]), t)
        } }
        val v = Array(2) { r -> Array(3) { c ->
            val t = if (c == 1) 120.0 else 240.0
            FloorPlan.createWallAt(m, Point2D(xs[c], ys[r]), Point2D(xs[c], ys[r + 1]), t)
        } }
        val rooms = listOf(
            FloorPlan.createRoom(m, listOf(h[0][0], v[0][1], h[1][0], v[0][0]), "SO"),
            FloorPlan.createRoom(m, listOf(h[0][1], v[0][2], h[1][1], v[0][1]), "SE"),
            FloorPlan.createRoom(m, listOf(h[1][0], v[1][1], h[2][0], v[1][0]), "NO"),
            FloorPlan.createRoom(m, listOf(h[1][1], v[1][2], h[2][1], v[1][1]), "NE")
        )
        val near = FloorPlan.addOpening(m, v[1][1], OpeningType.WINDOW, 20.0, 500.0, 1200.0, WallFace.RIGHT, frameDepthMm = 1.0)
        val normalDoor = FloorPlan.addOpening(m, h[1][0], OpeningType.DOOR, 1000.0, 900.0, 2100.0, WallFace.LEFT)
        val heights = HashMap<GeometryId, Double>()
        for (r in 0 until 3) for (c in 0 until 2) heights[h[r][c]] = if (r == 1) 2600.0 else 3000.0
        for (r in 0 until 2) for (c in 0 until 3) heights[v[r][c]] = if (c == 1) 2500.0 else 3000.0
        setHeights(m, heights)
        FloorPlan.validatePlan(m.snapshot())

        val before = m.snapshot()
        val geometry = success(before)
        assertEquals(before, m.snapshot())
        assertGeometryConsistency(before, geometry)
        assertEquals(4, geometry.roomRelations.size)
        assertEquals(4, geometry.boundaryLoops.count { it.isHole })
        val sharedWalls = geometry.roomRelations.flatMap { it.wallIds }.groupingBy { it }.eachCount().filterValues { it == 2 }
        assertEquals(4, sharedWalls.size)
        assertTrue(geometry.roomsForWall(v[1][1]).size == 2)
        val nearDiag = geometry.diagnostics.single { it.openingId == near }
        assertEquals(WallJoinDiagnosticCode.OPENING_NEAR_JOIN, nearDiag.code)
        assertTrue(nearDiag.coverageFraction!! < 0.95)
        assertTrue(geometry.diagnostics.none { it.openingId == normalDoor })
        assertEquals(4, (before.values.filterIsInstance<RoomElement>()).map { it.id }.toSet().size)
        assertEquals(4, rooms.toSet().size)
        for (openingId in listOf(near, normalDoor)) {
            assertOpeningUnchanged(
                before.getValue(openingId) as WallOpeningElement,
                m.snapshot().getValue(openingId) as WallOpeningElement
            )
        }
    }

    @Test
    fun habitacionNoRectangularConservaContornoYGeometria() {
        val m = GeometryModel()
        val A = Point2D(0.0, 0.0)
        val B = Point2D(6000.0, 0.0)
        val C = Point2D(6000.0, 3000.0)
        val D = Point2D(3000.0, 3000.0)
        val E = Point2D(3000.0, 5000.0)
        val F = Point2D(0.0, 5000.0)
        val wAB = FloorPlan.createWallAt(m, A, B, 200.0)
        val wBC = FloorPlan.createWallAt(m, B, C, 200.0)
        val wCD = FloorPlan.createWallAt(m, C, D, 150.0)
        val wDE = FloorPlan.createWallAt(m, D, E, 150.0)
        val wEF = FloorPlan.createWallAt(m, E, F, 200.0)
        val wFA = FloorPlan.createWallAt(m, F, A, 200.0)
        val roomId = FloorPlan.createRoom(m, listOf(wAB, wBC, wCD, wDE, wEF, wFA), "Salón en L")
        val near = FloorPlan.addOpening(m, wDE, OpeningType.WINDOW, 20.0, 300.0, 1200.0, WallFace.RIGHT, frameDepthMm = 1.0)
        val normal = FloorPlan.addOpening(m, wAB, OpeningType.DOOR, 500.0, 900.0, 2100.0, WallFace.LEFT)
        setHeights(m, mapOf(
            wAB to 2800.0, wBC to 2800.0, wCD to 2600.0,
            wDE to 2600.0, wEF to 2800.0, wFA to 2800.0
        ))
        FloorPlan.validatePlan(m.snapshot())
        val before = m.snapshot()
        val roomBefore = before[roomId] as RoomElement
        val geometry = success(before)
        assertEquals(before, m.snapshot())
        assertGeometryConsistency(before, geometry)
        assertEquals(1, geometry.roomRelations.size)
        val relation = geometry.roomRelations.single()
        assertEquals(roomId, relation.roomId)
        assertEquals(roomBefore.wallIds, relation.wallIds)
        assertEquals(6, relation.wallIds.size)
        val roomAfter = m.snapshot()[roomId] as RoomElement
        assertEquals(roomBefore.outline, roomAfter.outline)
        assertEquals(roomBefore.areaMm2(), roomAfter.areaMm2(), 1e-6)
        assertEquals(roomBefore.perimeterMm(), roomAfter.perimeterMm(), 1e-6)
        assertEquals(2, geometry.boundaryLoops.size)
        assertEquals(1, geometry.boundaryLoops.count { it.isHole })
        val nearDiag = geometry.diagnostics.single { it.openingId == near }
        assertEquals(WallJoinDiagnosticCode.OPENING_NEAR_JOIN, nearDiag.code)
        assertTrue(nearDiag.coverageFraction!! < 0.99)
        assertTrue(geometry.diagnostics.none { it.openingId == normal })
        for (openingId in listOf(near, normal)) {
            assertOpeningUnchanged(
                before.getValue(openingId) as WallOpeningElement,
                m.snapshot().getValue(openingId) as WallOpeningElement
            )
        }
    }

    @Test
    fun unionYConservaAlturasYDiagnosticaHuecoCercano() {
        val m = GeometryModel()
        fun polar(len: Double, deg: Double): Point2D {
            val r = Math.toRadians(deg)
            return Point2D(len * cos(r), len * sin(r))
        }
        val c = Point2D(0.0, 0.0)
        val w0 = FloorPlan.createWallAt(m, c, polar(1500.0, 0.0), 200.0)
        val w1 = FloorPlan.createWallAt(m, c, polar(1500.0, 120.0), 200.0)
        val w2 = FloorPlan.createWallAt(m, c, polar(1500.0, 240.0), 200.0)
        FloorPlan.addOpening(m, w0, OpeningType.DOOR, 500.0, 800.0, 2100.0, WallFace.LEFT)
        // En un empate geométrico total el orden de propietarios lo fija el ID;
        // el hueco cercano se coloca en la última pared de ese orden para que
        // su huella sea recortada de forma determinista por las otras dos.
        val lastPriorityWall = m.snapshot().values
            .filterIsInstance<WallElement>()
            .filter { it.id != w0 }
            .sortedWith(compareBy({ -it.thicknessMm }, { -it.lengthMm }, { it.id.value }))
            .last()
        val near = FloorPlan.addOpening(m, lastPriorityWall.id, OpeningType.WINDOW, 20.0, 500.0, 1200.0, WallFace.LEFT, frameDepthMm = 1.0)
        setHeights(m, mapOf(w0 to 2800.0, w1 to 3200.0, w2 to 2400.0))
        FloorPlan.validatePlan(m.snapshot())
        val before = m.snapshot()
        val heightsBefore = before.values.filterIsInstance<WallElement>().associate { it.id to it.heightMm }
        val geometry = success(before)
        assertEquals(before, m.snapshot())
        assertGeometryConsistency(before, geometry)
        assertEquals(882_679.507, geometry.unionAreaMm2!!, 0.5)
        assertEquals(3, geometry.outlines.size)
        assertEquals(1, geometry.boundaryLoops.size)
        assertEquals(heightsBefore, m.snapshot().values.filterIsInstance<WallElement>().associate { it.id to it.heightMm })
        val nearDiag = geometry.diagnostics.single { it.openingId == near }
        assertEquals(WallJoinDiagnosticCode.OPENING_NEAR_JOIN, nearDiag.code)
        assertTrue(nearDiag.coverageFraction!! < 1.0)
        assertOpeningUnchanged(
            before.getValue(near) as WallOpeningElement,
            m.snapshot().getValue(near) as WallOpeningElement
        )
    }

    @Test
    fun unionYConEspesoresDiferentesDiagnosticaHuecoCercanoYConservaCampos() {
        val m = GeometryModel()
        fun polar(len: Double, deg: Double): Point2D {
            val r = Math.toRadians(deg)
            return Point2D(len * cos(r), len * sin(r))
        }
        val c = Point2D(0.0, 0.0)
        val w0 = FloorPlan.createWallAt(m, c, polar(1500.0, 0.0), 200.0)
        val w1 = FloorPlan.createWallAt(m, c, polar(1500.0, 120.0), 150.0)
        val w2 = FloorPlan.createWallAt(m, c, polar(1500.0, 240.0), 100.0)
        val openingId = FloorPlan.addOpening(
            m, w2, OpeningType.WINDOW, 20.0, 500.0, 1200.0, WallFace.RIGHT,
            frameDepthMm = 1.0
        )
        FloorPlan.validatePlan(m.snapshot())
        val before = m.snapshot()
        val geometry = success(before)
        assertEquals(before, m.snapshot())
        assertGeometryConsistency(before, geometry)
        val diagnostic = geometry.diagnostics.single { it.openingId == openingId }
        assertEquals(WallJoinDiagnosticCode.OPENING_NEAR_JOIN, diagnostic.code)
        assertTrue(diagnostic.coverageFraction!! < 1.0)
        assertOpeningUnchanged(
            before.getValue(openingId) as WallOpeningElement,
            m.snapshot().getValue(openingId) as WallOpeningElement
        )
        val w2Element = before.getValue(w2) as WallElement
        assertTrue(geometry.outlineFor(w2)!!.areaMm2() < w2Element.lengthMm * w2Element.thicknessMm)
        assertEquals(geometry.unionAreaMm2!!, geometry.totalAreaMm2, 1e-2)
    }

    @Test
    fun paredDivididaConHuecosConservados() {
        val m = GeometryModel()
        val horizontal = FloorPlan.createWallAt(m, Point2D(0.0, 0.0), Point2D(4000.0, 0.0), 200.0)
        val o1 = FloorPlan.addOpening(m, horizontal, OpeningType.DOOR, 300.0, 600.0, 2100.0, WallFace.LEFT)
        val o2 = FloorPlan.addOpening(m, horizontal, OpeningType.WINDOW, 1700.0, 600.0, 1200.0, WallFace.RIGHT, frameDepthMm = 1.0)
        val o3 = FloorPlan.addOpening(m, horizontal, OpeningType.DOOR, 3100.0, 600.0, 2100.0, WallFace.LEFT)
        val vertical1 = FloorPlan.createWallBetweenDetailed(
            m,
            WallAnchor.NewPoint(Point2D(1000.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
            thicknessMm = 150.0
        )
        val o4 = FloorPlan.addOpening(m, vertical1.wallIds.last(), OpeningType.DOOR, 200.0, 600.0, 2100.0, WallFace.LEFT)
        FloorPlan.createWallBetweenDetailed(
            m,
            WallAnchor.NewPoint(Point2D(3000.0, -1000.0)),
            WallAnchor.NewPoint(Point2D(3000.0, 1000.0)),
            thicknessMm = 120.0
        )
        setHeights(m, m.snapshot().values.filterIsInstance<WallElement>().associate { it.id to 2800.0 })
        FloorPlan.validatePlan(m.snapshot())
        val before = m.snapshot()
        val wallCount = before.values.count { it is WallElement }
        val openingCount = before.values.count { it is WallOpeningElement }
        val geometry = success(before)
        assertEquals(before, m.snapshot())
        assertGeometryConsistency(before, geometry)
        assertEquals(7, wallCount)
        assertEquals(4, openingCount)
        assertEquals(7, geometry.outlines.size)
        assertTrue(geometry.roomRelations.isEmpty())
        assertEquals(1, geometry.boundaryLoops.size)
        assertTrue(geometry.diagnostics.none { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })
        for (openingId in listOf(o1, o2, o3, o4)) {
            val opening = before[openingId] as WallOpeningElement
            assertOpeningUnchanged(
                opening,
                m.snapshot().getValue(openingId) as WallOpeningElement
            )
            val wall = before[opening.wallId] as WallElement
            val span = PlanGeometry.openingSpan(wall, opening)
            assertEquals(span.start, opening.placement.start)
            assertEquals(span.end, opening.placement.end)
            assertTrue(geometry.outlineFor(opening.wallId) != null)
        }
    }

    @Test
    fun regionesDesconectadasConservanDosComponentesYDosHabitaciones() {
        val m = GeometryModel()
        val r1 = FloorPlan.createRectangle(
            m, Point2D(0.0, 0.0), Point2D(4000.0, 3000.0),
            thicknessMm = 200.0, createRoom = true, roomName = "Edificio A"
        )
        val r2 = FloorPlan.createRectangle(
            m, Point2D(6000.0, 0.0), Point2D(9000.0, 3000.0),
            thicknessMm = 150.0, createRoom = true, roomName = "Edificio B"
        )
        val o1 = FloorPlan.addOpening(m, r1.wallIds[0], OpeningType.DOOR, 600.0, 900.0, 2100.0, WallFace.LEFT)
        val o2 = FloorPlan.addOpening(m, r2.wallIds[1], OpeningType.WINDOW, 500.0, 800.0, 1200.0, WallFace.RIGHT, frameDepthMm = 1.0)
        FloorPlan.validatePlan(m.snapshot())
        val before = m.snapshot()
        val geometry = success(before)
        assertEquals(before, m.snapshot())
        assertGeometryConsistency(before, geometry)
        assertEquals(2, geometry.roomRelations.size)
        assertEquals(2, geometry.boundaryLoops.count { !it.isHole })
        assertEquals(2, geometry.boundaryLoops.count { it.isHole })
        assertEquals(8, geometry.outlines.size)
        assertTrue(geometry.diagnostics.none { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })
        for (openingId in listOf(o1, o2)) {
            assertOpeningUnchanged(
                before.getValue(openingId) as WallOpeningElement,
                m.snapshot().getValue(openingId) as WallOpeningElement
            )
        }
    }

    @Test
    fun politicaDeHuecosDiagnoseYFailConFallbackDeterminista() {
        val m = GeometryModel()
        FloorPlan.createWallAt(m, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branch = FloorPlan.createWallBetween(
            m,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val near = FloorPlan.addOpening(m, branch, OpeningType.DOOR, 20.0, 300.0, 2100.0, WallFace.LEFT)
        val before = m.snapshot()
        FloorPlan.validatePlan(before)

        val diagnose = WallJoinResolver.resolve(
            before,
            WallJoinOptions(openingJoinPolicy = OpeningJoinPolicy.DIAGNOSE)
        )
        assertTrue(diagnose is WallJoinResult.Success)
        val diagnosedGeometry = (diagnose as WallJoinResult.Success).geometry
        assertTrue(diagnosedGeometry.diagnostics.any { it.openingId == near })
        assertEquals(near, diagnosedGeometry.diagnostics.single { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN }.openingId)

        val fail = WallJoinResolver.resolve(
            before,
            WallJoinOptions(openingJoinPolicy = OpeningJoinPolicy.FAIL)
        )
        assertTrue(fail is WallJoinResult.Failure)
        val failure = fail as WallJoinResult.Failure
        assertTrue(failure.diagnostics.any { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN && it.openingId == near })
        assertTrue(failure.fallback.isFallback)
        assertTrue(failure.fallback.unionAreaMm2 == null)
        assertEquals(before.values.count { it is WallElement }, failure.fallback.outlines.size)
        assertEquals(failure.diagnostics, failure.fallback.diagnostics)
        assertEquals(before, m.snapshot())

        // La política FAIL es determinista y no modifica el modelo.
        val failAgain = WallJoinResolver.resolve(
            before,
            WallJoinOptions(openingJoinPolicy = OpeningJoinPolicy.FAIL)
        )
        assertEquals(failure, failAgain)
        FloorPlan.validatePlan(m.snapshot())
    }

    @Test
    fun distanciaMinimaDeHuecoEsConfigurable() {
        val m = GeometryModel()
        val wallId = FloorPlan.createWallAt(m, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val opening = FloorPlan.addOpening(m, wallId, OpeningType.WINDOW, 20.0, 300.0, 1200.0, WallFace.LEFT, frameDepthMm = 1.0)
        val snapshot = m.snapshot()

        val noClearance = success(snapshot)
        assertTrue(noClearance.diagnostics.none { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })

        val withClearance = success(
            snapshot,
            WallJoinOptions(minimumOpeningClearanceMm = 100.0)
        )
        val diagnostic = withClearance.diagnostics.single { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN }
        assertEquals(opening, diagnostic.openingId)
        assertEquals(wallId, diagnostic.wallId)
        assertEquals(1.0, diagnostic.coverageFraction!!, 1e-6)
    }

    @Test
    fun moveVertexRegeneraGeometriaYInvalidaCache() {
        val m = GeometryModel()
        val A = Point2D(0.0, 0.0)
        val B = Point2D(3000.0, 0.0)
        val C = Point2D(3000.0, 3000.0)
        val D = Point2D(3000.0, 5000.0)
        val E = Point2D(0.0, 5000.0)
        val wAB = FloorPlan.createWallAt(m, A, B, 200.0)
        val wBC = FloorPlan.createWallAt(m, B, C, 200.0)
        val wCD = FloorPlan.createWallAt(m, C, D, 150.0)
        val wDE = FloorPlan.createWallAt(m, D, E, 200.0)
        val wEA = FloorPlan.createWallAt(m, E, A, 200.0)
        val roomId = FloorPlan.createRoom(m, listOf(wAB, wBC, wCD, wDE, wEA), "L")
        val openingId = FloorPlan.addOpening(m, wAB, OpeningType.WINDOW, 800.0, 700.0, 1200.0, WallFace.LEFT, frameDepthMm = 1.0)
        FloorPlan.validatePlan(m.snapshot())
        val cVertexId = (m.snapshot()[wBC] as WallElement).endVertexId

        val cache = WallJoinCache()
        val revision0 = m.currentRevision()
        val first = cache.resolve(m)
        assertTrue(first is WallJoinResult.Success)
        assertEquals(1L, cache.cacheMisses())
        assertEquals(0L, cache.cacheHits())
        val second = cache.resolve(m)
        assertSame(first, second)
        assertEquals(1L, cache.cacheMisses())
        assertEquals(1L, cache.cacheHits())

        val beforeGeometry = (first as WallJoinResult.Success).geometry
        val beforeArea = beforeGeometry.unionAreaMm2!!
        val beforeRoomOutline = (m.snapshot()[roomId] as RoomElement).outline
        val beforeOpening = m.snapshot()[openingId] as WallOpeningElement

        // Movimiento real de vértice compartido (C) mediante transacción validada.
        FloorPlan.moveVertex(m, cVertexId, Point2D(4200.0, 3000.0))
        val revision1 = m.currentRevision()
        assertNotEquals(revision0, revision1)
        val snapshotAfter = m.snapshot()
        FloorPlan.validatePlan(snapshotAfter)

        val third = cache.resolve(m)
        assertTrue(third is WallJoinResult.Success)
        assertEquals(2L, cache.cacheMisses())
        assertEquals(1L, cache.cacheHits())
        val afterGeometry = (third as WallJoinResult.Success).geometry
        assertNotEquals(beforeArea, afterGeometry.unionAreaMm2!!, 0.1)
        assertEquals(afterGeometry.unionAreaMm2!!, afterGeometry.totalAreaMm2, 1e-2)
        assertEquals((snapshotAfter[roomId] as RoomElement).wallIds, afterGeometry.roomRelations.single().wallIds)
        val afterRoomOutline = (snapshotAfter[roomId] as RoomElement).outline
        assertNotEquals(beforeRoomOutline, afterRoomOutline)
        val afterOpening = snapshotAfter[openingId] as WallOpeningElement
        assertEquals(beforeOpening.offsetFromStartMm, afterOpening.offsetFromStartMm)
        assertEquals(beforeOpening.widthMm, afterOpening.widthMm)
        val wallAfter = snapshotAfter[afterOpening.wallId] as WallElement
        val spanAfter = PlanGeometry.openingSpan(wallAfter, afterOpening)
        assertEquals(spanAfter.start, afterOpening.placement.start)
        assertEquals(spanAfter.end, afterOpening.placement.end)
        assertEquals(snapshotAfter, m.snapshot(), "El resolver/caché no debe mutar el modelo")
    }

    @Test
    fun falloDeMoveVertexNoInvalidaCacheNiModificaModelo() {
        val m = GeometryModel()
        val wallId = FloorPlan.createWallAt(m, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        FloorPlan.addOpening(m, wallId, OpeningType.DOOR, 600.0, 300.0, 2100.0, WallFace.LEFT)
        val wall = m.snapshot()[wallId] as WallElement
        val startVertex = wall.startVertexId
        val cache = WallJoinCache()
        val first = cache.resolve(m)
        val revision = m.currentRevision()
        val before = m.snapshot()

        var failed = false
        try {
            // Acortar la pared dejaría el hueco fuera de límites: la transacción
            // debe rechazarse y el modelo/revisión permanecen intactos.
            FloorPlan.moveVertex(m, startVertex, Point2D(500.0, 0.0))
        } catch (e: Exception) {
            failed = true
        }
        assertTrue(failed, "moveVertex debía rechazar el hueco fuera de límites")
        assertEquals(before, m.snapshot())
        assertEquals(revision, m.currentRevision())
        val second = cache.resolve(m)
        assertSame(first, second)
        assertEquals(1L, cache.cacheHits())
        assertEquals(1L, cache.cacheMisses())
    }

    @Test
    fun fronteraSinPropietarioSeRechazaSinAsignacionArbitraria() {
        val wallId = GeometryId("w_boundary")
        val v0 = GeometryId("v0")
        val v1 = GeometryId("v1")
        val wall = WallElement(
            id = wallId,
            startVertexId = v0,
            endVertexId = v1,
            thicknessMm = 200.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        )
        val elements = mapOf(
            v0 to VertexElement(v0, Point2D(0.0, 0.0)),
            v1 to VertexElement(v1, Point2D(1000.0, 0.0)),
            wallId to wall
        )
        val ownerPolygon = WallPolygon(
            listOf(
                Point2D(0.0, -100.0),
                Point2D(1000.0, -100.0),
                Point2D(1000.0, 100.0),
                Point2D(0.0, 100.0)
            )
        )
        // Bucle completamente ajeno al propietario: ningún segmento debe atribuirse.
        val unrelatedOverlay = OverlayResult(
            owners = mapOf(wallId to listOf(ownerPolygon)),
            boundaryRings = listOf(
                OverlayBoundaryRing(
                    points = listOf(
                        Point2D(2000.0, 2000.0),
                        Point2D(3000.0, 2000.0),
                        Point2D(3000.0, 3000.0),
                        Point2D(2000.0, 3000.0)
                    ),
                    isHole = false
                )
            ),
            unionAreaMm2 = 200_000.0,
            ownerAreaSumMm2 = 200_000.0
        )
        val result = WallJoinResolver.assembleGeometryResult(
            elements,
            unrelatedOverlay,
            WallJoinOptions()
        )
        assertTrue(result is WallJoinResult.Failure, "Una frontera sin propietario no puede ser Success")
        val failure = result as WallJoinResult.Failure
        val diagnostic = failure.diagnostics.single {
            it.code == WallJoinDiagnosticCode.UNATTRIBUTED_BOUNDARY
        }
        assertTrue(diagnostic.message.contains("sin pared propietaria"))
        assertTrue(diagnostic.message.contains("no se asigna ninguna pared arbitrariamente"))
        assertTrue(failure.fallback.isFallback)
        assertEquals(setOf(wallId), failure.fallback.outlines.map { it.wallId }.toSet())
        assertTrue(failure.fallback.unionAreaMm2 == null)

        // Atribución parcial: un segmento coincide con el borde del propietario,
        // pero el resto no; el resultado sigue siendo Failure y no se completa
        // el bucle con asignaciones arbitrarias.
        val partialOverlay = OverlayResult(
            owners = mapOf(wallId to listOf(ownerPolygon)),
            boundaryRings = listOf(
                OverlayBoundaryRing(
                    points = listOf(
                        Point2D(0.0, 100.0),
                        Point2D(1000.0, 100.0),
                        Point2D(1000.0, 500.0),
                        Point2D(0.0, 500.0)
                    ),
                    isHole = false
                )
            ),
            unionAreaMm2 = 200_000.0,
            ownerAreaSumMm2 = 200_000.0
        )
        val partial = WallJoinResolver.assembleGeometryResult(
            elements,
            partialOverlay,
            WallJoinOptions()
        )
        assertTrue(partial is WallJoinResult.Failure)
        val partialDiagnostic = (partial as WallJoinResult.Failure).diagnostics.single {
            it.code == WallJoinDiagnosticCode.UNATTRIBUTED_BOUNDARY
        }
        assertTrue(partialDiagnostic.message.contains("3 segmentos"))
        assertTrue(partial.fallback.isFallback)
    }

    @Test
    fun huecoFueraDeLimitesDevuelveFailureConDiagnosticoYFallback() {
        val wallId = GeometryId("w_limited")
        val v0 = GeometryId("v0")
        val v1 = GeometryId("v1")
        val openingId = GeometryId("o_out")
        val wall = WallElement(
            id = wallId,
            startVertexId = v0,
            endVertexId = v1,
            thicknessMm = 200.0,
            axis = Segment(Point2D(0.0, 0.0), Point2D(1000.0, 0.0))
        )
        val opening = WallOpeningElement(
            id = openingId,
            wallId = wallId,
            type = OpeningType.DOOR,
            offsetFromStartMm = 900.0,
            widthMm = 300.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT,
            placement = PlanGeometry.openingSpan(wall, 900.0, 300.0),
            doorConfig = DoorConfig.DEFAULT
        )
        val snapshot = mapOf(
            v0 to VertexElement(v0, Point2D(0.0, 0.0)),
            v1 to VertexElement(v1, Point2D(1000.0, 0.0)),
            wallId to wall,
            openingId to opening
        )
        val result = WallJoinResolver.resolve(snapshot)
        assertTrue(result is WallJoinResult.Failure)
        val failure = result as WallJoinResult.Failure
        val diagnostic = failure.diagnostics.single {
            it.code == WallJoinDiagnosticCode.INVALID_INPUT && it.openingId == openingId
        }
        assertEquals(wallId, diagnostic.wallId)
        assertTrue(failure.fallback.isFallback)
        assertEquals(1, failure.fallback.outlines.size)
        assertEquals(wallId, failure.fallback.outlines.single().wallId)
    }

    @Test
    fun cacheNoDevuelveGeometriaAntiguaIdentificadaConRevisionNueva() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger(0)
        val cache = WallJoinCache.createForTest(WallJoinOptions()) { snapshot, options ->
            val call = calls.incrementAndGet()
            if (call == 1) {
                started.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
            }
            WallJoinResolver.resolve(snapshot, options)
        }
        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit<WallJoinResult> { cache.resolve(model) }
            assertTrue(started.await(5, TimeUnit.SECONDS), "El cálculo debe iniciar")

            // Cambio real de revisión mientras el cálculo está en curso.
            val tx = model.beginTransaction()
            val wall = model.snapshot()[wallId] as WallElement
            tx.applyChange(wall.copy(thicknessMm = 300.0))
            tx.validateAll(emptyList(), listOf({ elements -> FloorPlan.validatePlan(elements) }))
            tx.commit(model)
            assertEquals(300.0, (model.snapshot()[wallId] as WallElement).thicknessMm, 1e-9)

            release.countDown()
            val oldResult = future.get(5, TimeUnit.SECONDS)
            assertTrue(oldResult is WallJoinResult.Success)
            assertEquals(
                2000.0 * 200.0,
                (oldResult as WallJoinResult.Success).geometry.unionAreaMm2!!,
                0.5,
                "El resultado en curso corresponde al snapshot antiguo, no debe mezclarse con la revisión nueva"
            )
            assertEquals(1L, cache.cacheMisses())
            assertEquals(0L, cache.cacheHits())

            // La siguiente consulta detecta la revisión nueva y recalcula.
            val newResult = cache.resolve(model)
            assertTrue(newResult is WallJoinResult.Success)
            assertEquals(2000.0 * 300.0, (newResult as WallJoinResult.Success).geometry.unionAreaMm2!!, 0.5)
            assertTrue(newResult !== oldResult, "La revisión nueva no puede reutilizar la geometría antigua")
            assertEquals(2L, cache.cacheMisses())
            assertEquals(0L, cache.cacheHits())
            assertEquals(2, calls.get())

            // Recuperación de caché: misma revisión devuelve la instancia nueva.
            val cachedAgain = cache.resolve(model)
            assertSame(newResult, cachedAgain)
            assertEquals(2L, cache.cacheMisses())
            assertEquals(1L, cache.cacheHits())
            assertEquals(2, calls.get())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun cacheLectoresConcurrentesCalculanUnaVezEInvalidacionSeRecupera() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val startGate = CountDownLatch(1)
        val calls = AtomicInteger(0)
        val cache = WallJoinCache.createForTest(WallJoinOptions()) { snapshot, options ->
            val call = calls.incrementAndGet()
            if (call == 1) {
                started.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
            }
            WallJoinResolver.resolve(snapshot, options)
        }
        val readers = 4
        val executor = Executors.newFixedThreadPool(readers)
        try {
            val futures = (0 until readers).map {
                executor.submit<WallJoinResult> {
                    assertTrue(startGate.await(5, TimeUnit.SECONDS))
                    cache.resolve(model)
                }
            }
            startGate.countDown()
            assertTrue(started.await(5, TimeUnit.SECONDS), "Un lector debe estar calculando")
            release.countDown()
            val results = futures.map { it.get(5, TimeUnit.SECONDS) }
            val first = results.first()
            assertTrue(first is WallJoinResult.Success)
            assertTrue(results.all { it === first }, "Todos los lectores deben recibir la misma instancia")
            assertEquals(1, calls.get(), "Solo debe calcularse una vez por revisión")
            assertEquals(1L, cache.cacheMisses())
            assertEquals((readers - 1).toLong(), cache.cacheHits())

            cache.invalidate()
            val afterInvalidate = cache.resolve(model)
            assertTrue(afterInvalidate is WallJoinResult.Success)
            assertTrue(afterInvalidate !== first)
            assertEquals(2, calls.get())
            assertEquals(2L, cache.cacheMisses())
            assertEquals((readers - 1).toLong(), cache.cacheHits())
            val hitAfterRecovery = cache.resolve(model)
            assertSame(afterInvalidate, hitAfterRecovery)
            assertEquals(2, calls.get())
            assertEquals(readers.toLong(), cache.cacheHits())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun capturaConsistenteReintentaSiRevisionCambiaDuranteLaCaptura() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val revisionV1 = model.currentRevision()
        val snapshotV1 = model.snapshot()
        val tx = model.beginTransaction()
        tx.applyChange((snapshotV1[wallId] as WallElement).copy(thicknessMm = 300.0))
        tx.validateAll(emptyList(), listOf({ elements -> FloorPlan.validatePlan(elements) }))
        tx.commit(model)
        val revisionV2 = model.currentRevision()
        val snapshotV2 = model.snapshot()
        assertTrue(revisionV2 > revisionV1, "La mutación debe incrementar la revisión")

        // Primer intento: before=V1, snapshot=V1, after=V2 -> inconsistente.
        // Segundo intento: before=V2, snapshot=V2, after=V2 -> coherente.
        val snapshots = listOf(snapshotV1, snapshotV2)
        val revisions = listOf(revisionV1, revisionV2, revisionV2, revisionV2, revisionV2)
        var snapshotIndex = 0
        var revisionIndex = 0
        val cache = WallJoinCache()
        val joined = cache.resolveConsistentWithProviders(
            snapshotProvider = { snapshots[snapshotIndex++] },
            revisionProvider = { revisions[revisionIndex++] }
        )
        assertNotNull(joined)
        joined!!
        assertEquals(2, snapshotIndex)
        assertEquals(5, revisionIndex)
        assertEquals(revisionV2, joined.revision)
        assertEquals(snapshotV2, joined.snapshot)
        assertTrue(joined.result is WallJoinResult.Success)
        assertEquals(
            2000.0 * 300.0,
            (joined.result as WallJoinResult.Success).geometry.unionAreaMm2!!,
            0.5
        )
        // El primer intento inconsistente no debe haber calculado ni cacheado.
        assertEquals(1L, cache.cacheMisses())
        assertSame(joined.result, cache.resolve(snapshotV2, revisionV2))
        assertEquals(1L, cache.cacheHits())
    }

    @Test
    fun resolveConsistenteReintentaSiElModeloMutaDuranteElCalculo() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        val calls = AtomicInteger(0)
        val cache = WallJoinCache.createForTest(WallJoinOptions()) { snapshot, options ->
            val call = calls.incrementAndGet()
            if (call == 1) {
                started.countDown()
                assertTrue(release.await(5, TimeUnit.SECONDS))
            }
            WallJoinResolver.resolve(snapshot, options)
        }
        val executor = Executors.newSingleThreadExecutor()
        try {
            val future = executor.submit<WallJoinSnapshot?> { cache.resolveConsistent(model) }
            assertTrue(started.await(5, TimeUnit.SECONDS), "El cálculo de la revisión antigua debe iniciar")

            val tx = model.beginTransaction()
            val wall = model.snapshot()[wallId] as WallElement
            tx.applyChange(wall.copy(thicknessMm = 300.0))
            tx.validateAll(emptyList(), listOf({ elements -> FloorPlan.validatePlan(elements) }))
            tx.commit(model)
            val newRevision = model.currentRevision()
            val newSnapshot = model.snapshot()

            release.countDown()
            val joined = future.get(5, TimeUnit.SECONDS)
            assertNotNull(joined)
            joined!!
            assertEquals(newRevision, joined.revision)
            assertEquals(newSnapshot, joined.snapshot)
            assertTrue(joined.result is WallJoinResult.Success)
            assertEquals(
                2000.0 * 300.0,
                (joined.result as WallJoinResult.Success).geometry.unionAreaMm2!!,
                0.5
            )
            assertEquals(2, calls.get(), "Debe recalcular sobre la revisión nueva")
            assertEquals(2L, cache.cacheMisses())
            assertEquals(0L, cache.cacheHits())
            assertSame(joined.result, cache.resolve(model))
            assertEquals(2L, cache.cacheMisses())
            assertEquals(1L, cache.cacheHits())
        } finally {
            executor.shutdownNow()
        }
    }

    @Test
    fun capturaConsistenteDevuelveNullSinCachearSiLaRevisionNoEsEstable() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val snapshot = model.snapshot()
        var revision = model.currentRevision()
        val cache = WallJoinCache()
        val joined = cache.resolveConsistentWithProviders(
            snapshotProvider = { snapshot },
            revisionProvider = { revision++ }
        )
        assertNull(joined)
        assertEquals(0L, cache.cacheMisses())
        assertEquals(0L, cache.cacheHits())
    }

    @Test
    fun snapshotVacioDevuelveSuccessVacio() {
        val geometry = success(emptyMap())
        assertTrue(geometry.outlines.isEmpty())
        assertTrue(geometry.boundaryLoops.isEmpty())
        assertTrue(geometry.roomRelations.isEmpty())
        assertTrue(geometry.diagnostics.isEmpty())
        assertEquals(0.0, geometry.unionAreaMm2!!, 0.0)
        assertEquals(0.0, geometry.totalAreaMm2, 0.0)
        assertFalse(geometry.isFallback)
    }

    private fun buildLargeElements(
        wallTarget: Int = 200,
        openingTarget: Int = 50
    ): Map<GeometryId, GeometryElement> {
        val rows = 9
        val cols = 10
        val cell = 3000.0
        val elements = LinkedHashMap<GeometryId, GeometryElement>()
        fun vid(r: Int, c: Int): GeometryId = GeometryId("v_${r}_${c}")
        for (r in 0..rows) for (c in 0..cols) {
            val id = vid(r, c)
            elements[id] = VertexElement(id, Point2D(c * cell, r * cell))
        }
        fun addWall(id: String, a: GeometryId, b: GeometryId, thickness: Double, height: Double = 2700.0): GeometryId {
            val va = elements[a] as VertexElement
            val vb = elements[b] as VertexElement
            val gid = GeometryId(id)
            elements[gid] = WallElement(
                id = gid,
                startVertexId = a,
                endVertexId = b,
                thicknessMm = thickness,
                axis = Segment(va.position, vb.position),
                heightMm = height
            )
            return gid
        }
        val wallIds = ArrayList<GeometryId>()
        for (r in 0..rows) for (c in 0 until cols) {
            val thickness = if (r == 0 || r == rows) 240.0 else 120.0
            wallIds.add(addWall("w_h_${r}_${c}", vid(r, c), vid(r, c + 1), thickness))
        }
        for (r in 0 until rows) for (c in 0..cols) {
            val thickness = if (c == 0 || c == cols) 240.0 else 120.0
            wallIds.add(addWall("w_v_${r}_${c}", vid(r, c), vid(r + 1, c), thickness))
        }
        val spurVertex = GeometryId("v_spur")
        elements[spurVertex] = VertexElement(spurVertex, Point2D(-1000.0, rows * cell))
        wallIds.add(addWall("w_spur", spurVertex, vid(rows, 0), 240.0, 2800.0))
        assertEquals(wallTarget, wallIds.size)

        var openingCount = 0
        for ((idx, wallId) in wallIds.withIndex()) {
            if (openingCount >= openingTarget) break
            if (wallId.value == "w_spur") continue
            val wall = elements[wallId] as WallElement
            val offset = 300.0 + (idx % 3) * 50.0
            val width = 600.0
            if (offset + width > wall.lengthMm) continue
            val type = if (idx % 3 == 0) OpeningType.DOOR else OpeningType.WINDOW
            val height = if (type == OpeningType.DOOR) 2100.0 else 1200.0
            val face = if (idx % 2 == 0) WallFace.LEFT else WallFace.RIGHT
            val openingId = GeometryId("o_${openingCount}")
            elements[openingId] = WallOpeningElement(
                id = openingId,
                wallId = wallId,
                type = type,
                offsetFromStartMm = offset,
                widthMm = width,
                heightMm = height,
                referenceFace = face,
                placement = PlanGeometry.openingSpan(wall, offset, width),
                doorConfig = if (type == OpeningType.DOOR) DoorConfig.DEFAULT else null
            )
            openingCount++
        }
        assertEquals(openingTarget, openingCount)
        return elements
    }

    @Test
    fun doscientasParedesYCincuentaHuecosConCachePorRevision() {
        val elements = buildLargeElements(200, 50)
        val model = GeometryModel()
        val tx = model.beginTransaction()
        for ((id, element) in elements) tx.applyChange(element)
        tx.validateAll(emptyList(), emptyList())
        tx.commit(model)
        assertEquals(200, model.snapshot().values.count { it is WallElement })
        assertEquals(50, model.snapshot().values.count { it is WallOpeningElement })

        val cache = WallJoinCache()
        val start = System.nanoTime()
        val first = cache.resolve(model)
        val resolveMs = (System.nanoTime() - start) / 1_000_000.0
        assertTrue(first is WallJoinResult.Success, "Unión grande debe ser Success")
        val geometry = (first as WallJoinResult.Success).geometry
        assertEquals(200, geometry.outlines.size)
        assertEquals(200, geometry.outlines.map { it.wallId }.toSet().size)
        assertEquals(geometry.unionAreaMm2!!, geometry.totalAreaMm2, 1.0)
        assertTrue(geometry.unionAreaMm2!! > 0.0)
        assertTrue(geometry.boundaryLoops.isNotEmpty())
        assertTrue(geometry.diagnostics.none { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })
        assertEquals(1L, cache.cacheMisses())
        assertEquals(0L, cache.cacheHits())
        assertTrue(resolveMs < 5000.0, "Resolución de 200 paredes demasiado lenta: $resolveMs ms")

        val snapshot = model.snapshot()
        val cacheStart = System.nanoTime()
        val second = cache.resolve(model)
        val cacheMs = (System.nanoTime() - cacheStart) / 1_000_000.0
        assertSame(first, second, "La caché debe devolver la misma instancia en la misma revisión")
        assertEquals(1L, cache.cacheHits())
        assertEquals(1L, cache.cacheMisses())
        assertTrue(cacheMs < 100.0, "Lectura de caché demasiado lenta: $cacheMs ms")

        // Un cambio de revisión invalida la caché (mismo snapshot aquí para aislar la clave).
        val revision = model.currentRevision()
        val invalidated = cache.resolve(snapshot, revision + 1)
        assertEquals(2L, cache.cacheMisses())
        assertTrue(invalidated is WallJoinResult.Success)
        assertEquals(200, (invalidated as WallJoinResult.Success).geometry.outlines.size)

        // Huecos y referencias originales preservados.
        val wallIds = snapshot.values.filterIsInstance<WallElement>().map { it.id }.toSet()
        for (opening in snapshot.values.filterIsInstance<WallOpeningElement>()) {
            assertTrue(opening.wallId in wallIds)
            val wall = snapshot[opening.wallId] as WallElement
            val span = PlanGeometry.openingSpan(wall, opening)
            assertEquals(span.start, opening.placement.start)
            assertEquals(span.end, opening.placement.end)
        }
        assertEquals(snapshot, model.snapshot())
    }
}
