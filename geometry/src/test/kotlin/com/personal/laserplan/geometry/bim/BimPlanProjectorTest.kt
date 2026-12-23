package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class BimPlanProjectorTest {
    private fun crossDocument(reverseInsertion: Boolean = false): BimDocument {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("h-start"), levelId, BimPoint2(-500.0, 0.0)),
            BimNode(BimNodeId("h-end"), levelId, BimPoint2(500.0, 0.0)),
            BimNode(BimNodeId("v-start"), levelId, BimPoint2(0.0, -500.0)),
            BimNode(BimNodeId("v-end"), levelId, BimPoint2(0.0, 500.0))
        )
        val walls = listOf(
            BimWall(BimWallId("wall-a"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_700.0),
            BimWall(BimWallId("wall-b"), nodes[2].id, nodes[3].id, levelId, 0.0, 100.0, 2_700.0)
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
        val shared = result.wallRegions.single { it.contributingWallIds.size == 2 }
        assertEquals(10_000.0, shared.areaMm2, 1e-6)
        assertEquals(listOf(BimWallId("wall-a"), BimWallId("wall-b")), shared.contributingWallIds)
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
    fun invalidSpaceContourReturnsFailureInsteadOfPublishingPartialProjection() {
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
        val invalid = BimCommandProcessor.execute(
            document,
            BimCommand.Batch(
                nodes.map { BimCommand.PutNode(it) } +
                    walls.map { BimCommand.PutWall(it) } +
                    BimCommand.PutSpace(space)
            )
        ).document

        val outcome = BimPlanProjector.project(invalid, levelId)
        assertIs<BimProjectionOutcome.Failure>(outcome)
        assertTrue((outcome as BimProjectionOutcome.Failure).diagnostic.message.isNotBlank())
    }

    @Test
    fun missingLevelProducesTypedFailure() {
        val outcome = BimPlanProjector.project(BimDocument.empty(), BimLevelId("missing"))
        assertIs<BimProjectionOutcome.Failure>(outcome)
        assertEquals("PLAN_LEVEL_MISSING", (outcome as BimProjectionOutcome.Failure).diagnostic.code)
    }
}
