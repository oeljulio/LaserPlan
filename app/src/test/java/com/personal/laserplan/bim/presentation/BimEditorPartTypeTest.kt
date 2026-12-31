package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRailing
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Tipos de escalera, barandilla y puerta desde el editor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorPartTypeTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-parts"))

    private fun BimEditorViewModel.railings() = state.document.elements().filterIsInstance<BimRailing>()

    private fun BimEditorViewModel.railing(y: Double) {
        setTool(BimEditorTool.RAILING)
        onCanvasTap(BimPoint2(0.0, y))
        onCanvasTap(BimPoint2(3000.0, y))
    }

    @Test
    fun newPiecesFollowTheTypeAndItCanChangeForOneOrAll() {
        val editor = editor()
        editor.railing(0.0)
        val first = editor.railings().single().id
        editor.setTool(BimEditorTool.SELECT)
        editor.selectElement(first)
        editor.createPartTypeFromSelection()
        val shared = editor.railings().single().typeId!!

        editor.railing(4000.0)
        assertEquals(listOf(shared, shared), editor.railings().map { it.typeId })

        editor.setTool(BimEditorTool.SELECT)
        editor.selectElement(first)
        assertEquals(2, editor.piecesSharingPartType(shared))
        val type = editor.state.document.partType(shared) as com.personal.laserplan.geometry.bim.BimRailingType
        editor.savePartType(type.copy(heightMm = 1100.0))
        assertEquals(listOf(1100.0, 1100.0), editor.railings().map { it.heightMm })

        editor.selectElement(first)
        editor.assignPartType(null)
        assertNull((editor.state.document.element(first) as BimRailing).typeId)
    }
}
