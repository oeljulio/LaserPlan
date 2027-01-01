package com.personal.laserplan.geometry.bim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimAnnotationsTest {
    private fun wallWithDoors(): BimDocument {
        val empty = BimDocument.empty()
        val level = empty.levels().single().id
        val a = BimNode(BimNodeId.generate(), level, BimPoint2(0.0, 0.0))
        val b = BimNode(BimNodeId.generate(), level, BimPoint2(8000.0, 0.0))
        val wall = BimWall(BimWallId.generate(), a.id, b.id, level, 0.0, 200.0, 2600.0)
        val doors = listOf(500.0 to 900.0, 2500.0 to 900.0, 4500.0 to 800.0).map { (offset, width) ->
            BimOpening(
                BimOpeningId.generate(), wall.id, BimOpeningType.DOOR, offset, width,
                BimSillHeight.Defined(0.0), 2100.0
            )
        }
        val commands = listOf(BimCommand.PutNode(a), BimCommand.PutNode(b), BimCommand.PutWall(wall)) +
            doors.map { BimCommand.PutOpening(it) }
        return BimCommandProcessor.execute(empty, BimCommand.Batch(commands)).document
    }

    @Test
    fun equalDoorsShareTheirMarkAndTheSheetShowsTagsScheduleAndTitleBlock() {
        val document = wallWithDoors()
        val level = document.levels().single().id
        val rows = BimCarpentrySchedule.rows(document, level)
        assertEquals(listOf("PT1" to 1, "PT2" to 2), rows.map { it.mark to it.openings.size })

        val projection = (BimPlanProjector.project(document, level) as BimProjectionOutcome.Success).projection
        val block = BimTitleBlock("Casa | 1", author = "Autor", northDegrees = 30.0)
        assertEquals(block, BimTitleBlock.decode(block.encode()))
        val sheet = BimPlanSheetBuilder.build(
            document, projection, BimPlanSettings(BimPaper.A3, schedule = true), 1200.0, "Casa", null, block
        )
        val texts = (sheet.items + sheet.frame).filterIsInstance<BimSheetText>().map { it.text }
        assertTrue(texts.containsAll(listOf("PT1", "PT2", "Casa | 1", "N", "Marca")))
    }
}
