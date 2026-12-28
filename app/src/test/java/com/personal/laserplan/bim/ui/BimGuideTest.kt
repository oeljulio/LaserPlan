package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimPoint2
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Vista previa al apuntar y guía paso a paso. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BimGuideTest {
    @Test
    fun columnIsPreviewedWithoutBeingCreatedAndPlacedOnTap() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("guide"))
        viewModel.setTool(BimEditorTool.COLUMN)
        viewModel.updatePreviewPoint(BimPoint2(1000.0, 1000.0))
        assertNotNull(viewModel.state.previewGhost)
        assertEquals(0, viewModel.state.document.elements().size)
        viewModel.updatePreviewPoint(null)
        assertNull(viewModel.state.previewGhost)
        viewModel.onCanvasTap(BimPoint2(1000.0, 1000.0))
        assertEquals(1, viewModel.state.document.elements().size)
        viewModel.shutdown()
    }

    @Test
    fun beamGuideAdvancesAfterTheFirstPoint() {
        val viewModel = BimEditorViewModel(Files.createTempDirectory("guide-beam"))
        viewModel.setTool(BimEditorTool.BEAM)
        assertEquals("1 · Inicio de la viga", toolGuide(viewModel.state))
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        assertEquals("2 · Final de la viga", toolGuide(viewModel.state))
        viewModel.setTool(BimEditorTool.SELECT)
        assertNull(toolGuide(viewModel.state))
        viewModel.shutdown()
    }
}
