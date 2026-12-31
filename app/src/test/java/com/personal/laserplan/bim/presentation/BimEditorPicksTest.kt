package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Tocar tabiques, elegir entre lo solapado y conservar la selección entre 2D y 3D. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorPicksTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-picks"))

    private fun BimEditorViewModel.wall(a: BimPoint2, b: BimPoint2) {
        setTool(BimEditorTool.WALL)
        onCanvasTap(a)
        onCanvasTap(b)
    }

    private fun BimEditorViewModel.room() {
        val corners = listOf(
            BimPoint2(0.0, 0.0), BimPoint2(4000.0, 0.0), BimPoint2(4000.0, 4000.0), BimPoint2(0.0, 4000.0)
        )
        corners.indices.forEach { wall(corners[it], corners[(it + 1) % corners.size]) }
        setTool(BimEditorTool.SELECT)
        selectWall(null)
    }

    /** Altura del eje del muro de abajo, se haya dibujado por el eje o por una cara. */
    private fun BimEditorViewModel.bottom(): Double = state.document.walls().minOf { wall ->
        val a = state.document.node(wall.startNodeId)!!.position.yMm
        val b = state.document.node(wall.endNodeId)!!.position.yMm
        maxOf(a, b)
    }

    @Test
    fun aTapBesideAWallTakesTheWallAndFartherTheRoomDoesNot() {
        val editor = editor()
        editor.room()
        val half = editor.state.document.walls().first().thicknessMm / 2.0
        // 250 mm de tolerancia: el muro se coge hasta 150 mm de su cara.
        editor.onCanvasTap(BimPoint2(2000.0, editor.bottom() + half + 120.0), 250.0)
        assertNotNull(editor.state.selectedWallId)
        editor.onCanvasTap(BimPoint2(2000.0, editor.bottom() + half + 400.0), 250.0)
        assertNull(editor.state.selectedWallId)
    }

    @Test
    fun overlappedObjectsCanBeChosenAndASecondTapKeepsTheChoice() {
        val editor = editor()
        editor.room()
        editor.setTool(BimEditorTool.COLUMN)
        val y = editor.bottom()
        editor.onCanvasTap(BimPoint2(2000.0, y))
        editor.setTool(BimEditorTool.SELECT)
        editor.selectWall(null)
        val at = BimPoint2(2000.0, y)
        editor.onCanvasTap(at, 250.0)
        assertNotNull(editor.state.selectedElementId)
        assertTrue(editor.state.picks.size >= 2)
        val wall = editor.state.picks.first { it.kind == BimPickKind.WALL }
        editor.choosePick(wall)
        assertEquals(wall.id, editor.state.selectedWallId?.value)
        editor.onCanvasTap(at, 250.0)
        assertEquals(wall.id, editor.state.selectedWallId?.value)
        assertTrue(editor.state.propertiesOpen)
    }

    @Test
    fun selectionSurvivesTheChangeBetweenPlanAndSpace() {
        val editor = editor()
        editor.room()
        val wall = editor.state.document.walls().first().id
        editor.selectWall(wall)
        editor.keepSelectionForViewChange()
        assertEquals(wall, editor.state.selectedWallId)
        editor.setTool(BimEditorTool.COLUMN)
        editor.onCanvasTap(BimPoint2(2000.0, 2000.0))
        editor.setTool(BimEditorTool.SELECT)
        val column = editor.state.document.elements().single().id
        editor.selectElement(column)
        editor.keepSelectionForViewChange()
        assertEquals(column, editor.state.selectedElementId)
        assertNull(editor.state.detailsId)
    }
}
