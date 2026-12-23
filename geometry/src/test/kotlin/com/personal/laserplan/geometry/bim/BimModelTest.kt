package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BimModelTest {
    private fun wallDocument(
        level: BimLevel = BimDocument.empty().levels().single(),
        baseOffsetMm: Double = 0.0
    ): Pair<BimDocument, BimWallId> {
        val document = BimDocument.empty()
        val levelId = level.id
        val start = BimNode(BimNodeId("n-start"), levelId, BimPoint2(0.0, 0.0))
        val end = BimNode(BimNodeId("n-end"), levelId, BimPoint2(4_000.0, 0.0))
        val wall = BimWall(BimWallId("wall-1"), start.id, end.id, levelId, baseOffsetMm, 150.0, 2_800.0)
        val result = BimCommandProcessor.execute(
            document,
            BimCommand.Batch(listOf(
                BimCommand.PutLevel(level), BimCommand.PutNode(start),
                BimCommand.PutNode(end), BimCommand.PutWall(wall)
            ))
        )
        return result.document to wall.id
    }

    @Test
    fun documentIsImmutableAndWallPlanFootprintIsDerived() {
        val (document, wallId) = wallDocument()
        assertEquals(1L, document.revision)
        assertEquals(4_000.0, document.wallLengthMm(wallId))
        val footprint = document.wallFootprint(wallId)
        assertEquals(4, footprint.size)
        assertEquals(150.0, footprint.first().yMm - footprint.last().yMm)
        assertEquals(0, BimDocument.empty().walls().size)
        assertEquals(0L, BimDocument.empty().revision)
    }

    @Test
    fun openingIsBoundToHostAndSillIsRelativeToRealWallBase() {
        val (document, wallId) = wallDocument(baseOffsetMm = 250.0)
        val opening = BimOpening(
            BimOpeningId("window-1"), wallId, BimOpeningType.WINDOW,
            1_000.0, 1_200.0, BimSillHeight.Defined(900.0), 1_200.0
        )
        val updated = BimCommandProcessor.execute(document, BimCommand.PutOpening(opening)).document
        assertEquals(250.0, updated.wallBaseZMm(wallId))
        assertEquals(BimSillHeight.Defined(900.0), updated.opening(opening.id)?.sillHeightMm)
        assertEquals(1, updated.openings().size)
    }

    @Test
    fun newWindowRequiresExplicitSillAndDoorRequiresZeroSill() {
        val (document, wallId) = wallDocument()
        val unsetWindow = BimOpening(
            BimOpeningId("window-unset"), wallId, BimOpeningType.WINDOW,
            100.0, 900.0, BimSillHeight.Unset, 1_000.0
        )
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(document, BimCommand.PutOpening(unsetWindow))
        }
        val elevatedDoor = BimOpening(
            BimOpeningId("door-bad"), wallId, BimOpeningType.DOOR,
            100.0, 900.0, BimSillHeight.Defined(1.0), 2_000.0
        )
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(document, BimCommand.PutOpening(elevatedDoor))
        }
        assertEquals(0, document.openings().size)
    }

    @Test
    fun invalidBatchIsRejectedWithoutPublishingPartialChanges() {
        val document = BimDocument.empty()
        val orphanWall = BimWall(
            BimWallId("orphan"), BimNodeId("missing-a"), BimNodeId("missing-b"),
            document.levels().single().id, 0.0, 150.0, 2_700.0
        )
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(document, BimCommand.Batch(listOf(BimCommand.PutWall(orphanWall))))
        }
        assertEquals(0L, document.revision)
        assertTrue(document.walls().isEmpty())
    }

    @Test
    fun staleRevisionIsRejected() {
        val document = BimDocument.empty()
        val node = BimNode(BimNodeId("node"), document.levels().single().id, BimPoint2(0.0, 0.0))
        val next = BimCommandProcessor.execute(document, BimCommand.PutNode(node)).document
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(next, BimCommand.RemoveNode(node.id), expectedRevision = document.revision)
        }
    }

    @Test
    fun undoAndRedoCreateNewRevisionsAndPreserveIdentity() {
        val document = BimDocument.empty()
        val history = BimCommandHistory(document)
        val node = BimNode(BimNodeId("stable-node"), document.levels().single().id, BimPoint2(20.0, 30.0))
        history.execute(BimCommand.PutNode(node))
        assertEquals(1L, history.document.revision)
        assertEquals(node, history.document.node(node.id))
        val undone = history.undo()!!
        assertEquals(2L, undone.document.revision)
        assertNull(undone.document.node(node.id))
        assertNotEquals(document.revision, undone.document.revision)
        val redone = history.redo()!!
        assertEquals(3L, redone.document.revision)
        assertEquals(node, redone.document.node(node.id))
    }

    @Test
    fun sharedWallCanBoundTwoSpacesWithoutDuplicatingTheWallEntity() {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val nodes = listOf(
            BimNode(BimNodeId("a"), levelId, BimPoint2(0.0, 0.0)),
            BimNode(BimNodeId("b"), levelId, BimPoint2(2_000.0, 0.0)),
            BimNode(BimNodeId("c"), levelId, BimPoint2(2_000.0, 1_000.0)),
            BimNode(BimNodeId("d"), levelId, BimPoint2(0.0, 1_000.0)),
            BimNode(BimNodeId("e"), levelId, BimPoint2(4_000.0, 0.0)),
            BimNode(BimNodeId("f"), levelId, BimPoint2(4_000.0, 1_000.0))
        )
        val walls = listOf(
            BimWall(BimWallId("bottom-left"), nodes[0].id, nodes[1].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("shared"), nodes[1].id, nodes[2].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("top-left"), nodes[2].id, nodes[3].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("left"), nodes[3].id, nodes[0].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("bottom-right"), nodes[1].id, nodes[4].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("right"), nodes[4].id, nodes[5].id, levelId, 0.0, 150.0, 2_700.0),
            BimWall(BimWallId("top-right"), nodes[5].id, nodes[2].id, levelId, 0.0, 150.0, 2_700.0)
        )
        val left = BimSpace(
            BimSpaceId("space-left"), "Izquierda", levelId,
            listOf(nodes[0].id, nodes[1].id, nodes[2].id, nodes[3].id),
            listOf(BimWallId("bottom-left"), BimWallId("shared"), BimWallId("top-left"), BimWallId("left")),
            BimSpaceVerticalExtent.Unconnected(2_700.0)
        )
        val right = BimSpace(
            BimSpaceId("space-right"), "Derecha", levelId,
            listOf(nodes[1].id, nodes[4].id, nodes[5].id, nodes[2].id),
            listOf(BimWallId("bottom-right"), BimWallId("right"), BimWallId("top-right"), BimWallId("shared")),
            BimSpaceVerticalExtent.Unconnected(2_700.0)
        )
        val commands = nodes.map { BimCommand.PutNode(it) } +
            walls.map { BimCommand.PutWall(it) } +
            listOf(BimCommand.PutSpace(left), BimCommand.PutSpace(right))
        val result = BimCommandProcessor.execute(document, BimCommand.Batch(commands)).document
        assertEquals(7, result.walls().size)
        assertEquals(2, result.spaces().size)
        assertEquals(1, result.walls().count { it.id == BimWallId("shared") })
    }

    @Test
    fun draftingItemsRemainSeparateFromTopologicalNodes() {
        val document = BimDocument.empty()
        val levelId = document.levels().single().id
        val line = BimDraftingLine(
            BimDraftingId("guide"), levelId, BimPoint2(10.0, 10.0), BimPoint2(100.0, 10.0)
        )
        val updated = BimCommandProcessor.execute(document, BimCommand.PutDrafting(line)).document
        assertEquals(0, updated.nodes().size)
        assertEquals(1, updated.draftingItems().size)
    }
}
