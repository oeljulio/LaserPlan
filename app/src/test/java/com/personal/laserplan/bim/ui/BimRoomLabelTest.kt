package com.personal.laserplan.bim.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BimRoomLabelTest {
    @Test
    fun aLabelThatWouldCoverAnotherMovesDown() {
        val size = Size(120f, 40f)
        val first = labelRect(Offset(100f, 100f), size, emptyList())
        assertEquals(Offset(100f, 100f), first.center)
        val second = labelRect(Offset(170f, 105f), size, listOf(first))
        assertFalse(first.overlaps(second))
        assertEquals(170f, second.center.x, 0.01f)
    }
}
