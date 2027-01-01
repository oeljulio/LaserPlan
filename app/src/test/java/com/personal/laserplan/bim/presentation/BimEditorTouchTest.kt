package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimHiddenList
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimPickHit
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimPoint2
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode

/** Distancia exacta tras mover y toque con dos dedos. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorTouchTest {
    private fun editor() = BimEditorViewModel(Files.createTempDirectory("laserplan-bim-touch"))

    @Test
    fun theDistanceOfTheLastDragCanBeTyped() {
        val editor = editor()
        editor.setTool(BimEditorTool.STAIR)
        editor.onCanvasTap(BimPoint2(1000.0, 1000.0))
        val placed = editor.state.document.elements().single()
        editor.setTool(BimEditorTool.SELECT)
        editor.selectElement(placed.id)
        val middle = BimElementPlacement.centre(placed)
        editor.grabAt(middle, 100.0)
        editor.dragBy(600.0, 800.0, BimPoint2(middle.xMm + 600.0, middle.yMm + 800.0), 1.0)
        editor.dropDrag()
        assertEquals(1000.0, editor.editableMove()!!.distanceMm, 1e-6)

        editor.setMoveDistance(500.0)
        val moved = editor.state.document.elements().single()
        assertEquals(placed.location.xMm + 300.0, moved.location.xMm, 1e-6)
        assertEquals(placed.location.yMm + 400.0, moved.location.yMm, 1e-6)
        assertNotNull(editor.editableMove())

        // Cualquier otro cambio retira la medida.
        editor.undo()
        assertNull(editor.editableMove())
    }

    @Test
    fun theDistanceAWallWasDraggedCanBeTyped() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 0.0))
        editor.setTool(BimEditorTool.SELECT)
        editor.selectWall(editor.state.document.walls().single().id)
        fun height() = editor.state.document.nodes().map { it.position.yMm }.distinct().single()

        editor.dragWallHandle(BimWallHandle.MIDDLE, 0.0, 700.0)
        editor.dropWallHandle()
        assertEquals(700.0, height(), 1e-6)
        assertEquals(700.0, editor.editableMove()!!.distanceMm, 1e-6)
        editor.setMoveDistance(1000.0)
        assertEquals(1000.0, height(), 1e-6)
        editor.undo()
        assertNull(editor.editableMove())
    }

    @Test
    fun aWindowIsPlacedByPointingAtAWallIn3d() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 0.0))
        val wall = editor.state.document.walls().single()
        editor.setOpeningType(BimOpeningType.WINDOW)
        editor.setTool(BimEditorTool.OPENING)
        val face = BimPoint3(2000.0, -wall.thicknessMm / 2.0, 1200.0)

        editor.aimOpeningAt(BimPickHit("otra-cosa", false, 1.0, face))
        assertNull(editor.state.openingPreview)
        editor.aimOpeningAt(BimPickHit(wall.id.value, false, 1.0, face))
        assertNotNull(editor.state.openingPreview)
        editor.placeOpening()
        val window = editor.state.document.openings().single()
        assertEquals(wall.id, window.hostWallId)
        assertEquals(2000.0, window.offsetFromStartMm + window.widthMm / 2.0, 50.0)
    }

    @Test
    fun aColumnPointedOnTheFloorIn3dSnapsAsInPlanAndASecondTapSelectsIt() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 0.0))
        editor.setTool(BimEditorTool.SELECT)
        editor.setTool(BimEditorTool.COLUMN)

        editor.aimColumnAt(BimPoint2(2000.0, 2000.0), 100.0)
        assertNotNull(editor.state.previewGhost)
        editor.aimColumnAt(null, 100.0)
        assertNull(editor.state.previewGhost)
        assertNull(editor.state.previewPoint)

        editor.placeColumnAt(BimPoint2(2000.0, 2000.0), 100.0)
        val column = editor.state.document.elements().single()
        assertEquals(2000.0, column.location.xMm, 100.0)
        assertEquals(2000.0, column.location.yMm, 100.0)

        editor.placeColumnAt(column.location, 100.0)
        assertEquals(BimEditorTool.SELECT, editor.state.activeTool)
        assertEquals(column.id, editor.state.selectedElementId)
        assertEquals(1, editor.state.document.elements().size)
    }

    @Test
    fun wallsArePointedOnTheFloorIn3dAndChainAsInPlan() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        if (!editor.state.chainWalls) editor.toggleChainWalls()
        editor.aimWallAt(BimPoint2(0.0, 0.0), 100.0, 100.0)
        editor.aimWallAt(null, 100.0, 100.0)
        assertNull(editor.state.previewPoint)

        editor.placeWallPointAt(BimPoint2(0.0, 0.0), 100.0, 100.0)
        editor.aimWallAt(BimPoint2(4000.0, 0.0), 100.0, 100.0)
        assertNotNull(editor.state.previewPoint)
        // Apartar la muestra no pierde el inicio.
        editor.aimWallAt(null, 100.0, 100.0)
        assertNotNull(editor.state.pendingWallStart)
        editor.placeWallPointAt(BimPoint2(4000.0, 0.0), 100.0, 100.0)
        editor.placeWallPointAt(BimPoint2(4000.0, 3000.0), 100.0, 100.0)

        assertEquals(2, editor.state.document.walls().size)
        assertEquals(3, editor.state.document.nodes().size)
        assertEquals(BimEditorTool.WALL, editor.state.activeTool)
    }

    @Test
    fun aDoorPointedNearACornerStaysOnThePointedWall() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 3000.0))
        val wall = editor.state.document.walls().first { editor.state.document.node(it.endNodeId)!!.position.yMm == 0.0 }
        editor.setOpeningType(BimOpeningType.DOOR)
        editor.setTool(BimEditorTool.OPENING)
        // En la cara interior, más cerca del eje del otro muro que del propio.
        val face = BimPoint3(3990.0, wall.thicknessMm / 2.0, 1200.0)

        editor.aimOpeningAt(BimPickHit(wall.id.value, false, 1.0, face))
        assertEquals(wall.id, editor.state.openingPreview?.hostWallId)
    }

    @Test
    fun eachPlanKeepsItsOwnCutAndHiddenThingsComeBackOneByOne() {
        val editor = editor()
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.onCanvasTap(BimPoint2(4000.0, 0.0))
        // Un segundo muro aparte: encadenado con el primero contaría como el mismo.
        editor.setTool(BimEditorTool.SELECT)
        editor.setTool(BimEditorTool.WALL)
        editor.onCanvasTap(BimPoint2(0.0, 3000.0))
        editor.onCanvasTap(BimPoint2(4000.0, 3000.0))
        editor.setTool(BimEditorTool.SELECT)
        val general = editor.state.cutHeightMm
        editor.setCutHeight(1500.0)
        assertEquals(1500.0, editor.state.cutHeightMm, 0.0)
        assertEquals(general, editor.state.generalCutHeightMm, 0.0)

        val walls = editor.state.document.walls().map { it.id }
        walls.forEach { id ->
            editor.selectWall(id)
            editor.hideSelection(alike = false)
        }
        val hidden = BimHiddenList.of(editor.state.document, editor.state.visibility)
        assertEquals(2, hidden.size)
        editor.showHidden(hidden.first())
        assertEquals(1, editor.state.visibility.elements.size)

        editor.showAll()
        editor.toggleLevelVisibility(editor.state.activeLevelId)
        assertEquals(walls.map { it.value }.toSet(), editor.state.hiddenIds)
    }

    @Test
    fun twoFingersCancelWhatIsStartedOrUndoAndCanBeSwitchedOff() {
        val editor = editor()
        editor.setTool(BimEditorTool.COLUMN)
        editor.onCanvasTap(BimPoint2(0.0, 0.0))
        editor.setTool(BimEditorTool.GATE)
        editor.onCanvasTap(BimPoint2(3000.0, 0.0))
        editor.twoFingerTap()
        assertNull(editor.state.beamStart)
        assertEquals(1, editor.state.document.elements().size)

        editor.toggleTwoFingerUndo()
        editor.twoFingerTap()
        assertEquals(1, editor.state.document.elements().size)
        editor.toggleTwoFingerUndo()
        editor.twoFingerTap()
        assertEquals(0, editor.state.document.elements().size)
    }
}
