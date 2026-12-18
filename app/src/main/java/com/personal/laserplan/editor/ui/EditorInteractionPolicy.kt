package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.isDimensionMode
import com.personal.laserplan.editor.presentation.EditorUiState

/**
 * Reglas puras de presentación/interacción del editor para facilitar pruebas
 * sin Compose.
 */

/**
 * El panel inferior de acciones/propiedades no se muestra durante la
 * construcción de Paredes → Lineal: solo permanece el HUD con «Salir».
 */
internal fun shouldShowSelectionPanel(state: EditorUiState): Boolean =
    state.mode != EditorMode.WALL && (
        state.isDraftActive ||
            state.selection != Selection.None ||
            state.roomCreationPreview != null ||
            state.dimensionExteriorPreview.isNotEmpty() ||
            state.mode.isDimensionMode()
        )

/**
 * En multitouch durante Construir → Paredes → Lineal se cancela el borrador
 * en curso para no crear geometría a partir de un gesto interrumpido.
 */
internal fun shouldCancelGestureOnMultiTouch(mode: EditorMode): Boolean =
    mode == EditorMode.WALL
