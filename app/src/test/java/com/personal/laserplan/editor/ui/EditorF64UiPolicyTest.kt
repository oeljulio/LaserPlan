package com.personal.laserplan.editor.ui

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.isModifyMode
import com.personal.laserplan.editor.isTransformMode
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.geometry.GeometryId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorF64UiPolicyTest {

    private val multi = Selection.Multiple(
        setOf(GeometryId("a"), GeometryId("b"), GeometryId("c"))
    )

    @Test
    fun seleccionMultipleTieneMensajePluralSinCamposDePropiedadesYConservaChrome() {
        val message = EditorAccessibility.selectionMessage(multi)
        assertTrue(message.isPlural)
        assertEquals(R.plurals.selection_multiple, message.pluralsResId)
        assertEquals(3, message.quantity)
        assertTrue(EditorPropertySheetPolicy.fieldsFor(multi, PropertySheetState.PRINCIPAL).isEmpty())
        assertTrue(EditorPropertySheetPolicy.fieldsFor(multi, PropertySheetState.COMPLETO).isEmpty())

        val state = EditorUiState(
            mode = EditorMode.SELECT_MULTIPLE,
            selection = multi
        )
        assertFalse(EditorPanelPolicy.isOperationActive(state))
        assertEquals(EditorPanelKind.PROPERTIES, EditorPanelPolicy.panelFor(state))
        assertTrue(state.isNavigationChromeVisible)
    }

    @Test
    fun transformarYModificarMuestranPanelPropioYOcultanPropiedades() {
        EditorMode.entries.filter { it.isTransformMode() }.forEach { mode ->
            val state = EditorUiState(
                mode = mode,
                selection = Selection.Wall(GeometryId("w"))
            )
            assertEquals("Transformación $mode", EditorPanelKind.EDIT_TRANSFORM, EditorPanelPolicy.panelFor(state))
            assertFalse(EditorPanelPolicy.shouldShowProperties(state))
            assertTrue(EditorPanelPolicy.isOperationActive(state))
            assertFalse(state.isNavigationChromeVisible)
        }
        EditorMode.entries.filter { it.isModifyMode() }.forEach { mode ->
            val state = EditorUiState(mode = mode)
            assertEquals("Modificación $mode", EditorPanelKind.EDIT_MODIFY, EditorPanelPolicy.panelFor(state))
            assertFalse(EditorPanelPolicy.shouldShowProperties(state))
            assertTrue(EditorPanelPolicy.isOperationActive(state))
            assertFalse(state.isNavigationChromeVisible)
        }
    }
}
