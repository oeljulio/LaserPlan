package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimDimensionsTest {
    /** Habitación de 3800 x 2800 a ejes con muros de 200; el primero es el de abajo. */
    private fun room(): Pair<BimDocument, List<BimWall>> {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(3800.0, 0.0), BimPoint2(3800.0, 2800.0), BimPoint2(0.0, 2800.0)
        ).map { BimNode(BimNodeId.generate(), level, it) }
        val walls = nodes.indices.map {
            BimWall(BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level, 0.0, 200.0, 2600.0)
        }
        val commands = nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }
        return BimCommandProcessor.execute(empty, BimCommand.Batch(commands)).document to walls
    }

    private fun run(document: BimDocument, command: BimCommand) =
        BimCommandProcessor.execute(document, command).document

    /** Cota interior entre la cara del muro izquierdo y la del derecho. */
    private fun width(document: BimDocument, walls: List<BimWall>, locked: Boolean = false): BimDimensionLine {
        fun corner(kind: BimAnchorKind) =
            BimDimensionAnchor(kind, walls[0].id.value, 1, BimPoint2(0.0, 0.0)).let {
                it.copy(point = BimDimensions.resolve(document, it)!!)
            }
        return BimDimensionLine(
            BimDraftingId.generate(), walls[0].levelId,
            corner(BimAnchorKind.WALL_START), corner(BimAnchorKind.WALL_END), 500.0, locked = locked
        )
    }

    @Test
    fun followsTheModelAndChangesItWhenEdited() {
        var (document, walls) = room()
        val line = width(document, walls)
        document = run(document, BimCommand.PutDrafting(line))
        assertEquals(3600.0, BimDimensions.layout(document, line).valueMm, 1e-6)

        document = run(document, BimDimensions.change(document, line, 4000.0))

        assertEquals(4000.0, BimDimensions.layout(document, line).valueMm, 1e-6)
        val saved = BimNativeCodec.decode(BimNativeCodec.encode(document))
        assertEquals(line.copy(), saved.draftingItems().single().let { it as BimDimensionLine }.copy())
    }

    @Test(expected = BimModelException::class)
    fun aLockedDimensionRejectsChangesThatWouldAlterIt() {
        var (document, walls) = room()
        val line = width(document, walls, locked = true)
        document = run(document, BimCommand.PutDrafting(line))
        run(document, BimWallEditorCommands.updateProperties(document, walls[0].id, 4500.0, 200.0, 2600.0))
    }

    @Test
    fun reportsAMissingElementInsteadOfInventingAValue() {
        var (document, walls) = room()
        val line = width(document, walls)
        document = run(document, BimCommand.PutDrafting(line))
        document = run(document, BimWallEditorCommands.delete(document, walls[0].id))
        assertTrue(BimDimensions.layout(document, line).broken)
    }
}
