package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

class BimPlanProjectorTest {
    private data class Axis(val startX: Double, val startY: Double, val endX: Double, val endY: Double)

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
            BimWall(BimWallId("axis-wall-" + index), start.id, end.id, levelId, 0.0, 100.0, 2_700.0)
        }
        val commands = nodesByPoint.values.map { BimCommand.PutNode(it) } +
            walls.map { BimCommand.PutWall(it) }
        return BimCommandProcessor.execute(document, BimCommand.Batch(commands)).document
    }

    private fun successfulProjection(document: BimDocument): BimPlanProjection =
        (BimPlanProjector.project(document, document.levels().single().id) as? BimProjectionOutcome.Success)
            ?.projection ?: throw AssertionError("La proyección debía ser válida.")

    private fun projectArea(document: BimDocument): Double =
        successfulProjection(document).wallRegions.sumOf { it.areaMm2 }

    private fun crossDocument(reverseInsertion: Boolean = false): BimDocument {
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
            BimWall(BimWallId("wall-a"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_700.0),
            BimWall(BimWallId("wall-b"), nodes[1].id, nodes[2].id, levelId, 0.0, 100.0, 2_700.0),
            BimWall(BimWallId("wall-c"), nodes[3].id, nodes[1].id, levelId, 0.0, 100.0, 2_700.0),
            BimWall(BimWallId("wall-d"), nodes[1].id, nodes[4].id, levelId, 0.0, 100.0, 2_700.0)
        )
        val ordered = if (reverseInsertion) walls.reversed() else walls
        return BimCommandProcessor.execute(
            document,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + ordered.map { BimCommand.PutWall(it) })
        ).document
    }

    @Test
    fun crossingWallsArePartitionedWithExactContributorsAndNoDoubleArea() {
        val document = crossDocument()
        val result = assertIs<BimProjectionOutcome.Success>(
            BimPlanProjector.project(document, document.levels().single().id)
        ).projection

        assertEquals(document.revision, result.sourceRevision)
        assertEquals(190_000.0, result.wallRegions.sumOf { it.areaMm2 }, 1e-6)
        val shared = result.wallRegions.filter { it.contributingWallIds.size == 2 }
        assertEquals(4, shared.size)
        assertEquals(10_000.0, shared.sumOf { it.areaMm2 }, 1e-6)
        assertEquals(
            setOf(
                setOf(BimWallId("wall-a"), BimWallId("wall-c")),
                setOf(BimWallId("wall-a"), BimWallId("wall-d")),
                setOf(BimWallId("wall-b"), BimWallId("wall-c")),
                setOf(BimWallId("wall-b"), BimWallId("wall-d"))
            ),
            shared.map { it.contributingWallIds.toSet() }.toSet()
        )
    }

    @Test
    fun projectionIsStableWhenWallInsertionOrderChanges() {
        val first = crossDocument()
        val second = crossDocument(reverseInsertion = true)
        val a = assertIs<BimProjectionOutcome.Success>(
            BimPlanProjector.project(first, first.levels().single().id)
        ).projection
        val b = assertIs<BimProjectionOutcome.Success>(
            BimPlanProjector.project(second, second.levels().single().id)
        ).projection

        assertEquals(a.wallRegions.size, b.wallRegions.size)
        assertEquals(a.wallRegions.map { it.contributingWallIds to it.areaMm2 },
            b.wallRegions.map { it.contributingWallIds to it.areaMm2 })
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
                BimWallId("edge-" + index),
                nodes[index].id,
                nodes[(index + 1) % nodes.size].id,
                levelId, 0.0, 100.0, 2_500.0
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
    fun missingLevelProducesTypedFailure() {
        val outcome = BimPlanProjector.project(BimDocument.empty(), BimLevelId("missing"))
        assertIs<BimProjectionOutcome.Failure>(outcome)
        assertEquals("PLAN_LEVEL_MISSING", (outcome as BimProjectionOutcome.Failure).diagnostic.code)
    }
}
