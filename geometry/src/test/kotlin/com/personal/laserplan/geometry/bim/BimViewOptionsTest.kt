package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.persistence.BimSheetCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BimViewOptionsTest {
    private val plain = BimDrawingView("v", "Planta", BimViewKind.ARCHITECTURE, "nivel")

    @Test
    fun theOptionsOfAViewSurviveSavingAndOldFilesStayAsTheyWere() {
        val view = plain.copy(cutHeightMm = 1500.0, hiddenLevels = setOf("otra"), axes3d = true, levels3d = true)
        val saved = BimSheetCodec.encode(BimSheetSet(listOf(view)))
        assertEquals(view, BimSheetCodec.decode(saved).views.single())
        val old = BimSheetCodec.encode(BimSheetSet(listOf(plain)))
        assertTrue(!old.contains("cutHeight"))
        assertEquals(plain, BimSheetCodec.decode(old).views.single())
    }
}
