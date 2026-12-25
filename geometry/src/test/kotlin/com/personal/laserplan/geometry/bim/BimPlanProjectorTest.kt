package com.personal.laserplan.geometry.bim

import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BimPlanProjectorTest {
    private data class Axis(
        val startX: Double, val startY: Double, val endX: Double, val endY: Double,
        val thicknessMm: Double = 100.0
    )

    private fun crossDocument(reverseInsertion: Boolean = false, thicknessMm: Double = 100.0): BimDocument {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("h-start"), levelId, BimPoint2(-500.0, 0.0)),
            BimNode(BimNodeId("center"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("h-end"), levelId, BimPoint2(500.0, 0.0)),
            BimNode(BimNodeId("v-start"), levelId, BimPoint2(0.0, -500.0)),
            BimNode(BimNodeId("v-end"), levelId, BimPoint2(0.0, 500.0))
        )
        val walls = listOf(
            BimWall(BimWallId("wall-a"), nodes[0].id, nodes[1].id, levelId, 0.0, thicknessMm, 2_700.0),
            BimWall(BimWallId("wall-b"), nodes[1].id, nodes[2].id, levelId, 0.0, thicknessMm, 2_700.0),
            BimWall(BimWallId("wall-c"), nodes[3].id, nodes[1].id, levelId, 0.0, thicknessMm, 2_700.0),
            BimWall(BimWallId("wall-d"), nodes[1].id, nodes[4].id, levelId, 0.0, thicknessMm, 2_700.0)
        )
        val orderedWalls = if (reverseInsertion) walls.reversed() else walls
        return BimCommandProcessor.execute(
            document,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + orderedWalls.map { BimCommand.PutWall(it) })
        ).document
    }

    private fun documentForAxes(axes: List<Axis>): BimDocument {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val nodesByPoint = LinkedHashMap<Pair<Double, Double>, BimNode>()
        fun node(x: Double, y: Double): BimNode = nodesByPoint.getOrPut(x to y) {
            BimNode(BimNodeId("axis-node-" + nodesByPoint.size), levelId, BimPoint2(x, y))
        }
        val walls = axes.mapIndexed { index, axis ->
            val start = node(axis.startX, axis.startY)
            val end = node(axis.endX, axis.endY)
            BimWall(BimWallId("axis-wall-" + index), start.id, end.id, levelId, 0.0, axis.thicknessMm, 2_700.0)
        }
        val commands = nodesByPoint.values.map { BimCommand.PutNode(it) } +
            walls.map { BimCommand.PutWall(it) }
        return BimCommandProcessor.execute(document, BimCommand.Batch(commands)).document
    }

    private fun successfulProjection(document: BimDocument): BimPlanProjection =
        when (val outcome = BimPlanProjector.project(document, document.levels().single().id)) {
            is BimProjectionOutcome.Success -> outcome.projection
            is BimProjectionOutcome.Failure -> throw AssertionError(
                "La proyección debía ser válida: " + outcome.diagnostic.code + ": " + outcome.diagnostic.message
            )
        }

    private fun projectArea(document: BimDocument): Double =
        successfulProjection(document).wallRegions.sumOf { it.areaMm2 }

    /** Muro a unos 24° que llega a otro continuo: debe terminar en su cara. */
    @Test
    fun acuteStemStopsAtTheFaceOfTheContinuousWall() {
        val result = successfulProjection(
            documentForAxes(
                listOf(
                    Axis(0.0, -2_000.0, 0.0, 0.0, 150.0),
                    Axis(0.0, 0.0, 0.0, 2_000.0, 150.0),
                    Axis(0.0, 0.0, -1_000.0, 2_200.0, 150.0)
                )
            )
        )
        val stem = result.wallRegions.filter { BimWallId("axis-wall-2") in it.contributingWallIds }
        assertTrue(stem.isNotEmpty())
        assertTrue(stem.flatMap { it.outerRing }.all { it.xMm <= -75.0 + 1e-6 })
    }

    @Test
    fun crossingWallsArePartitionedWithExactContributorsAndNoDoubleArea() {
        val document = crossDocument()
        val result = successfulProjection(document)

        assertEquals(document.revision, result.sourceRevision)
        assertEquals(190_000.0, result.wallRegions.sumOf { it.areaMm2 }, 1e-6)
        // Un par continúa entero y los otros dos muros terminan en sus caras.
        assertTrue(result.wallRegions.all { it.contributingWallIds.size == 1 })

        val thick = successfulProjection(crossDocument(thicknessMm = 150.0))
        assertEquals(277_500.0, thick.wallRegions.sumOf { it.areaMm2 }, 1e-4)
        assertTrue(thick.wallRegions.all { it.contributingWallIds.size == 1 })
    }

    @Test
    fun projectionIsStableWhenWallInsertionOrderChanges() {
        val first = crossDocument()
        val second = crossDocument(reverseInsertion = true)
        val a = successfulProjection(first)
        val b = successfulProjection(second)
        assertEquals(a.wallRegions.size, b.wallRegions.size)
        assertEquals(
            a.wallRegions.map { it.contributingWallIds to it.areaMm2 },
            b.wallRegions.map { it.contributingWallIds to it.areaMm2 }
        )
    }

    @Test
    fun invalidSpaceContourIsRejectedBeforeDocumentPublication() {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("b"), levelId, BimPoint2(1_000.0, 1_000.0)),
            BimNode(BimNodeId("c"), levelId, BimPoint2(0.0, 1_000.0)),
            BimNode(BimNodeId("d"), levelId, BimPoint2(1_000.0, 0.0))
        )
        val walls = nodes.indices.map { index ->
            BimWall(
                BimWallId("edge-" + index), nodes[index].id,
                nodes[(index + 1) % nodes.size].id, levelId, 0.0, 100.0, 2_500.0
            )
        }
        val space = BimSpace(
            BimSpaceId("bowtie"), "Contorno inválido", levelId,
            nodes.map { it.id }, walls.map { it.id }, BimSpaceVerticalExtent.Unconnected(2_500.0)
        )
        val failure = assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(
                document,
                BimCommand.Batch(
                    nodes.map { BimCommand.PutNode(it) } +
                        walls.map { BimCommand.PutWall(it) } +
                        BimCommand.PutSpace(space)
                )
            )
        }
        assertTrue(failure.message.orEmpty().contains("SPACE_CONTOUR_INVALID"))
    }

    @Test
    fun unsplitCrossingAxesAreRejectedInsteadOfInferringConnectivity() {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("h-a"), levelId, BimPoint2(-500.0, 0.0)),
            BimNode(BimNodeId("h-b"), levelId, BimPoint2(500.0, 0.0)),
            BimNode(BimNodeId("v-a"), levelId, BimPoint2(0.0, -500.0)),
            BimNode(BimNodeId("v-b"), levelId, BimPoint2(0.0, 500.0))
        )
        val walls = listOf(
            BimWall(BimWallId("unsplit-h"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_700.0),
            BimWall(BimWallId("unsplit-v"), nodes[2].id, nodes[3].id, levelId, 0.0, 100.0, 2_700.0)
        )
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(
                document,
                BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
            )
        }
    }

    @Test
    fun lAndTJunctionsMatchIndependentRectangleAreaOracles() {
        val l = documentForAxes(listOf(
            Axis(0.0, 0.0, 1_000.0, 0.0, 150.0),
            Axis(1_000.0, 0.0, 1_000.0, 1_000.0, 150.0)
        ))
        val t = documentForAxes(listOf(
            Axis(-1_000.0, 0.0, 0.0, 0.0, 150.0),
            Axis(0.0, 0.0, 1_000.0, 0.0, 150.0),
            Axis(0.0, 0.0, 0.0, 1_000.0, 150.0)
        ))
        assertEquals(300_000.0, projectArea(l), 1e-4)
        assertEquals(438_750.0, projectArea(t), 1e-4)
    }

    @Test
    fun obliqueIntersectionMatchesAnalyticStripOracle() {
        val halfDiagonal = 707.1067811865476
        val document = documentForAxes(listOf(
            Axis(-1_000.0, 0.0, 0.0, 0.0, 150.0),
            Axis(0.0, 0.0, 1_000.0, 0.0, 150.0),
            Axis(-halfDiagonal, -halfDiagonal, 0.0, 0.0, 150.0),
            Axis(0.0, 0.0, halfDiagonal, halfDiagonal, 150.0)
        ))
        val projection = successfulProjection(document)
        val expectedOverlap = 22_500.0 / sin(Math.PI / 4.0)
        // El par continuo sigue entero y el otro termina en sus caras.
        assertEquals(600_000.0 - expectedOverlap, projection.wallRegions.sumOf { it.areaMm2 }, 1e-4)
        assertTrue(projection.wallRegions.all { it.contributingWallIds.size == 1 })
    }

    @Test
    fun threeWayJunctionRetainsExactThreeWallOwnership() {
        val diagonalY = 866.0254037844386
        val document = documentForAxes(listOf(
            Axis(-1_000.0, 0.0, 0.0, 0.0),
            Axis(0.0, 0.0, 1_000.0, 0.0),
            Axis(-500.0, -diagonalY, 0.0, 0.0),
            Axis(0.0, 0.0, 500.0, diagonalY),
            Axis(-500.0, diagonalY, 0.0, 0.0),
            Axis(0.0, 0.0, 500.0, -diagonalY)
        ))
        val projection = successfulProjection(document)
        val tripleArea = 2.0 * sqrt(3.0) * 2_500.0
        val pairArea = 10_000.0 / sin(Math.PI / 3.0)
        val expectedUnion = 600_000.0 - 3.0 * pairArea + tripleArea
        assertEquals(expectedUnion, projection.wallRegions.sumOf { it.areaMm2 }, 1e-3)
        assertTrue(projection.wallRegions.all { it.contributingWallIds.size == 1 })
    }

    @Test
    fun tresMurosHaciaUnMismoLadoCierranLaEsquinaExterior() {
        val projection = successfulProjection(documentForAxes(listOf(
            Axis(0.0, 0.0, -1_000.0, -1_000.0, 150.0),
            Axis(0.0, 0.0, 0.0, -1_000.0, 150.0),
            Axis(0.0, 0.0, 1_000.0, -1_000.0, 150.0)
        )))
        assertTrue(projection.wallRegions.all { it.contributingWallIds.size == 1 })
        // Inglete de los dos extremos (t · L) más el muro central por debajo de él.
        val corner = 150.0 * 2.0 * 1_000.0 * sqrt(2.0)
        val stem = 150_000.0 - 150.0 * 75.0 * sqrt(2.0) - 5_625.0
        assertEquals(corner + stem, projection.wallRegions.sumOf { it.areaMm2 }, 1e-4)
    }

    @Test
    fun oblicuoEnTeTerminaEnLaCaraDelMuroContinuo() {
        val projection = successfulProjection(documentForAxes(listOf(
            Axis(-1_000.0, 0.0, 0.0, 0.0, 150.0),
            Axis(0.0, 0.0, 1_000.0, 0.0, 150.0),
            Axis(0.0, 0.0, 1_000.0, 1_000.0, 150.0)
        )))
        assertTrue(projection.wallRegions.all { it.contributingWallIds.size == 1 })
        // Muro continuo más el brazo desde su cara (y = 75) hasta el testero.
        val stem = 150.0 * (1_000.0 * sqrt(2.0) - 75.0 * sqrt(2.0))
        assertEquals(300_000.0 + stem, projection.wallRegions.sumOf { it.areaMm2 }, 1e-4)
    }

    @Test
    fun trifurcationYUsesExactPlanarGroupFromKernel() {
        val axes = listOf(
            Axis(0.0, 0.0, 2_000.0, 0.0, 150.0),
            Axis(0.0, 0.0, -1_000.0, 1_732.0, 150.0),
            Axis(0.0, 0.0, -1_000.0, -1_732.0, 150.0)
        )
        val document = documentForAxes(axes)
        val projection = successfulProjection(document)
        val kernel = Bim3WallKernel.derive(document)
        val projectedArea = projection.wallRegions.sumOf { it.areaMm2 }
        val kernelArea = kernel.bands.sumOf { band -> band.cells.sumOf { it.areaMm2 } }
        val reversed = successfulProjection(documentForAxes(axes.reversed()))

        assertEquals(Bim3DerivationQuality.VALID, kernel.quality, kernel.diagnostics.toString())
        assertEquals(1, kernel.groupQualities.size)
        assertEquals(3, projection.wallRegions.flatMap { it.contributingWallIds }.distinct().size)
        // Cada brazo se corta por la línea del nodo al encuentro de sus caras.
        assertTrue(projection.wallRegions.all { it.contributingWallIds.size == 1 })
        assertEquals(kernelArea, projectedArea, 1e-4)
        assertEquals(
            projection.wallRegions.map { it.areaMm2 }.sorted(),
            reversed.wallRegions.map { it.areaMm2 }.sorted()
        )
    }

    @Test
    fun esquinaEnLCierraLaMuescaExterior() {
        val axes = listOf(
            Axis(0.0, 0.0, 2_000.0, 0.0, 150.0),
            Axis(0.0, 0.0, 0.0, 2_000.0, 150.0)
        )

        val projection = successfulProjection(documentForAxes(axes))

        // Unión limpia: espesor por la suma de las longitudes de eje.
        assertEquals(600_000.0, projection.wallRegions.sumOf { it.areaMm2 }, 1e-4)
        val points = projection.wallRegions.flatMap { it.outerRing }
        assertTrue(points.any { it.xMm == -75.0 && it.yMm == -75.0 })
    }

    @Test
    fun openingIsProjectedAsAHostRelativeMark() {
        val source = crossDocument()
        val opening = BimOpening(
            BimOpeningId("door-mark"), BimWallId("wall-a"), BimOpeningType.DOOR,
            100.0, 200.0, BimSillHeight.Defined(0.0), 2_100.0
        )
        val document = BimCommandProcessor.execute(source, BimCommand.PutOpening(opening)).document
        val mark = successfulProjection(document).openings.single()
        assertEquals(BimPoint2(-400.0, 0.0), mark.start)
        assertEquals(BimPoint2(-200.0, 0.0), mark.end)
    }

    @Test
    fun topologicallySeparateWallsAtDisjointHeightsRemainSeparateInPlan() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("stack-a0"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("stack-a1"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("stack-b0"), levelId, BimPoint2(0.0, 50.0)),
            BimNode(BimNodeId("stack-b1"), levelId, BimPoint2(1_000.0, 50.0))
        )
        val walls = listOf(
            BimWall(BimWallId("stack-a"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 500.0),
            BimWall(BimWallId("stack-b"), nodes[2].id, nodes[3].id, levelId, 500.0, 100.0, 500.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val projection = successfulProjection(document)
        val kernel = Bim3WallKernel.derive(document)

        assertEquals(Bim3DerivationQuality.VALID, kernel.quality, kernel.diagnostics.toString())
        assertEquals(2, projection.wallRegions.size)
        assertEquals(200_000.0, projection.wallRegions.sumOf { it.areaMm2 }, 1e-4)
        assertEquals(
            setOf(setOf(BimWallId("stack-a")), setOf(BimWallId("stack-b"))),
            projection.wallRegions.map { it.contributingWallIds.toSet() }.toSet()
        )
    }

    @Test
    fun missingLevelProducesTypedFailure() {
        val outcome = BimPlanProjector.project(BimDocument.empty(), BimLevelId("missing"))
        assertIs<BimProjectionOutcome.Failure>(outcome)
        assertEquals("PLAN_LEVEL_MISSING", (outcome as BimProjectionOutcome.Failure).diagnostic.code)
    }
}
