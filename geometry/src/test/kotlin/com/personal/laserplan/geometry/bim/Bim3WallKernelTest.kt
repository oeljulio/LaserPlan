package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimJtsRegion
import com.personal.laserplan.geometry.jts.Bim3OverlayFailure

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Bim3WallKernelTest {
    private fun wallDocument(opening: BimOpening? = null): Pair<BimDocument, BimWallId> {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("kernel-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("kernel-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(
            BimWallId("kernel-wall"), start.id, end.id, levelId,
            0.0, 150.0, 2_800.0
        )
        val commands = mutableListOf<BimCommand>(
            BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)
        )
        if (opening != null) commands += BimCommand.PutOpening(opening)
        val document = BimCommandProcessor.execute(source, BimCommand.Batch(commands)).document
        return document to wall.id
    }


    @Test
    fun failedOverlayPartitionInvalidatesOnlyItsTopologyGroupAndNeverPublishesFallback() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a1"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("a2"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("b1"), levelId, BimPoint2(3_000.0, 0.0)),
            BimNode(BimNodeId("b2"), levelId, BimPoint2(4_000.0, 0.0))
        )
        val walls = listOf(
            BimWall(BimWallId("group-a"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("group-b"), nodes[2].id, nodes[3].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document
        val failingOverlay = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
            override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> {
                if (profiles.any { it.wallId.value == "group-a" }) {
                    throw Bim3OverlayFailure("synthetic overlay failure")
                }
                return BimPlanarOverlayAdapter.partition(profiles)
            }
        }

        val result = Bim3WallKernel.derive(document, failingOverlay)

        assertEquals(Bim3DerivationQuality.INVALID, result.quality)
        assertEquals(Bim3DerivationQuality.INVALID, result.groupQualities.single { it.topologyGroupId == "group-a" }.quality)
        assertEquals(Bim3DerivationQuality.VALID, result.groupQualities.single { it.topologyGroupId == "group-b" }.quality)
        assertEquals(listOf("group-b"), result.bands.single().cells.map { it.contributingWallIds.single().value })
        assertTrue(result.diagnostics.any { it.code == "OVERLAY_PARTITION_FAILED" })
        assertFalse(result.isValidForQuantities)
    }


    @Test
    fun failedOverlapCheckInvalidatesOnlyTheTwoGroupsInThatPair() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a1"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("a2"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("b1"), levelId, BimPoint2(0.0, 50.0)),
            BimNode(BimNodeId("b2"), levelId, BimPoint2(1_000.0, 50.0)),
            BimNode(BimNodeId("c1"), levelId, BimPoint2(4_000.0, 0.0)),
            BimNode(BimNodeId("c2"), levelId, BimPoint2(5_000.0, 0.0))
        )
        val walls = listOf(
            BimWall(BimWallId("group-a"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("group-b"), nodes[2].id, nodes[3].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("group-c"), nodes[4].id, nodes[5].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document
        var intersectionCalls = 0
        val failingOverlay = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
            override fun hasPositiveAreaOverlap(
                first: Bim3PlanarFaces, second: Bim3PlanarFaces
            ): Boolean {
                intersectionCalls++
                if (intersectionCalls == 1) throw Bim3OverlayFailure("synthetic overlap failure")
                return BimPlanarOverlayAdapter.hasPositiveAreaOverlap(first, second)
            }
        }

        val result = Bim3WallKernel.derive(document, failingOverlay)

        assertEquals(Bim3DerivationQuality.INVALID, result.groupQualities.single { it.topologyGroupId == "group-a" }.quality)
        assertEquals(Bim3DerivationQuality.INVALID, result.groupQualities.single { it.topologyGroupId == "group-b" }.quality)
        assertEquals(Bim3DerivationQuality.VALID, result.groupQualities.single { it.topologyGroupId == "group-c" }.quality)
        assertTrue(result.diagnostics.any { it.code == "OVERLAY_GROUP_OVERLAP_CHECK_FAILED" })
        assertFalse(result.isValidForQuantities)
    }

    @Test
    fun failedConnectivityCheckInvalidatesOnlyItsGroupAndOmitsItsComponents() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a1"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("shared"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("a2"), levelId, BimPoint2(2_000.0, 0.0)),
            BimNode(BimNodeId("b1"), levelId, BimPoint2(4_000.0, 0.0)),
            BimNode(BimNodeId("b2"), levelId, BimPoint2(5_000.0, 0.0))
        )
        val walls = listOf(
            BimWall(BimWallId("group-a1"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("group-a2"), nodes[1].id, nodes[2].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("group-b"), nodes[3].id, nodes[4].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document
        val failingOverlay = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
            override fun hasPositiveLengthBoundaryIntersection(
                first: Bim3PlanarFaces, second: Bim3PlanarFaces
            ): Boolean = throw Bim3OverlayFailure("synthetic connectivity failure")
        }

        val result = Bim3WallKernel.derive(document, failingOverlay)

        assertEquals(Bim3DerivationQuality.INVALID, result.groupQualities.single { it.topologyGroupId == "group-a1" }.quality)
        assertEquals(Bim3DerivationQuality.VALID, result.groupQualities.single { it.topologyGroupId == "group-b" }.quality)
        assertEquals(1, result.connectedComponents.size)
        assertEquals(listOf("group-b"), result.connectedComponents.single().cells.map { ref ->
            result.bands[ref.bandIndex].cells[ref.cellIndex].topologyGroupId
        }.distinct())
        assertTrue(result.diagnostics.any { it.code == "OVERLAY_CONNECTIVITY_CHECK_FAILED" })
    }

    @Test
    fun programmingRuntimeFailuresAreNotMisclassifiedAsOverlayFailures() {
        val (document, _) = wallDocument()
        val failingOverlay = object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
            override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> {
                throw IllegalStateException("programming error")
            }
        }

        kotlin.test.assertFailsWith<IllegalStateException> {
            Bim3WallKernel.derive(document, failingOverlay)
        }
    }

    @Test
    fun isolatedWallProducesOneVerticalBandAndPartitionMeasure() {
        val (document, _) = wallDocument()
        val result = Bim3WallKernel.derive(document)

        assertFalse(result.isValidForQuantities)
        assertEquals(document.id, result.documentId)
        assertEquals(document.revision, result.sourceRevision)
        assertEquals(1, result.bands.size)
        assertEquals(600_000.0, result.bands.single().cells.single().areaMm2)
        assertEquals(1_680_000_000.0, result.partitionedMeasureMm3)
        assertEquals(1, result.connectedComponents.size)
        assertEquals(1, result.connectedComponents.single().cells.size)
    }

    @Test
    fun definedDoorCutsOnlyItsHostAndSplitsTheVerticalBands() {
        val opening = BimOpening(
            BimOpeningId("kernel-door"), BimWallId("kernel-wall"),
            BimOpeningType.DOOR, 1_000.0, 1_000.0,
            BimSillHeight.Defined(0.0), 2_100.0
        )
        val (document, _) = wallDocument(opening)
        val result = Bim3WallKernel.derive(document)

        assertEquals(2, result.bands.size)
        assertEquals(Bim3ZBand(0.0, 2_100.0), result.bands[0].interval)
        assertEquals(Bim3ZBand(2_100.0, 2_800.0), result.bands[1].interval)
        assertEquals(2, result.bands[0].cells.size)
        assertEquals(450_000.0, result.bands[0].cells.sumOf { it.areaMm2 })
        assertEquals(600_000.0, result.bands[1].cells.sumOf { it.areaMm2 })
        assertEquals(1_365_000_000.0, result.partitionedMeasureMm3)
        assertEquals(1, result.connectedComponents.size)
        assertEquals(3, result.connectedComponents.single().cells.size)
        assertFalse(result.isValidForQuantities)
    }

    @Test
    fun fullHeightOpeningLeavesTwoDisconnectedPrismaticComponents() {
        val opening = BimOpening(
            BimOpeningId("full-height-opening"), BimWallId("kernel-wall"),
            BimOpeningType.WINDOW, 1_000.0, 1_000.0,
            BimSillHeight.Defined(0.0), 2_800.0
        )
        val (document, _) = wallDocument(opening)
        val result = Bim3WallKernel.derive(document)

        assertEquals(1, result.bands.size)
        assertEquals(2, result.bands.single().cells.size)
        assertEquals(2, result.connectedComponents.size)
        assertTrue(result.connectedComponents.all { it.cells.size == 1 })
    }

    @Test
    fun pointOnlyContactDoesNotConnectPrismaticComponents() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("b"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("c"), levelId, BimPoint2(1_075.0, 75.0)),
            BimNode(BimNodeId("d"), levelId, BimPoint2(1_075.0, 500.0))
        )
        val walls = listOf(
            BimWall(BimWallId("first"), nodes[0].id, nodes[1].id, levelId, 0.0, 150.0, 2_800.0),
            BimWall(BimWallId("second"), nodes[2].id, nodes[3].id, levelId, 0.0, 150.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)
        assertEquals(2, result.bands.single().cells.size)
        assertEquals(2, result.connectedComponents.size)
    }

    @Test
    fun positiveLengthContactConnectsPrismsWithinOneBand() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("b"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("c"), levelId, BimPoint2(2_000.0, 0.0))
        )
        val walls = listOf(
            BimWall(BimWallId("first"), nodes[0].id, nodes[1].id, levelId, 0.0, 150.0, 2_800.0),
            BimWall(BimWallId("second"), nodes[1].id, nodes[2].id, levelId, 0.0, 150.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)
        assertEquals(2, result.bands.single().cells.size)
        assertEquals(1, result.connectedComponents.size)
        assertEquals(2, result.connectedComponents.single().cells.size)
    }


    @Test
    fun disconnectedGroupsThatOverlapRemainSeparateAndAreDiagnosed() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        // Ejes paralelos independientes: sus huellas de 100 mm se solapan
        // 50 mm, pero no existe intersección de ejes ni nodo compartido.
        val nodes = listOf(
            BimNode(BimNodeId("first-start"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("first-end"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("second-start"), levelId, BimPoint2(0.0, 50.0)),
            BimNode(BimNodeId("second-end"), levelId, BimPoint2(1_000.0, 50.0))
        )
        val walls = listOf(
            BimWall(BimWallId("first"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("second"), nodes[2].id, nodes[3].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)

        assertEquals(2, result.bands.single().cells.size)
        assertEquals(2, result.connectedComponents.size)
        assertTrue(result.diagnostics.any {
            it.code == "DISCONNECTED_GROUP_OVERLAP" &&
                "first" in it.elementIds && "second" in it.elementIds
        })
        assertEquals(Bim3DerivationQuality.INVALID, result.quality)
        assertEquals(
            setOf(Bim3DerivationQuality.INVALID),
            result.groupQualities.map { it.quality }.toSet()
        )
        assertTrue(result.groupQualities.all {
            "DISCONNECTED_GROUP_OVERLAP" in it.diagnosticCodes
        })
        assertFalse(result.isValidForQuantities)
    }

    @Test
    fun anotherWallInsideOpeningIsPreservedAndReportedAsOcclusion() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val hostStart = BimNode(BimNodeId("host-start"), levelId, BimPoint2(0.0, 0.0))
        val shared = BimNode(BimNodeId("shared-junction"), levelId, BimPoint2(1_500.0, 0.0))
        val otherEnd = BimNode(BimNodeId("occluding-end"), levelId, BimPoint2(1_500.0, 500.0))
        val hostWall = BimWall(
            BimWallId("kernel-wall"), hostStart.id, shared.id, levelId,
            0.0, 150.0, 2_800.0
        )
        val otherWall = BimWall(
            BimWallId("occluding-wall"), shared.id, otherEnd.id, levelId,
            0.0, 100.0, 2_800.0
        )
        val opening = BimOpening(
            BimOpeningId("kernel-door"), hostWall.id,
            BimOpeningType.DOOR, 1_000.0, 500.0,
            BimSillHeight.Defined(0.0), 2_100.0
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(listOf(
                BimCommand.PutNode(hostStart),
                BimCommand.PutNode(shared),
                BimCommand.PutNode(otherEnd),
                BimCommand.PutWall(hostWall),
                BimCommand.PutWall(otherWall),
                BimCommand.PutOpening(opening)
            ))
        ).document

        val result = Bim3WallKernel.derive(document)
        val lowerBand = result.bands.first { it.interval == Bim3ZBand(0.0, 2_100.0) }

        assertTrue(result.diagnostics.any {
            it.code == "OPENING_PARTIALLY_OCCLUDED" && otherWall.id.value in it.elementIds
        })
        assertTrue(lowerBand.cells.any { otherWall.id in it.contributingWallIds })
        assertFalse(result.isValidForQuantities)
    }

    @Test
    fun unsetLegacyWindowIsPreservedButMakesQuantityResultDegraded() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val start = BimNode(BimNodeId("kernel-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("kernel-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("kernel-wall"), start.id, end.id, levelId, 0.0, 150.0, 2_800.0)
        val legacyWindow = BimOpening(
            BimOpeningId("legacy-window"), wall.id, BimOpeningType.WINDOW,
            1_000.0, 1_000.0, BimSillHeight.Unset, 1_200.0
        )
        // Unset es un estado heredado: se reconstruye el agregado como al decodificar
        // un archivo antiguo; el comando de alta actual debe seguir rechazándolo.
        val current = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(listOf(
                BimCommand.PutNode(start), BimCommand.PutNode(end), BimCommand.PutWall(wall)
            ))
        ).document
        val document = BimDocument(
            current.id, current.name, current.revision,
            current.levels().associateBy { it.id },
            current.nodes().associateBy { it.id },
            current.walls().associateBy { it.id },
            mapOf(legacyWindow.id to legacyWindow),
            current.spaces().associateBy { it.id },
            current.documentation().associateBy { it.id },
            current.draftingItems().associateBy { it.id }
        )

        val result = Bim3WallKernel.derive(document)
        assertFalse(result.isValidForQuantities)
        assertEquals("OPENING_SILL_UNSET", result.diagnostics.single().code)
        assertEquals(600_000.0, result.bands.single().cells.single().areaMm2)
    }

    @Test
    fun perpendicularWallsSharingAnExplicitNodeProduceOneAttributedConnectedUnion() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("l-start"), levelId, BimPoint2(-1_000.0, 0.0)),
            BimNode(BimNodeId("l-junction"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("l-end"), levelId, BimPoint2(0.0, 1_000.0))
        )
        val walls = listOf(
            BimWall(BimWallId("horizontal"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("vertical"), nodes[1].id, nodes[2].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)
        val cells = result.bands.single().cells

        assertEquals(1, result.bands.size)
        // Inglete: una celda por muro, sin región compartida.
        assertEquals(2, cells.size)
        assertEquals(200_000.0, cells.sumOf { it.areaMm2 })
        assertTrue(cells.all { it.contributingWallIds.size == 1 })
        assertEquals(1, result.connectedComponents.size)
        assertEquals(2, result.connectedComponents.single().cells.size)
        assertTrue(result.diagnostics.none { it.code == "DISCONNECTED_GROUP_OVERLAP" })
    }

    @Test
    fun derivationDoesNotMutateSourceDocument() {
        val (document, _) = wallDocument()
        val before = document.revision
        Bim3WallKernel.derive(document)
        assertEquals(before, document.revision)
        assertTrue(document.walls().isNotEmpty())
    }

    @Test
    fun tJunctionPreservesAllOwnersAndOneConnectedTopologyGroup() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val center = BimNode(BimNodeId("t-center"), levelId, BimPoint2(0.0, 0.0))
        val nodes = listOf(
            center,
            BimNode(BimNodeId("t-left"), levelId, BimPoint2(-1_000.0, 0.0)),
            BimNode(BimNodeId("t-right"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("t-up"), levelId, BimPoint2(0.0, 1_000.0))
        )
        val walls = listOf(
            BimWall(BimWallId("t-left-wall"), nodes[1].id, center.id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("t-right-wall"), center.id, nodes[2].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("t-stem-wall"), center.id, nodes[3].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)
        val cells = result.bands.single().cells
        val representedOwners = cells.flatMap { it.contributingWallIds }.toSet()

        assertEquals(walls.map { it.id }.toSet(), representedOwners)
        assertEquals(1, cells.map { it.topologyGroupId }.distinct().size)
        assertEquals(295_000.0, cells.sumOf { it.areaMm2 })
        assertEquals(1, result.connectedComponents.size)
        assertEquals(cells.size, result.connectedComponents.single().cells.size)
        assertTrue(result.diagnostics.none { it.code == "DISCONNECTED_GROUP_OVERLAP" })
    }

    @Test
    fun fourWayJunctionPreservesFourOwnersWithoutDoubleCountingArea() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val center = BimNode(BimNodeId("cross-center"), levelId, BimPoint2(0.0, 0.0))
        val nodes = listOf(
            center,
            BimNode(BimNodeId("cross-left"), levelId, BimPoint2(-1_000.0, 0.0)),
            BimNode(BimNodeId("cross-right"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("cross-down"), levelId, BimPoint2(0.0, -1_000.0)),
            BimNode(BimNodeId("cross-up"), levelId, BimPoint2(0.0, 1_000.0))
        )
        val walls = listOf(
            BimWall(BimWallId("cross-left-wall"), nodes[1].id, center.id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("cross-right-wall"), center.id, nodes[2].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("cross-down-wall"), nodes[3].id, center.id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("cross-up-wall"), center.id, nodes[4].id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)
        val cells = result.bands.single().cells
        assertTrue(cells.isNotEmpty(), result.diagnostics.joinToString { "${it.code}: ${it.message}" })

        assertEquals(
            walls.map { it.id }.toSet(), cells.flatMap { it.contributingWallIds }.toSet(),
            result.diagnostics.joinToString { "${it.code}: ${it.message}" }
        )
        assertEquals(390_000.0, cells.sumOf { it.areaMm2 })
        assertEquals(1, cells.map { it.topologyGroupId }.distinct().size)
        assertEquals(1, result.connectedComponents.size)
        assertEquals(cells.size, result.connectedComponents.single().cells.size)
    }

    @Test
    fun obliqueJunctionKeepsExplicitTopologyAndCompleteOwnerAttribution() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val center = BimNode(BimNodeId("oblique-center"), levelId, BimPoint2(0.0, 0.0))
        val nodes = listOf(
            center,
            BimNode(BimNodeId("oblique-east"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("oblique-north"), levelId, BimPoint2(0.0, 1_000.0)),
            BimNode(BimNodeId("oblique-southwest"), levelId, BimPoint2(-1_000.0, -1_000.0))
        )
        val walls = listOf(
            BimWall(BimWallId("oblique-east-wall"), center.id, nodes[1].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("oblique-north-wall"), center.id, nodes[2].id, levelId, 0.0, 100.0, 2_800.0),
            BimWall(BimWallId("oblique-diagonal-wall"), nodes[3].id, center.id, levelId, 0.0, 100.0, 2_800.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)
        val cells = result.bands.single().cells

        assertEquals(
            walls.map { it.id }.toSet(), cells.flatMap { it.contributingWallIds }.toSet(),
            result.diagnostics.joinToString { "${it.code}: ${it.message}" }
        )
        assertEquals(1, cells.map { it.topologyGroupId }.distinct().size)
        assertTrue(cells.all { it.areaMm2 > 0.0 && it.areaMm2.isFinite() })
        assertEquals(1, result.connectedComponents.size)
        assertEquals(cells.size, result.connectedComponents.single().cells.size)
        assertTrue(result.diagnostics.none { it.code == "DISCONNECTED_GROUP_OVERLAP" })
    }


    /** Oráculo independiente del kernel: área de intersección calculada por JTS. */
    private fun jtsIntersectionArea(
        firstOuter: List<BimPoint2>, firstHoles: List<List<BimPoint2>>,
        secondOuter: List<BimPoint2>, secondHoles: List<List<BimPoint2>>
    ): Double {
        val factory = org.locationtech.jts.geom.GeometryFactory()
        fun ring(points: List<BimPoint2>) = factory.createLinearRing(
            (points + points.first()).map { org.locationtech.jts.geom.Coordinate(it.xMm, it.yMm) }.toTypedArray()
        )
        fun polygon(outer: List<BimPoint2>, holes: List<List<BimPoint2>>) =
            factory.createPolygon(ring(outer), holes.map(::ring).toTypedArray())
        return polygon(firstOuter, firstHoles).intersection(polygon(secondOuter, secondHoles)).area
    }

    @Test
    fun verticallyAdjacentPrismsWithPositiveXYInterfaceConnectAcrossBands() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val shared = BimNode(BimNodeId("stack-shared"), levelId, BimPoint2(0.0, 0.0))
        val firstEnd = BimNode(BimNodeId("stack-first-end"), levelId, BimPoint2(-1_000.0, 0.0))
        val secondEnd = BimNode(BimNodeId("stack-second-end"), levelId, BimPoint2(0.0, 1_000.0))
        val walls = listOf(
            BimWall(BimWallId("stack-lower"), firstEnd.id, shared.id, levelId, 0.0, 100.0, 1_400.0),
            BimWall(BimWallId("stack-upper"), shared.id, secondEnd.id, levelId, 1_400.0, 100.0, 1_400.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(
                listOf(
                    BimCommand.PutNode(shared),
                    BimCommand.PutNode(firstEnd),
                    BimCommand.PutNode(secondEnd)
                ) + walls.map { BimCommand.PutWall(it) }
            )
        ).document

        val result = Bim3WallKernel.derive(document)

        assertEquals(2, result.bands.size)
        assertEquals(Bim3ZBand(0.0, 1_400.0), result.bands[0].interval)
        assertEquals(Bim3ZBand(1_400.0, 2_800.0), result.bands[1].interval)
        assertTrue(result.bands.all { it.cells.size == 1 })
        assertTrue(
            jtsIntersectionArea(
                result.bands[0].cells.single().outerRing,
                result.bands[0].cells.single().innerRings,
                result.bands[1].cells.single().outerRing,
                result.bands[1].cells.single().innerRings
            ) > 0.0
        )
        assertEquals(1, result.connectedComponents.size)
        assertEquals(2, result.connectedComponents.single().cells.size)
    }

    @Test
    fun verticallyAdjacentPrismsWithOnlyLineXYContactRemainSeparate() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val shared = BimNode(BimNodeId("stack-line-shared"), levelId, BimPoint2(0.0, 0.0))
        val firstEnd = BimNode(BimNodeId("stack-line-first"), levelId, BimPoint2(-1_000.0, 0.0))
        val secondEnd = BimNode(BimNodeId("stack-line-second"), levelId, BimPoint2(1_000.0, 0.0))
        val walls = listOf(
            BimWall(BimWallId("stack-line-lower"), firstEnd.id, shared.id, levelId, 0.0, 100.0, 1_400.0),
            BimWall(BimWallId("stack-line-upper"), shared.id, secondEnd.id, levelId, 1_400.0, 100.0, 1_400.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(
                listOf(
                    BimCommand.PutNode(shared),
                    BimCommand.PutNode(firstEnd),
                    BimCommand.PutNode(secondEnd)
                ) + walls.map { BimCommand.PutWall(it) }
            )
        ).document

        val result = Bim3WallKernel.derive(document)

        assertEquals(2, result.bands.size)
        assertEquals(2, result.connectedComponents.size)
        assertTrue(result.connectedComponents.all { it.cells.size == 1 })
        assertEquals(
            0.0,
            jtsIntersectionArea(
                result.bands[0].cells.single().outerRing,
                result.bands[0].cells.single().innerRings,
                result.bands[1].cells.single().outerRing,
                result.bands[1].cells.single().innerRings
            )
        )
    }



    @Test
    fun windowBandsPreserveExactSymmetricDifferenceAtHorizontalInterfaces() {
        val opening = BimOpening(
            BimOpeningId("kernel-window"), BimWallId("kernel-wall"),
            BimOpeningType.WINDOW, 1_000.0, 1_000.0,
            BimSillHeight.Defined(900.0), 1_200.0
        )
        val (document, _) = wallDocument(opening)
        val result = Bim3WallKernel.derive(document)

        assertEquals(
            listOf(
                Bim3ZBand(0.0, 900.0),
                Bim3ZBand(900.0, 2_100.0),
                Bim3ZBand(2_100.0, 2_800.0)
            ),
            result.bands.map { it.interval }
        )
        val lower = result.bands[0].cells.single()
        val middle = result.bands[1].cells
        val upper = result.bands[2].cells.single()
        val middleArea = middle.sumOf { it.areaMm2 }
        assertEquals(600_000.0, lower.areaMm2)
        assertEquals(450_000.0, middleArea)
        assertEquals(600_000.0, upper.areaMm2)
        assertEquals(2, middle.size)

        val lowerMiddleIntersection = middle.sumOf { cell ->
            jtsIntersectionArea(
                lower.outerRing, lower.innerRings, cell.outerRing, cell.innerRings
            )
        }
        val middleUpperIntersection = middle.sumOf { cell ->
            jtsIntersectionArea(
                cell.outerRing, cell.innerRings, upper.outerRing, upper.innerRings
            )
        }
        assertEquals(450_000.0, lowerMiddleIntersection)
        assertEquals(450_000.0, middleUpperIntersection)

        // |P △ Q| = |P| + |Q| - 2|P ∩ Q|: el vacío del hueco
        // permanece como escalón expuesto, sin crear una interfaz interna.
        assertEquals(
            150_000.0,
            lower.areaMm2 + middleArea - 2.0 * lowerMiddleIntersection
        )
        assertEquals(
            150_000.0,
            upper.areaMm2 + middleArea - 2.0 * middleUpperIntersection
        )
        assertEquals(1, result.connectedComponents.size)
        assertEquals(4, result.connectedComponents.single().cells.size)
        assertFalse(result.isValidForQuantities)
    }

    @Test
    fun distinctNearbyZBoundariesAreNeverMergedByTolerance() {
        val source = BimDocument.empty()
        val levelId = source.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("near-z-a"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("near-z-b"), levelId, BimPoint2(1_000.0, 0.0)),
            BimNode(BimNodeId("near-z-c"), levelId, BimPoint2(2_000.0, 0.0)),
            BimNode(BimNodeId("near-z-d"), levelId, BimPoint2(3_000.0, 0.0))
        )
        val walls = listOf(
            BimWall(BimWallId("near-z-first"), nodes[0].id, nodes[1].id, levelId, 0.0, 100.0, 100.0),
            BimWall(BimWallId("near-z-second"), nodes[2].id, nodes[3].id, levelId, 0.00005, 100.0, 100.0)
        )
        val document = BimCommandProcessor.execute(
            source,
            BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) })
        ).document

        val result = Bim3WallKernel.derive(document)

        assertEquals(
            listOf(
                Bim3ZBand(0.0, 0.00005),
                Bim3ZBand(0.00005, 100.0),
                Bim3ZBand(100.0, 100.00005)
            ),
            result.bands.map { it.interval }
        )
        assertEquals(1, result.bands[0].cells.size)
        assertEquals(2, result.bands[1].cells.size)
        assertEquals(1, result.bands[2].cells.size)
        assertEquals(
            0.00005,
            result.bands[0].interval.topMm - result.bands[0].interval.bottomMm,
            1e-14
        )
        assertEquals(
            0.00005,
            result.bands[2].interval.topMm - result.bands[2].interval.bottomMm,
            1e-14
        )
        assertFalse(result.isValidForQuantities)
    }

}
