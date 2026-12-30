package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimNativeCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class BimOpeningPlacementTest {
    private val level = BimLevelId("level-0")

    private fun BimDocument.run(command: BimCommand) = BimCommandProcessor.execute(this, command).document

    /** Muro horizontal de 4000 mm con otro perpendicular de 200 mm en su inicio. */
    private fun corner(): Pair<BimDocument, BimWallId> {
        var document = BimDocument.empty()
        val host = BimWallEditorCommands.create(
            document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), thicknessMm = 200.0
        )
        document = document.run(host.command)
        val side = BimWallEditorCommands.create(
            document, level, BimPoint2(0.0, 0.0), BimPoint2(0.0, 3000.0),
            startNodeId = document.wall(host.wallId)!!.startNodeId, thicknessMm = 200.0
        )
        return document.run(side.command).onFloor() to host.wallId
    }

    private fun door(document: BimDocument, wall: BimWallId, x: Double, y: Double = 50.0) =
        BimOpeningPlacement.place(document, wall, BimPoint2(x, y), BimOpeningType.DOOR, 900.0, 2100.0, 0.0)

    @Test
    fun theRangeStartsAtTheInnerFaceOfTheCorner() {
        val (document, wall) = corner()
        assertEquals(BimFreeRange(100.0, 4000.0), BimOpeningPlacement.freeRange(document, wall))
        assertEquals(100.0, door(document, wall, 0.0).offsetFromStartMm, 1e-9)
        assertEquals(3100.0, door(document, wall, 9000.0).offsetFromStartMm, 1e-9)
    }

    @Test
    fun theDoorOpensTowardsTheTouchedSideAndIsStored() {
        val (document, wall) = corner()
        val right = door(document, wall, 2000.0, -50.0)
        assertTrue(right.opensRight)
        val saved = document.run(BimOpeningPlacement.put(document, right))
        val json = BimNativeCodec.encode(saved)
        assertTrue(json.contains("\"schemaVersion\":7"))
        assertEquals(saved.openings(), BimNativeCodec.decode(json).openings())
    }

    @Test
    fun anOpeningCannotInvadeACorner() {
        val (document, wall) = corner()
        val moved = door(document, wall, 2000.0).copy(offsetFromStartMm = 50.0)
        assertThrows(BimModelException::class.java) { BimOpeningPlacement.put(document, moved) }
    }

    @Test
    fun deletingAWallDeletesItsOpeningsAndUndoBringsThemBack() {
        val (document, wall) = corner()
        val placed = document.run(BimOpeningPlacement.put(document, door(document, wall, 2000.0)))
        val result = BimCommandProcessor.execute(placed, BimWallEditorCommands.delete(placed, wall))
        assertTrue(result.document.openings().isEmpty())
        assertEquals(placed.openings(), result.document.run(result.changeSet.inverseCommand).openings())
    }

    @Test
    fun changingTheLengthFromTheStartKeepsTheOpeningInPlace() {
        var document = BimDocument.empty()
        val host = BimWallEditorCommands.create(document, level, BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0))
        document = document.run(host.command)
        val side = BimWallEditorCommands.create(
            document, level, BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 3000.0),
            startNodeId = document.wall(host.wallId)!!.endNodeId
        )
        document = document.run(side.command)
        document = document.run(BimOpeningPlacement.put(document, door(document, host.wallId, 2000.0)))
        val before = document.openings().single().offsetFromStartMm
        document = document.run(BimWallEditorCommands.updateProperties(document, host.wallId, 5000.0, 150.0, 2500.0))
        assertEquals(before + 1000.0, document.openings().single().offsetFromStartMm, 1e-9)
    }
}
