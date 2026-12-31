package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimTypeLibrary
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Biblioteca y alcance de los cambios de tipo desde el editor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorLibraryTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-library"))

    private fun BimEditorViewModel.wall(y: Double) {
        setTool(BimEditorTool.WALL)
        onCanvasTap(BimPoint2(0.0, y))
        onCanvasTap(BimPoint2(3000.0, y))
    }

    @Test
    fun aTypeCanBeChangedForOneWallOnly() {
        val editor = editor()
        editor.wall(0.0)
        editor.newWallType()
        val shared = editor.state.wallTypeId!!
        editor.wall(2000.0)
        val second = editor.state.selectedWallId!!
        editor.setTool(BimEditorTool.SELECT)
        editor.selectWall(second)
        assertEquals(2, editor.wallsSharingType(shared))

        val type = editor.state.document.wallType(shared)!!
        editor.saveWallTypeForSelection(type.copy(thicknessMm = 250.0))
        val document = editor.state.document
        assertNotEquals(shared, document.wall(second)!!.typeId)
        assertEquals(250.0, document.wall(second)!!.thicknessMm, 0.0)
        assertEquals(1, document.walls().count { it.typeId == shared })
        assertEquals(type, document.wallType(shared))
    }

    @Test
    fun aLibraryTypeArrivesInAnotherProject() {
        val source = editor()
        source.wall(0.0)
        source.newWallType()
        val document = source.state.document
        val item = BimTypeLibrary.items(document).single()

        val target = editor()
        val added = target.addFromLibrary(document, item)
        assertEquals(item.id, added.typeId)
        assertEquals(document.wallTypes(), target.state.document.wallTypes())
    }
}
