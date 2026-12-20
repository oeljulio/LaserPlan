package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.isDimensionMode
import com.personal.laserplan.editor.isModifyMode
import com.personal.laserplan.editor.isSelectionMode
import com.personal.laserplan.editor.isTransformMode
import com.personal.laserplan.editor.presentation.EditorUiState

/**
 * Reglas puras de presentación/interacción del editor para facilitar pruebas
 * sin Compose.
 */

/**
 * Panel inferior único visible en el editor. La política garantiza que solo
 * exista un tipo de panel a la vez y que las propiedades no se superpongan a
 * una operación activa.
 */
internal enum class EditorPanelKind {
    NONE,
    EXTERIOR_DIMENSION_PREVIEW,
    DRAFT,
    ROOM_CREATION,
    DIMENSION_TOOL,
    EDIT_TRANSFORM,
    EDIT_MODIFY,
    PROPERTIES
}

/**
 * Política centralizada de visibilidad del panel inferior.
 *
 * - Una herramienta activa (modo distinto de SELECT), un borrador, un arrastre
 *   de vértice/cota, una previsualización o una creación de habitación son
 *   operaciones activas: el panel de propiedades nunca se muestra durante
 *   ellas.
 * - El panel de propiedades solo aparece en SELECT con una selección válida y
 *   sin operación activa.
 * - Los paneles de operación (borrador, habitación, cotas) conservan la
 *   prioridad histórica y son mutuamente excluyentes con las propiedades.
 */
internal object EditorPanelPolicy {

    fun isOperationActive(state: EditorUiState): Boolean =
        !state.mode.isSelectionMode() ||
            state.isDraftActive ||
            state.dragVertexId != null ||
            state.dragDimensionId != null ||
            state.roomCreationPreview != null ||
            state.dimensionExteriorPreview.isNotEmpty()

    fun panelFor(state: EditorUiState): EditorPanelKind {
        // Construir → Paredes → Lineal conserva solo el HUD con «Salir».
        if (state.mode == EditorMode.WALL) return EditorPanelKind.NONE

        // Paneles de operación: excluyentes y con prioridad sobre propiedades.
        if (state.dimensionExteriorPreview.isNotEmpty()) {
            return EditorPanelKind.EXTERIOR_DIMENSION_PREVIEW
        }
        if (state.isDraftActive) return EditorPanelKind.DRAFT
        if (state.roomCreationPreview != null) return EditorPanelKind.ROOM_CREATION
        if (state.mode.isDimensionMode()) return EditorPanelKind.DIMENSION_TOOL
        if (state.mode.isTransformMode()) return EditorPanelKind.EDIT_TRANSFORM
        if (state.mode.isModifyMode()) return EditorPanelKind.EDIT_MODIFY

        // Cualquier otra herramienta activa oculta las propiedades.
        if (!state.mode.isSelectionMode()) return EditorPanelKind.NONE

        // Arrastres y operaciones activas en selección ocultan las propiedades.
        if (state.dragVertexId != null || state.dragDimensionId != null) {
            return EditorPanelKind.NONE
        }

        return if (state.selection != Selection.None) {
            EditorPanelKind.PROPERTIES
        } else {
            EditorPanelKind.NONE
        }
    }

    fun shouldShowPanel(state: EditorUiState): Boolean =
        panelFor(state) != EditorPanelKind.NONE

    fun shouldShowProperties(state: EditorUiState): Boolean =
        panelFor(state) == EditorPanelKind.PROPERTIES
}

/** Compatibilidad con pruebas/llamadas previas: indica si hay algún panel. */
internal fun shouldShowSelectionPanel(state: EditorUiState): Boolean =
    EditorPanelPolicy.shouldShowPanel(state)

/**
 * En multitouch durante Construir → Paredes → Lineal se cancela el borrador
 * en curso para no crear geometría a partir de un gesto interrumpido.
 */
internal fun shouldCancelGestureOnMultiTouch(mode: EditorMode): Boolean =
    mode == EditorMode.WALL
