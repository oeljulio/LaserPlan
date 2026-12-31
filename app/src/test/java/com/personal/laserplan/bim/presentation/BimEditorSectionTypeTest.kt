package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimSectionTypeCatalog
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Tipos de pilar y viga desde el editor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorSectionTypeTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-sections"))

    private fun BimEditorViewModel.columns() = state.document.elements().filterIsInstance<BimColumn>()

    private fun BimEditorViewModel.column(x: Double) {
        setTool(BimEditorTool.COLUMN)
        onCanvasTap(BimPoint2(x, 0.0))
    }

    @Test
    fun newPiecesFollowTheTypeAndItCanChangeForOneOrAll() {
        val editor = editor()
        editor.column(0.0)
        val first = editor.columns().single().id
        editor.selectElement(first)
        editor.createSectionTypeFromSelection()
        val shared = editor.columns().single().typeId!!

        editor.column(4000.0)
        assertEquals(listOf(shared, shared), editor.columns().map { it.typeId })

        editor.setTool(BimEditorTool.SELECT)
        editor.selectElement(first)
        assertEquals(2, editor.piecesSharingSectionType(shared))
        val type = editor.state.document.sectionType(shared)!!
        editor.saveSectionType(type.copy(widthMm = 350.0))
        assertEquals(listOf(350.0, 350.0), editor.columns().map { it.widthMm })

        editor.selectElement(first)
        editor.saveSectionTypeForSelection(editor.state.document.sectionType(shared)!!.copy(widthMm = 400.0))
        val changed = editor.state.document.element(first) as BimColumn
        assertNotEquals(shared, changed.typeId)
        assertEquals(400.0, changed.widthMm, 0.0)
        assertEquals(1, editor.columns().count { it.typeId == shared && it.widthMm == 350.0 })

        editor.assignSectionType(null)
        val free = editor.state.document.element(first) as BimColumn
        assertNull(free.typeId)
        assertEquals(400.0, free.widthMm, 0.0)
    }

    @Test
    fun aNewBeamKeepsTheTypeOfTheLastOne() {
        val editor = editor()
        editor.setTool(BimEditorTool.BEAM)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 0.0))
        editor.setTool(BimEditorTool.SELECT)
        editor.selectElement(editor.state.document.elements().single().id)
        editor.saveSectionTypeForSelection(
            BimSectionTypeCatalog.templates.last { it.kind == BimSectionKind.BEAM }
        )
        editor.setTool(BimEditorTool.BEAM)
        editor.onCanvasTap(BimPoint2(0.0, 3000.0))
        editor.onCanvasTap(BimPoint2(4000.0, 3000.0))

        val beams = editor.state.document.elements().filterIsInstance<BimBeam>()
        assertEquals(2, beams.size)
        assertEquals(1, beams.map { it.typeId }.distinct().size)
        assertEquals(listOf(500.0, 500.0), beams.map { it.depthMm })
    }
}
