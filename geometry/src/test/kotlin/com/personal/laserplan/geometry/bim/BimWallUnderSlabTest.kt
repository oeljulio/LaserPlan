package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BimWallUnderSlabTest {
    private var document = testDocument(
        listOf(
            TestWall(0.0, 0.0, 4000.0, 0.0, 200.0), TestWall(4000.0, 0.0, 4000.0, 3000.0, 200.0),
            TestWall(4000.0, 3000.0, 0.0, 3000.0, 200.0), TestWall(0.0, 3000.0, 0.0, 0.0, 200.0)
        )
    )

    private fun run(command: BimCommand) {
        document = BimCommandProcessor.execute(document, command).document
    }

    private fun top(wall: BimWall): Double =
        BimStoreys.wallTop(document, wall, BimStoreys.shellsAbove(document, document.level(wall.levelId)!!))

    @Test
    fun typedHeightNeverEntersTheSlabAboveAndTheModelKeepsIt() {
        val ground = document.levels().single().id
        run(BimBuildingCommands.addLevel(document, ground).second)
        val upper = document.levels().maxByOrNull { it.elevationMm }!!
        run(BimCommand.PutSlab(BimSlab(BimSlabId("f"), "Forjado", upper.id, BimPoint2(2000.0, 1500.0), 300.0)))
        val wall = document.walls().first { it.levelId == ground }
        val under = upper.elevationMm - 300.0

        run(BimCommand.PutWall(wall.copy(heightMm = under + 500.0, fixedHeight = true)))
        val tall = document.wall(wall.id)!!
        assertEquals(under, top(tall), 0.01)
        assertEquals(under, BimStoreys.trimmedHeight(document, tall)!!, 0.01)
        assertEquals(under + 500.0, tall.heightMm, 0.01)

        run(BimCommand.PutWall(tall.copy(heightMm = 1000.0)))
        val low = document.wall(wall.id)!!
        assertEquals(1000.0, top(low), 0.01)
        assertNull(BimStoreys.trimmedHeight(document, low))
    }

    @Test
    fun typedHeightStaysWhenNothingCoversTheWall() {
        val wall = document.walls().first()
        run(BimCommand.PutWall(wall.copy(heightMm = 5000.0, fixedHeight = true)))
        assertEquals(5000.0, top(document.wall(wall.id)!!), 0.01)
        assertNull(BimStoreys.trimmedHeight(document, document.wall(wall.id)!!))
    }
}
