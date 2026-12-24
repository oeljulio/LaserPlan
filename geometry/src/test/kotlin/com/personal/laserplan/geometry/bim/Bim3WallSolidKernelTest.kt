package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Bim3WallSolidKernelTest {
    private fun wallDocument(opening: BimOpening? = null): BimDocument {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("solid-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("solid-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("solid-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val commands = mutableListOf<BimCommand>(
            BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)
        )
        if (opening != null) commands += BimCommand.PutOpening(opening)
        return BimCommandProcessor.execute(source, BimCommand.Batch(commands)).document
    }

    @Test
    fun isolatedWallProducesClosedSixFaceBoundary() {
        val document = wallDocument()
        val planar = Bim3WallKernel.derive(document)
        val solids = Bim3WallSolidKernel.derive(planar)

        assertEquals(Bim3DerivationQuality.DEGRADED, solids.quality)
        assertEquals(1, solids.bodies.size)
        val body = solids.bodies.single()
        assertTrue(body.hasClosedOrientedEdgeIncidence)
        assertTrue(body.hasSingleCycleVertexLinks)
        assertFalse(body.isClosedManifold)
        assertEquals(Bim3DerivationQuality.DEGRADED, body.quality)
        assertEquals(6, body.faces.size)
        assertEquals(12, body.undirectedEdgeCount)
    }

    @Test
    fun windowOpeningProducesClosedBoundaryWithTwoExposedHorizontalReturns() {
        val documentId = BimOpeningId("solid-window")
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("window-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("window-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("window-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val opening = BimOpening(
            documentId, wall.id, BimOpeningType.WINDOW,
            1_000.0, 1_200.0, BimSillHeight.Defined(900.0), 1_200.0
        )
        val document = BimCommandProcessor.execute(
            source, BimCommand.Batch(listOf(
                BimCommand.PutNode(start), BimCommand.PutNode(end),
                BimCommand.PutWall(wall), BimCommand.PutOpening(opening)
            ))
        ).document

        val solids = Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))

        assertEquals(Bim3DerivationQuality.DEGRADED, solids.quality)
        assertEquals(1, solids.bodies.size)
        val body = solids.bodies.single()
        assertTrue(body.hasClosedOrientedEdgeIncidence)
        assertTrue(body.hasSingleCycleVertexLinks)
        assertFalse(body.isClosedManifold)
        assertTrue(body.faces.any { it.kind == Bim3SolidFaceKind.HORIZONTAL_POSITIVE_Z })
        assertTrue(body.faces.any { it.kind == Bim3SolidFaceKind.HORIZONTAL_NEGATIVE_Z })
    }

    @Test
    fun legacyUnsetOpeningDoesNotPublishAValidSolidBody() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("legacy-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("legacy-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("legacy-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val opening = BimOpening(
            BimOpeningId("legacy-opening"), wall.id, BimOpeningType.WINDOW,
            1_000.0, 1_200.0, BimSillHeight.Unset, 1_200.0
        )
        val document = BimCommandProcessor.execute(
            source, BimCommand.Batch(listOf(
                BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)
            ))
        ).document.let { current ->
            BimDocument(
                current.id, current.name, current.revision,
                current.levels().associateBy { it.id },
                current.nodes().associateBy { it.id },
                current.walls().associateBy { it.id },
                mapOf(opening.id to opening),
                current.spaces().associateBy { it.id },
                current.documentation().associateBy { it.id },
                current.draftingItems().associateBy { it.id }
            )
        }

        val solids = Bim3WallSolidKernel.derive(Bim3WallKernel.derive(document))
        assertEquals(Bim3DerivationQuality.DEGRADED, solids.quality)
        assertFalse(solids.bodies.single().isClosedManifold)
    }
}
