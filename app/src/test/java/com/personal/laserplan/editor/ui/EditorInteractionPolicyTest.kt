package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.ToolCategory
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorInteractionPolicyTest {

    private fun draftState(mode: EditorMode) = EditorUiState(
        mode = mode,
        viewport = Viewport(),
        wallChainStart = Point2D(0.0, 0.0)
    )

    @Test
    fun paredLinealNoMuestraPanelDeAccionesNiPropiedades() {
        val wallDraft = draftState(EditorMode.WALL)
        assertFalse(shouldShowSelectionPanel(wallDraft))
        assertFalse(
            shouldShowSelectionPanel(
                wallDraft.copy(wallChainStart = null, selection = Selection.Wall(GeometryId.generate()))
            )
        )
    }

    @Test
    fun otrasHerramientasYSeleccionConservanSuPanel() {
        assertTrue(shouldShowSelectionPanel(draftState(EditorMode.LINE)))
        assertTrue(shouldShowSelectionPanel(draftState(EditorMode.RECTANGLE)))
        assertTrue(shouldShowSelectionPanel(draftState(EditorMode.CIRCLE)))
        assertTrue(
            shouldShowSelectionPanel(
                EditorUiState(
                    mode = EditorMode.SELECT,
                    viewport = Viewport(),
                    selection = Selection.Room(GeometryId.generate())
                )
            )
        )
        assertFalse(shouldShowSelectionPanel(EditorUiState(mode = EditorMode.SELECT, viewport = Viewport())))
    }

    @Test
    fun multitouchSoloCancelaElBorradorDeParedLineal() {
        assertTrue(shouldCancelGestureOnMultiTouch(EditorMode.WALL))
        listOf(
            EditorMode.SELECT,
            EditorMode.RECTANGLE,
            EditorMode.GEOMETRY_RECTANGLE,
            EditorMode.LINE,
            EditorMode.CIRCLE,
            EditorMode.ROOM,
            EditorMode.DOOR,
            EditorMode.WINDOW,
            EditorMode.MEASURE
        ).forEach { mode ->
            assertFalse("No debe alterar $mode", shouldCancelGestureOnMultiTouch(mode))
        }
    }

    @Test
    fun estadoWALLNoSeConfundeConSeleccionDeCategoria() {
        // La política depende del modo de ejecución WALL, no de la categoría
        // seleccionada en la barra inferior.
        val state = EditorUiState(
            mode = EditorMode.SELECT,
            selectedCategory = ToolCategory.BUILD,
            viewport = Viewport(),
            selection = Selection.Wall(GeometryId.generate())
        )
        assertTrue(shouldShowSelectionPanel(state))
    }
}
