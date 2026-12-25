package com.personal.laserplan.geometry.bim

import java.math.BigInteger
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.operation.union.UnaryUnionOp

/**
 * Corpus adversarial reproducible (semillas fijas) con oráculos que no usan el
 * arreglo planar, el recorte convexo ni la B-rep del kernel.
 */
class Bim3AdversarialCorpusTest {

    /** Caja entera semiabierta. */
    private data class Box(val x0: Long, val x1: Long, val y0: Long, val y1: Long, val z0: Long, val z1: Long) {
        fun covers(x: Long, y: Long, z: Long) = x >= x0 && x < x1 && y >= y0 && y < y1 && z >= z0 && z < z1
    }

    /**
     * Volumen de la unión de muros ortogonales con huecos, por compresión de
     * coordenadas en 3D con enteros. Coordenadas en mm y espesores pares.
     */
    private fun gridVolume(walls: List<TestWall>, openings: List<TestOpening>): Long {
        fun box(wall: TestWall, from: Long, to: Long, z0: Long, z1: Long): Box {
            val half = wall.thickness.toLong() / 2
            val horizontal = wall.y0 == wall.y1
            val start = (if (horizontal) wall.x0 else wall.y0).toLong()
            val sign = if ((if (horizontal) wall.x1 - wall.x0 else wall.y1 - wall.y0) > 0) 1 else -1
            val a = minOf(start + sign * from, start + sign * to)
            val b = maxOf(start + sign * from, start + sign * to)
            return if (horizontal) Box(a, b, wall.y0.toLong() - half, wall.y0.toLong() + half, z0, z1)
            else Box(wall.x0.toLong() - half, wall.x0.toLong() + half, a, b, z0, z1)
        }
        val material = walls.mapIndexed { i, wall ->
            val length = BimPoint2(wall.x0, wall.y0).distanceTo(BimPoint2(wall.x1, wall.y1)).toLong()
            val base = wall.base.toLong()
            box(wall, 0, length, base, base + wall.height.toLong()) to openings.filter { it.wall == i }.map {
                val sill = base + it.sill!!.toLong()
                box(wall, it.offset.toLong(), (it.offset + it.width).toLong(), sill, sill + it.height.toLong())
            }
        }
        // Esquinas: dos muros perpendiculares de igual extensión cierran la muesca.
        val notches = walls.flatMap { listOf((it.x0 to it.y0) to it, (it.x1 to it.y1) to it) }
            .groupBy({ it.first }, { it.second }).mapNotNull { (node, incident) ->
                if (incident.size != 2) return@mapNotNull null
                val (a, b) = incident
                val horizontal = incident.singleOrNull { it.y0 == it.y1 } ?: return@mapNotNull null
                val vertical = incident.singleOrNull { it.x0 == it.x1 } ?: return@mapNotNull null
                if (a.base != b.base || a.height != b.height) return@mapNotNull null
                val x = node.first.toLong()
                val y = node.second.toLong()
                val outX = -(horizontal.x0 + horizontal.x1 - 2 * node.first).compareTo(0.0)
                val outY = -(vertical.y0 + vertical.y1 - 2 * node.second).compareTo(0.0)
                val dx = outX * (vertical.thickness.toLong() / 2)
                val dy = outY * (horizontal.thickness.toLong() / 2)
                val base = a.base.toLong()
                Box(
                    minOf(x, x + dx), maxOf(x, x + dx), minOf(y, y + dy), maxOf(y, y + dy),
                    base, base + a.height.toLong()
                ) to emptyList<Box>()
            }
        val solids = material + notches
        val boxes = solids.flatMap { (solid, voids) -> voids + solid }
        val xs = boxes.flatMap { listOf(it.x0, it.x1) }.distinct().sorted()
        val ys = boxes.flatMap { listOf(it.y0, it.y1) }.distinct().sorted()
        val zs = boxes.flatMap { listOf(it.z0, it.z1) }.distinct().sorted()
        var total = 0L
        for (i in 0 until xs.lastIndex) for (j in 0 until ys.lastIndex) for (k in 0 until zs.lastIndex) {
            val inside = solids.any { (solid, voids) ->
                solid.covers(xs[i], ys[j], zs[k]) && voids.none { it.covers(xs[i], ys[j], zs[k]) }
            }
            if (inside) total += (xs[i + 1] - xs[i]) * (ys[j + 1] - ys[j]) * (zs[k + 1] - zs[k])
        }
        return total
    }

    private fun six(volume: Long) = Bim3ExactGeometry.Rational.of(BigInteger.valueOf(volume) * BigInteger.valueOf(6))

    /** Árbol conexo de muros sobre una rejilla de 3 m, con ciclos, huecos y alturas variadas. */
    private fun orthogonalPlan(seed: Int): Pair<List<TestWall>, List<TestOpening>> {
        val random = Random(seed)
        val reached = linkedSetOf(0 to 0)
        val edges = linkedSetOf<Pair<Pair<Int, Int>, Pair<Int, Int>>>()
        repeat(4 + random.nextInt(9)) {
            val from = reached.random(random)
            val to = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).random(random)
                .let { from.first + it.first to from.second + it.second }
            if ((to to from) !in edges) edges += from to to
            reached += to
        }
        val walls = edges.map { (from, to) ->
            TestWall(
                from.first * 3_000.0, from.second * 3_000.0, to.first * 3_000.0, to.second * 3_000.0,
                thickness = listOf(100.0, 150.0, 200.0, 300.0).random(random),
                height = listOf(2_400.0, 2_800.0, 3_000.0).random(random)
            )
        }
        val openings = walls.indices.filter { random.nextInt(3) == 0 }.flatMap { wall ->
            val sill = listOf(0.0, 300.0, 900.0).random(random)
            val first = TestOpening(wall, 400.0, 100.0 * (3 + random.nextInt(8)), sill, 1_000.0)
            if (random.nextBoolean()) listOf(first)
            else listOf(first, TestOpening(wall, 1_800.0, 700.0, 300.0, 2_000.0))
        }
        return walls to openings
    }

    @Test
    fun randomOrthogonalPlansMatchTheCoordinateCompressionOracle() {
        for (seed in 0 until 60) {
            val (walls, openings) = orthogonalPlan(seed)
            val result = testDocument(walls, openings).solids()

            assertEquals(Bim3DerivationQuality.VALID, result.quality, "semilla $seed: ${result.report()}")
            assertTrue(result.bodies.all { it.isClosedManifold }, "semilla $seed")
            assertEquals(six(gridVolume(walls, openings)), result.sixVolume(), "semilla $seed")
        }
    }

    @Test
    fun staggeredBasesMatchTheOracleOrAreRejectedWithADiagnostic() {
        var valid = 0
        for (seed in 100 until 160) {
            val (walls, openings) = orthogonalPlan(seed)
            val random = Random(seed)
            val staggered = walls.map { it.copy(base = listOf(0.0, 400.0, 2_600.0).random(random)) }
            val result = testDocument(staggered, openings).solids()

            if (result.quality == Bim3DerivationQuality.VALID) {
                valid++
                assertEquals(six(gridVolume(staggered, openings)), result.sixVolume(), "semilla $seed")
            } else {
                // Contactos de arista entre bandas: se rechazan, nunca se publican como sólidos.
                assertTrue(result.diagnostics.isNotEmpty(), "semilla $seed")
                assertTrue(
                    result.bodies.filter { it.quality == Bim3DerivationQuality.INVALID }
                        .none { it.isClosedManifold || it.doubleMesh() != null },
                    "semilla $seed"
                )
            }
        }
        println("Bases escalonadas: $valid/60 planos válidos")
        assertTrue(valid >= 30, "solo $valid planos válidos")
    }

    @Test
    fun volumeIsInvariantUnderTranslationRotationReversalAndOrder() {
        for (seed in 0 until 15) {
            val (walls, openings) = orthogonalPlan(seed)
            val expected = testDocument(walls, openings).solids().sixVolume()
            fun check(name: String, transformed: List<TestWall>, holes: List<TestOpening> = openings) {
                val result = testDocument(transformed, holes).solids()
                assertEquals(Bim3DerivationQuality.VALID, result.quality, "$name $seed: ${result.report()}")
                assertEquals(expected, result.sixVolume(), "$name $seed")
            }
            fun move(dx: Double, dy: Double) =
                walls.map { it.copy(x0 = it.x0 + dx, y0 = it.y0 + dy, x1 = it.x1 + dx, y1 = it.y1 + dy) }

            check("traslación", move(1_900_000.0, -1_900_000.0))
            check("traslación decimal", move(0.3, 0.7))
            check("giro", walls.map { it.copy(x0 = -it.y0, y0 = it.x0, x1 = -it.y1, y1 = it.x1) })
            check(
                "inversión",
                walls.map { it.copy(x0 = it.x1, y0 = it.y1, x1 = it.x0, y1 = it.y0) },
                openings.map { it.copy(offset = 3_000.0 - it.offset - it.width) }
            )
            check("orden", walls.mapIndexed { i, wall -> wall.copy(id = "z${999 - i}") })
        }
    }

    private val factory = GeometryFactory()

    private fun ring(points: List<BimPoint2>): Geometry = factory.createPolygon(
        (points + points.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
    )

    /** Estrella de muros de ángulo y espesor arbitrarios desde un nodo común. */
    private fun obliquePlan(seed: Int): List<TestWall> {
        val random = Random(seed)
        val count = 2 + random.nextInt(6)
        val start = random.nextDouble(0.0, Math.PI)
        val ends = (0 until count).map {
            val angle = start + it * 2 * Math.PI / count + random.nextDouble(-0.2, 0.2)
            val length = random.nextDouble(2_000.0, 5_000.0)
            BimPoint2(10_000.0 + length * kotlin.math.cos(angle), -7_000.0 + length * kotlin.math.sin(angle))
        }
        return ends.map {
            TestWall(10_000.0, -7_000.0, it.xMm, it.yMm, thickness = random.nextDouble(50.0, 400.0))
        }
    }

    /** Recinto cerrado irregular: cada esquina es un encuentro oblicuo. */
    private fun obliqueRoom(seed: Int): List<TestWall> {
        val random = Random(seed)
        val count = 3 + random.nextInt(6)
        val corners = (0 until count).map {
            val angle = it * 2 * Math.PI / count + random.nextDouble(-0.2, 0.2)
            val radius = random.nextDouble(4_000.0, 6_000.0)
            BimPoint2(radius * kotlin.math.cos(angle), radius * kotlin.math.sin(angle))
        }
        return corners.indices.map {
            val from = corners[it]
            val to = corners[(it + 1) % count]
            TestWall(from.xMm, from.yMm, to.xMm, to.yMm, thickness = random.nextDouble(50.0, 400.0))
        }
    }

    /** Planta esperada en Double: rectángulos con inglete donde solo se encuentran dos muros. */
    private fun miteredOutlines(walls: List<TestWall>): List<List<BimPoint2>> {
        class End(val wall: Int, val atStart: Boolean, val node: BimPoint2, val other: BimPoint2)
        val ends = walls.flatMapIndexed { index, wall ->
            val from = BimPoint2(wall.x0, wall.y0)
            val to = BimPoint2(wall.x1, wall.y1)
            listOf(End(index, true, from, to), End(index, false, to, from))
        }
        // Punto de la cara [side] (+1 izquierda según la salida) en el testero.
        fun face(end: End, side: Int): Pair<BimPoint2, Pair<Double, Double>> {
            val length = end.node.distanceTo(end.other)
            val ux = (end.other.xMm - end.node.xMm) / length
            val uy = (end.other.yMm - end.node.yMm) / length
            val half = walls[end.wall].thickness / 2 * side
            return BimPoint2(end.node.xMm - uy * half, end.node.yMm + ux * half) to (ux to uy)
        }
        val corners = HashMap<Triple<Int, Boolean, Int>, BimPoint2>()
        for (incident in ends.groupBy { it.node }.values) {
            if (incident.size != 2) continue
            val (a, b) = incident
            val (ax, ay) = face(a, 1).second
            val (bx, by) = face(b, 1).second
            if (ax * bx + ay * by !in -0.9961946980917455..0.8660254037844387) continue
            val found = listOf(1, -1).map { side ->
                val (p, u) = face(a, side)
                val (q, v) = face(b, -side)
                val s = ((q.xMm - p.xMm) * v.second - (q.yMm - p.yMm) * v.first) /
                    (u.first * v.second - u.second * v.first)
                side to BimPoint2(p.xMm + u.first * s, p.yMm + u.second * s)
            }
            val limit = 2 * maxOf(walls[a.wall].thickness, walls[b.wall].thickness)
            // El inglete no puede consumir media longitud de ninguno de los dos muros.
            fun fits(end: End, point: BimPoint2): Boolean {
                val (ux, uy) = face(end, 1).second
                val along = (point.xMm - end.node.xMm) * ux + (point.yMm - end.node.yMm) * uy
                return kotlin.math.abs(along) < end.node.distanceTo(end.other) / 2
            }
            if (found.any { it.second.distanceTo(a.node) > limit || !fits(a, it.second) || !fits(b, it.second) }) continue
            for ((side, point) in found) {
                corners[Triple(a.wall, a.atStart, side)] = point
                corners[Triple(b.wall, b.atStart, -side)] = point
            }
        }
        return walls.indices.map { index ->
            val (start, end) = ends.filter { it.wall == index }
            fun corner(from: End, side: Int) = corners[Triple(index, from.atStart, side)] ?: face(from, side).first
            listOf(corner(start, -1), corner(end, 1), corner(end, -1), corner(start, 1))
        }
    }

    @Test
    fun randomObliqueJunctionsAndRoomsMatchAnIndependentFloatingUnion() {
        for ((seed, walls) in (0 until 80).map { it to obliquePlan(it) } + (0 until 40).map { it to obliqueRoom(it) }) {
            val document = testDocument(walls)
            val result = document.solids()
            val union = UnaryUnionOp.union(miteredOutlines(walls).map(::ring))
            // JTS trabaja en Double: la cota relativa pertenece al oráculo, no al kernel.
            val expected = union.area * 2_800.0 * 6.0
            val six = result.sixVolume()
            val actual = six.numerator.toBigDecimal()
                .divide(six.denominator.toBigDecimal(), java.math.MathContext.DECIMAL128).toDouble()

            assertEquals(Bim3DerivationQuality.VALID, result.quality, "semilla $seed: ${result.report()}")
            assertTrue(
                kotlin.math.abs(actual - expected) <= expected * 1e-9,
                "semilla $seed: $actual frente a $expected"
            )
        }
    }

    private fun quality(walls: List<TestWall>, openings: List<TestOpening> = emptyList()) =
        testDocument(walls, openings).solids()

    private val straight = TestWall(0.0, 0.0, 4_000.0, 0.0, thickness = 200.0)

    @Test
    fun extremeScalesStayExactAndValid() {
        val cases = listOf(
            listOf(TestWall(-1_000_000.0, 0.0, 1_000_000.0, 0.0, thickness = 1.0)),
            listOf(TestWall(1_999_999.0, 1_000.0, 2_000_000.0, 1_000.0, thickness = 1.0, height = 1.0)),
            listOf(TestWall(0.0, 0.0, 10.0, 0.0, thickness = 5_000.0)),
            listOf(
                TestWall(-1_999_000.0, -1_999_000.0, -1_998_999.0, -1_999_000.0, thickness = 1.0),
                TestWall(-1_998_999.0, -1_999_000.0, -1_998_999.0, -1_998_999.0, thickness = 1.0)
            )
        )
        cases.forEach { walls ->
            val result = quality(walls)
            assertEquals(Bim3DerivationQuality.VALID, result.quality, "$walls ${result.report()}")
        }
    }

    @Test
    fun collinearWallsFromASharedNodeAreUnitedOnceAndOverlappingAxesNeverReachTheKernel() {
        val opposite = quality(listOf(straight, TestWall(0.0, 0.0, -4_000.0, 0.0, thickness = 200.0)))
        assertEquals(Bim3DerivationQuality.VALID, opposite.quality, opposite.report())
        assertEquals(six(8_000L * 200 * 2_800), opposite.sixVolume())
        // El documento rechaza ejes superpuestos o cruzados sin dividir.
        listOf(
            TestWall(0.0, 0.0, 1_500.0, 0.0, thickness = 200.0),
            straight.copy(thickness = 300.0, height = 1_000.0),
            TestWall(2_000.0, -1_000.0, 2_000.0, 1_000.0)
        ).forEach { second ->
            assertFailsWith<BimModelException> { testDocument(listOf(straight, second)) }
        }
    }

    @Test
    fun touchingOpeningsProduceTheExactVoidOrAreRejectedAsNonManifold() {
        val wall = listOf(straight)
        fun volume(voidArea: Long) = six((4_000L * 2_800 - voidArea) * 200)
        // Apilados y adosados: los vacíos se funden en uno.
        val stacked = listOf(
            TestOpening(0, 500.0, 500.0, 500.0, 500.0), TestOpening(0, 500.0, 500.0, 1_000.0, 500.0)
        )
        val adjacent = listOf(
            TestOpening(0, 500.0, 500.0, 500.0, 500.0), TestOpening(0, 1_000.0, 500.0, 500.0, 500.0)
        )
        for (openings in listOf(stacked, adjacent)) {
            val result = quality(wall, openings)
            assertEquals(Bim3DerivationQuality.VALID, result.quality, result.report())
            assertEquals(volume(500_000), result.sixVolume())
        }
        // En diagonal: el material se toca solo en una arista, que no es manifold.
        val diagonal = listOf(
            TestOpening(0, 500.0, 500.0, 500.0, 500.0), TestOpening(0, 1_000.0, 500.0, 1_000.0, 500.0)
        )
        val pinched = quality(wall, diagonal)
        assertEquals(Bim3DerivationQuality.INVALID, pinched.quality, pinched.report())
        assertTrue(pinched.bodies.none { it.isClosedManifold || it.doubleMesh() != null })
    }

    @Test
    fun openingsThatRemoveTheWholeCrossSectionSplitOrEmptyTheBodies() {
        val split = quality(listOf(straight), listOf(TestOpening(0, 1_000.0, 500.0, 0.0, 2_800.0)))
        assertEquals(2, split.bodies.size)
        assertEquals(six(3_500L * 200 * 2_800), split.sixVolume())
        val empty = quality(listOf(straight), listOf(TestOpening(0, 0.0, 4_000.0, 0.0, 2_800.0)))
        assertTrue(empty.bodies.isEmpty())
        assertEquals(Bim3DerivationQuality.VALID, empty.quality)
    }

    @Test
    fun contactsInsideOneGroupWithoutSharedNodeAreAlwaysRejected() {
        fun codes(walls: List<TestWall>) = Bim3WallKernel.derive(testDocument(walls)).diagnostics.map { it.code }
        // Quiebro más corto que el espesor: el primero y el tercero se tocan.
        val jog = listOf(
            TestWall(0.0, 0.0, 3_000.0, 0.0, thickness = 200.0),
            TestWall(3_000.0, 0.0, 3_000.0, 100.0, thickness = 200.0),
            TestWall(3_000.0, 100.0, 6_000.0, 100.0, thickness = 200.0)
        )
        // Muro conectado en cadena que queda oculto dentro de otro, sin tocar su contorno.
        val hidden = listOf(
            TestWall(0.0, 0.0, 5_000.0, 0.0, thickness = 2_000.0),
            TestWall(0.0, 0.0, 1_000.0, 300.0),
            TestWall(1_000.0, 300.0, 3_000.0, 300.0)
        )
        for (walls in listOf(jog, hidden)) {
            assertEquals(listOf("TOPOLOGY_CONTACT_WITHOUT_SHARED_IDENTITY"), codes(walls))
            assertEquals(Bim3DerivationQuality.INVALID, quality(walls).quality)
        }
    }
}
