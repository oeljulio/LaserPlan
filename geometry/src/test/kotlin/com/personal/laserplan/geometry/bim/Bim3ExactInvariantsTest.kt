package com.personal.laserplan.geometry.bim

import java.math.BigInteger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Invariantes de la geometría exacta: proyección, cobertura, contactos, volumen y espesor. */
class Bim3ExactInvariantsTest {
    private data class Line(
        val from: BimPoint2, val to: BimPoint2,
        val thickness: Double = 200.0, val base: Double = 0.0
    )

    private fun p(x: Double, y: Double) = BimPoint2(x, y)

    /** Muros con nodo compartido solo entre extremos de igual posición y cota base. */
    private fun document(vararg lines: Line, extra: List<BimCommand> = emptyList()): BimDocument {
        val base = BimDocument.empty()
        val level = base.levels().single().id
        val keys = lines.flatMap { listOf(it.from to it.base, it.to to it.base) }.distinct()
        val nodes = keys.mapIndexed { i, key -> BimNode(BimNodeId("n$i"), level, key.first) }
        val commands = nodes.map<BimNode, BimCommand> { BimCommand.PutNode(it) } +
            lines.mapIndexed { i, line ->
                BimCommand.PutWall(
                    BimWall(
                        BimWallId("w$i"), nodes[keys.indexOf(line.from to line.base)].id,
                        nodes[keys.indexOf(line.to to line.base)].id, level,
                        line.base, line.thickness, 2_800.0
                    )
                )
            }
        return BimCommandProcessor.execute(base, BimCommand.Batch(commands + extra)).document
    }

    private fun solids(document: BimDocument) =
        Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))

    private fun window(id: String, wall: String, offset: Double) = BimCommand.PutOpening(
        BimOpening(
            BimOpeningId(id), BimWallId(wall), BimOpeningType.WINDOW,
            offset, 1_000.0, BimSillHeight.Defined(900.0), 1_100.0
        )
    )

    private fun contactCodes(vararg lines: Line): List<String> =
        solids(document(*lines)).diagnostics.map { it.code }.filter { it.startsWith("SOLID_BODY_") }

    private val first = Line(p(0.0, 0.0), p(1_000.0, 0.0))

    @Test
    fun degenerateProjectionWithholdsTheDoubleMeshButKeepsTheExactBody() {
        val hub = p(1_234.0, 987.0)
        val result = solids(
            document(Line(p(1_111.0, 700.0), hub), Line(hub, p(1_453.000000000001, 1_498.0)))
        )
        val body = result.bodies.single()

        assertEquals(Bim3DerivationQuality.DEGRADED, body.quality)
        assertTrue(body.hasClosedOrientedEdgeIncidence && body.faces.isNotEmpty())
        assertNull(body.doubleMesh())
        assertTrue(result.diagnostics.any { it.code == "SOLID_DOUBLE_PROJECTION_DEGENERATE" })

        val regular = solids(document(first)).bodies.single()
        assertNotNull(regular.doubleMesh())
    }

    @Test
    fun coverageRejectsMissingOrRepeatedCells() {
        val planar = Bim3WallKernel.derive(
            document(first, Line(p(1_000.0, 0.0), p(1_000.0, 900.0)))
        )
        val cells = planar.bands.single().cells
        val group = cells.first().planarFaces!!.group
        val loops = cells.map { cell ->
            cell.contributingWallIds.toSet() to
                group.arrangement.polygons(cell.planarFaces!!.faces).flatMap { it.holes + listOf(it.outer) }
        }
        val active = cells.flatMap { it.contributingWallIds }.associateWith { emptyList<String>() }

        group.requireCoverage(loops, active)
        assertTrue(loops.size > 1)
        loops.indices.forEach { index ->
            assertFailsWith<IllegalStateException> {
                group.requireCoverage(loops.filterIndexed { i, _ -> i != index }, active)
            }
        }
        assertFailsWith<IllegalStateException> { group.requireCoverage(loops + loops.first(), active) }
    }

    @Test
    fun contactsBetweenDistinctBodiesAreReportedWithoutWelding() {
        val flush = Line(p(0.0, 200.0), p(1_000.0, 200.0))
        val corner = Line(p(1_000.0, 200.0), p(2_000.0, 200.0))
        val stacked = Line(p(0.0, 0.0), p(1_000.0, 0.0), base = 2_800.0)

        assertEquals(listOf("SOLID_BODY_FACE_CONTACT"), contactCodes(first, flush))
        assertEquals(listOf("SOLID_BODY_EDGE_CONTACT"), contactCodes(first, corner))
        assertEquals(listOf("SOLID_BODY_FACE_CONTACT"), contactCodes(first, stacked))
        assertEquals(
            emptyList<String>(),
            contactCodes(first, Line(p(0.0, 200.000000001), p(1_000.0, 200.000000001)))
        )
        val result = solids(document(first, flush))
        assertEquals(2, result.bodies.size)
        assertTrue(result.bodies.all { it.quality == Bim3DerivationQuality.DEGRADED })
    }

    @Test
    fun positiveVolumeOverlapInvalidatesOnlyTheAffectedBodies() {
        val result = solids(
            document(first, Line(p(0.0, 100.0), p(1_000.0, 100.0)), Line(p(0.0, 5_000.0), p(1_000.0, 5_000.0)))
        )

        assertTrue(result.diagnostics.any { it.code == "SOLID_BODY_VOLUME_OVERLAP" })
        val (isolated, overlapped) = result.bodies.partition { it.contributingWallIds == listOf(BimWallId("w2")) }
        assertEquals(2, overlapped.size)
        assertTrue(overlapped.all { it.quality == Bim3DerivationQuality.INVALID && it.doubleMesh() == null })
        assertEquals(Bim3DerivationQuality.DEGRADED, isolated.single().quality)
    }

    @Test
    fun boundaryVolumeMatchesTheHandComputedSolid() {
        val body = solids(
            document(
                Line(p(0.0, 0.0), p(6_000.0, 0.0)),
                extra = listOf(window("a", "w0", 500.0), window("b", "w0", 3_000.0))
            )
        ).bodies.single()
        val millimetres3 = 6_000L * 200 * 2_800 - 2 * (1_000L * 200 * 1_100)

        assertEquals(
            Bim3ExactGeometry.Rational.of(BigInteger.valueOf(6 * millimetres3)),
            Bim3WallSolidKernel.signedSixVolume(body.faces)
        )
    }

    @Test
    fun obliqueCollinearWallsOfDifferentThicknessHaveExactlyCollinearEnds() {
        for ((dx, dy) in listOf(3.0 to 7.0, 11.0 to 13.0, 29.0 to 31.0)) {
            val hub = p(1_234.0, 987.0)
            val document = document(
                Line(p(hub.xMm - dx * 41, hub.yMm - dy * 41), hub, thickness = 300.0),
                Line(hub, p(hub.xMm + dx * 73, hub.yMm + dy * 73), thickness = 100.0)
            )
            val planar = Bim3WallKernel.derive(document)
            val arrangement = planar.bands.single().cells.first().planarFaces!!.group.arrangement
            val ends = arrangement.vertexFeatures.indices.filter { vertex ->
                arrangement.vertexFeatures[vertex].any {
                    it.endsWith("w0:outline:1") || it.endsWith("w1:outline:3")
                }
            }.map { arrangement.exactPoint(it) }

            assertEquals(5, ends.size)
            assertTrue(ends.all { Bim3ExactPoint.orientation(ends[0], ends[1], it) == 0 })
            val result = Bim3WallSolidKernel.derive(planar)
            assertEquals(Bim3DerivationQuality.DEGRADED, result.quality)
        }
    }

    @Test
    fun openingsTouchingTheEndsOfObliqueWallsStayInsideTheirHost() {
        for ((dx, dy) in listOf(3.0 to 7.0, 11.0 to 13.0, 29.0 to 31.0)) {
            val end = p(dx * 500, dy * 500)
            val length = p(0.0, 0.0).distanceTo(end)
            val result = solids(
                document(
                    Line(p(0.0, 0.0), end),
                    extra = listOf(window("a", "w0", 0.0), window("b", "w0", length - 1_000.0))
                )
            )

            assertTrue(result.diagnostics.none { it.code.startsWith("OVERLAY") })
            assertEquals(Bim3DerivationQuality.DEGRADED, result.quality)
        }
    }
}
