package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

/** Pruebas de comandos BIM usados por el editor 2D. */
class BimWallEditorCommandsTest {
    @Test
    fun createAddsWallAndTwoSemanticNodesInOneRevision() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val creation = BimWallEditorCommands.create(
            document, level.id, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0)
        )
        val result = BimCommandProcessor.execute(document, creation.command)
        assertEquals(1L, result.document.revision)
        assertEquals(1, result.document.walls().size)
        assertEquals(2, result.document.nodes().size)
        assertEquals(4000.0, result.document.wallLengthMm(creation.wallId))
    }

    @Test
    fun explicitlySelectedNodeIsReusedWithoutCreatingDuplicate() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val node = BimNode(BimNodeId.generate(), level.id, BimPoint2(0.0, 0.0))
        val withNode = BimCommandProcessor.execute(document, BimCommand.PutNode(node)).document
        val creation = BimWallEditorCommands.create(
            withNode, level.id, node.position, BimPoint2(2000.0, 0.0), startNodeId = node.id
        )
        val result = BimCommandProcessor.execute(withNode, creation.command)
        assertEquals(2, result.document.nodes().size)
        assertEquals(node.id, result.document.wall(creation.wallId)?.startNodeId)
    }

    @Test
    fun unsharedCrossingIsRejectedByBimValidator() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val first = BimWallEditorCommands.create(
            document, level.id, BimPoint2(-1000.0, 0.0), BimPoint2(1000.0, 0.0)
        )
        val firstDocument = BimCommandProcessor.execute(document, first.command).document
        val crossing = BimWallEditorCommands.create(
            firstDocument, level.id, BimPoint2(0.0, -1000.0), BimPoint2(0.0, 1000.0)
        )
        assertFailsWith<BimModelException> {
            BimCommandProcessor.execute(firstDocument, crossing.command)
        }
    }

    @Test
    fun lengthEditChangesOnlyAnUnsharedEndpoint() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val creation = BimWallEditorCommands.create(
            document, level.id, BimPoint2(0.0, 0.0), BimPoint2(2000.0, 0.0)
        )
        val created = BimCommandProcessor.execute(document, creation.command).document
        val command = BimWallEditorCommands.updateProperties(created, creation.wallId, 3500.0, 200.0, 2700.0)
        val updated = BimCommandProcessor.execute(created, command).document
        assertEquals(3500.0, updated.wallLengthMm(creation.wallId))
        assertEquals(200.0, updated.wall(creation.wallId)?.thicknessMm)
        assertEquals(2700.0, updated.wall(creation.wallId)?.heightMm)
        assertNotEquals(created.revision, updated.revision)
    }

    @Test
    fun lengthEditRejectsASharedEndpoint() {
        val document = BimDocument.empty()
        val level = document.levels().single()
        val a = BimNode(BimNodeId.generate(), level.id, BimPoint2(0.0, 0.0))
        val b = BimNode(BimNodeId.generate(), level.id, BimPoint2(1000.0, 0.0))
        val c = BimNode(BimNodeId.generate(), level.id, BimPoint2(1000.0, 1000.0))
        val setup = BimCommand.Batch(
            listOf(
                BimCommand.PutNode(a), BimCommand.PutNode(b), BimCommand.PutNode(c),
                BimCommand.PutWall(BimWall(BimWallId.generate(), a.id, b.id, level.id, 0.0, 150.0, 2500.0)),
                BimCommand.PutWall(BimWall(BimWallId.generate(), b.id, c.id, level.id, 0.0, 150.0, 2500.0))
            )
        )
        val connected = BimCommandProcessor.execute(document, setup).document
        val firstWall = connected.walls().first { it.startNodeId == a.id }
        assertFailsWith<BimModelException> {
            BimWallEditorCommands.updateProperties(connected, firstWall.id, 1500.0, 150.0, 2500.0)
        }
    }
}
