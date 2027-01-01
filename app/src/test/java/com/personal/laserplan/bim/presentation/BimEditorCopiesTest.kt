package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPoint2
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Copiar en fila y mover varios. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorCopiesTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-copies"))

    private fun BimEditorViewModel.columns() =
        state.document.elements().filterIsInstance<BimColumn>().sortedBy { it.location.xMm }

    @Test
    fun aRowOfCopiesIsOneStepAndMovesTogether() {
        val editor = editor()
        editor.setTool(BimEditorTool.COLUMN)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.setTool(BimEditorTool.SELECT)
        editor.selectElement(editor.columns().single().id)

        assertTrue(editor.copySelection(3, 2000.0, 1.0, 0.0))
        val row = editor.columns()
        assertEquals(listOf(0.0, 2000.0, 4000.0, 6000.0), row.map { it.location.xMm })
        assertEquals(4, row.map { it.name }.toSet().size)
        editor.undo()
        assertEquals(1, editor.columns().size)
        editor.redo()

        editor.selectElement(editor.columns()[0].id)
        editor.startGroup()
        editor.onCanvasTap(BimElementPlacement.centre(editor.columns()[1]), 100.0)
        assertEquals(2, editor.groupIds().size)
        assertTrue(editor.moveGroup(0.0, 500.0))
        assertEquals(listOf(500.0, 500.0, 0.0, 0.0), editor.columns().map { it.location.yMm })
        editor.endGroup()
        assertNull(editor.state.group)
    }

    @Test
    fun openingsAreCopiedAlongTheWallAndNeverOnTopOfEachOther() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(8000.0, 0.0))
        editor.setTool(BimEditorTool.OPENING)
        editor.setOpeningType(BimOpeningType.WINDOW)
        editor.setTool(BimEditorTool.OPENING)
        editor.onCanvasTap(BimPoint2(1500.0, 0.0))
        editor.setTool(BimEditorTool.SELECT)
        val window = editor.state.document.openings().single()
        editor.selectOpening(window.id)

        assertFalse(editor.copySelection(1, window.widthMm / 2, 1.0, 0.0))
        assertFalse(editor.copySelection(20, 2000.0, 1.0, 0.0))
        assertEquals(1, editor.state.document.openings().size)
        assertTrue(editor.copySelection(2, 2000.0, 1.0, 0.0))
        val offsets = editor.state.document.openings().map { it.offsetFromStartMm }.sorted()
        assertEquals(window.offsetFromStartMm + 4000.0, offsets.last(), 1e-6)
    }
}
