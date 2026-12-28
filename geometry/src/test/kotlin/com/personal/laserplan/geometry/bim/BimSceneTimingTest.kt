package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertTrue

class BimSceneTimingTest {
    @Test
    fun partsDescribeOnlyTheLastSceneAndDoNotExceedItsTotal() {
        val first = BimSceneBuilder.build(testDocument(listOf(TestWall(0.0, 0.0, 4000.0, 0.0, 200.0))))
        val parts = BimSceneBuilder.partsOf(first)
        assertTrue(parts.any { it.first == "muros" })
        assertTrue(parts.sumOf { it.second } <= BimSceneBuilder.millisOf(first)!! + 1)
        BimSceneBuilder.build(testDocument(listOf(TestWall(0.0, 0.0, 3000.0, 0.0, 200.0))))
        assertTrue(BimSceneBuilder.partsOf(first).isEmpty())
    }
}
