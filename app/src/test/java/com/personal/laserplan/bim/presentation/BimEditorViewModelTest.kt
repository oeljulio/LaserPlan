package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class BimEditorViewModelTest {
    @Test
    fun drawingFromAnExistingEndpointReusesItsTopologicalIdentity() {
        val viewModel = BimEditorViewModel()
        viewModel.activateTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(0.0, 0.0))
        viewModel.onCanvasTap(BimPoint2(1_000.0, 0.0))
        val firstWall = viewModel.state.document.walls().single()
        val sharedVertexId = firstWall.endVertexId

        viewModel.activateTool(BimEditorTool.WALL)
        viewModel.onCanvasTap(BimPoint2(1_000.0, 0.0), sharedVertexId)
        viewModel.onCanvasTap(BimPoint2(1_000.0, 1_000.0))

        val walls = viewModel.state.document.walls()
        assertEquals(2, walls.size)
        assertEquals(sharedVertexId, walls.last().startVertexId)
        assertEquals(3, viewModel.state.document.vertices().size)
        assertNotEquals(walls.first().startVertexId, walls.last().startVertexId)
    }
}
