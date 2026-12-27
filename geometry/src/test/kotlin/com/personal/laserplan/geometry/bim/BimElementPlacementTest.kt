package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimElementPlacementTest {
    private val level = BimDocument.empty().levels().single().id

    /** Dos muros de 200 mm en ángulo recto, sobre los ejes X e Y. */
    private fun corner(): BimDocument {
        val points = listOf(BimPoint2(0.0, 0.0), BimPoint2(6000.0, 0.0), BimPoint2(0.0, 6000.0))
        val nodes = points.mapIndexed { i, p -> BimNode(BimNodeId("n$i"), level, p) }
        return BimCommandProcessor.execute(BimDocument.empty(), BimCommand.Batch(
            nodes.map { BimCommand.PutNode(it) } + listOf(1, 2).map {
                BimCommand.PutWall(BimWall(BimWallId("m$it"), nodes[0].id, nodes[it].id, level, 0.0, 200.0, 2600.0))
            }
        )).document
    }

    private fun hole(id: String, x: Double, y: Double, degrees: Double = 0.0) =
        BimSlabHole(BimBuildingId(id), "Hueco", level, BimPoint2(x, y), 1000.0, 600.0, degrees)

    @Test
    fun draggedNearACornerItTurnsAndRestsOnBothFaces() {
        val snap = BimElementPlacement.snap(corner(), hole("h", 660.0, 450.0, 8.0), 150.0)
        val placed = snap.element as BimSlabHole
        assertTrue(snap.toWall)
        assertEquals(0.0, placed.rotationDeg % 90.0, 1e-6)
        // Caras interiores en x = 100 e y = 100.
        assertEquals(600.0, placed.location.xMm, 1e-6)
        assertEquals(400.0, placed.location.yMm, 1e-6)
        assertEquals(2, snap.guides.size)
    }

    @Test
    fun farFromEverythingItStaysWhereItWasLeft() {
        val hole = hole("h", 3000.0, 3000.0, 20.0)
        val snap = BimElementPlacement.snap(corner(), hole, 150.0)
        assertEquals(hole, snap.element)
        assertTrue(snap.guides.isEmpty())
    }

    @Test
    fun itLinesUpWithOtherObjects() {
        val document = BimCommandProcessor.execute(
            corner(), BimCommand.PutElement(hole("a", 2000.0, 2000.0))
        ).document
        val placed = BimElementPlacement.snap(document, hole("b", 2060.0, 4000.0), 150.0).element
        assertEquals(2000.0, placed.location.xMm, 1e-6)
        assertEquals(4000.0, placed.location.yMm, 1e-6)
    }

    @Test
    fun turningKeepsTheCentreAndAStairTurnsAboutItsMiddle() {
        val stair = BimStair(
            BimBuildingId("e"), "Escalera", level, BimPoint2(1000.0, 1000.0), BimStairShape.STRAIGHT,
            0.0, 900.0, 2900.0, 16, 280.0
        )
        val centre = BimElementPlacement.centre(stair)
        val turned = BimElementPlacement.turned(stair, 450.0) as BimStair
        assertEquals(90.0, turned.directionDeg, 1e-6)
        assertEquals(centre.xMm, BimElementPlacement.centre(turned).xMm, 1e-6)
        assertEquals(centre.yMm, BimElementPlacement.centre(turned).yMm, 1e-6)
        assertEquals(90.0, BimElementPlacement.magnetAngle(corner(), level, 86.0), 1e-6)
        assertEquals(20.0, BimElementPlacement.magnetAngle(corner(), level, 20.3), 1e-6)
    }
}
