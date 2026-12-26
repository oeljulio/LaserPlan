package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Test

class BimWallDimensionsTest {
    /** Habitación de 3800 x 2800 a ejes con muros de 200; el primero es el de abajo. */
    private fun room(): Pair<BimDocument, BimWallId> {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val nodes = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(3800.0, 0.0), BimPoint2(3800.0, 2800.0), BimPoint2(0.0, 2800.0)
        ).map { BimNode(BimNodeId.generate(), level, it) }
        val walls = nodes.indices.map {
            BimWall(BimWallId.generate(), nodes[it].id, nodes[(it + 1) % 4].id, level, 0.0, 200.0, 2600.0)
        }
        val commands = nodes.map { BimCommand.PutNode(it) } + walls.map { BimCommand.PutWall(it) }
        return BimCommandProcessor.execute(empty, BimCommand.Batch(commands)).document to walls.first().id
    }

    @Test
    fun measuresInteriorExteriorAndAxisAsOnSite() {
        val (document, wall) = room()
        val interior = BimWallDimensions.interiorSide(document, wall) { it.yMm > 0.0 }
        assertEquals(1, interior)
        fun length(reference: BimDimensionReference) =
            BimWallDimensions.span(document, wall, reference, interior).lengthMm
        assertEquals(3600.0, length(BimDimensionReference.INTERIOR), 1e-6)
        assertEquals(4000.0, length(BimDimensionReference.EXTERIOR), 1e-6)
        assertEquals(3800.0, length(BimDimensionReference.AXIS), 1e-6)
    }
}
