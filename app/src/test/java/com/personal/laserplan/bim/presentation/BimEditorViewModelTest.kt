package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.nio.file.Files

/** Pruebas de sesión documental y comandos del editor BIM-2. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BimEditorViewModelTest {
    @Test
    fun wallCreationUndoRedoUsesSingleDocumentHistory() {
        val directory = Files.createTempDirectory("laserplan-bim-session")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))

        assertEquals(1, viewModel.state.document.walls().size)
        assertEquals(1L, viewModel.state.document.revision)
        assertNotNull(viewModel.state.selectedWallId)
        assertEquals(true, viewModel.state.canUndo)

        viewModel.undo()
        assertEquals(0, viewModel.state.document.walls().size)
        assertEquals(2L, viewModel.state.document.revision)
        assertNull(viewModel.state.selectedWallId)

        viewModel.redo()
        assertEquals(1, viewModel.state.document.walls().size)
        assertEquals(3L, viewModel.state.document.revision)
    }

    @Test
    fun wallPreviewIsTransientAndDoesNotAdvanceDocumentRevision() {
        val directory = Files.createTempDirectory("laserplan-bim-preview")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        val start = BimPoint2(0.0, 0.0)
        val end = BimPoint2(1800.0, 0.0)
        viewModel.onCanvasTap(start)
        viewModel.updatePreviewPoint(end)

        assertEquals(0L, viewModel.state.document.revision)
        assertEquals(end, viewModel.state.previewPoint)
        viewModel.setTool(BimEditorTool.SELECT)
        assertNull(viewModel.state.pendingWallStart)
        assertNull(viewModel.state.previewPoint)
    }

    @Test
    fun wallPropertiesAreCommittedThroughTheDocumentSession() {
        val directory = Files.createTempDirectory("laserplan-bim-properties")
        val viewModel = BimEditorViewModel(directory)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(3000.0, 0.0))
        val wallId = viewModel.state.selectedWallId!!

        viewModel.updateSelectedWall(4200.0, 200.0, 2700.0)

        assertEquals(2L, viewModel.state.document.revision)
        assertEquals(4200.0, viewModel.state.document.wallLengthMm(wallId), 0.001)
        assertEquals(200.0, viewModel.state.document.wall(wallId)!!.thicknessMm, 0.0)
        assertEquals(2700.0, viewModel.state.document.wall(wallId)!!.heightMm, 0.0)
    }

    @Test
    fun damagedStoreBlocksEditsAndDoesNotReplaceExistingFiles() {
        val directory = Files.createTempDirectory("laserplan-bim-damaged")
        Files.writeString(directory.resolve("model.bim"), "damaged")
        Files.writeString(directory.resolve("model.bim.bak"), "also damaged")
        val viewModel = BimEditorViewModel(directory)
        assertNotNull(viewModel.state.storageError)
        viewModel.setTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(2000.0, 0.0))
        assertEquals(0, viewModel.state.document.walls().size)
        assertEquals("damaged", Files.readString(directory.resolve("model.bim")))
    }
}
