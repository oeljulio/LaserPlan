package com.personal.laserplan.editor.ui

import androidx.compose.ui.input.key.Key

/**
 * Acciones de teclado físico disponibles cuando el lienzo tiene el foco.
 *
 * La navegación por foco entre controles (Tab/Shift+Tab) y la activación de
 * botones/campos la proporciona Compose mediante `clickable`/`selectable` y
 * los controles Material 3. Este mapa añade atajos deterministas del lienzo
 * sin acoplar la política de teclas a Android.
 */
sealed interface EditorKeyboardAction {
    data class Pan(val dxPx: Double, val dyPx: Double) : EditorKeyboardAction
    data class Zoom(val factor: Double) : EditorKeyboardAction
    data object CancelOrExit : EditorKeyboardAction
    data object DeleteSelection : EditorKeyboardAction
}

object EditorKeyboardShortcuts {
    const val PAN_STEP_PX: Double = 40.0

    fun actionForKey(key: Key): EditorKeyboardAction? = when (key) {
        Key.DirectionLeft -> EditorKeyboardAction.Pan(-PAN_STEP_PX, 0.0)
        Key.DirectionRight -> EditorKeyboardAction.Pan(PAN_STEP_PX, 0.0)
        Key.DirectionUp -> EditorKeyboardAction.Pan(0.0, -PAN_STEP_PX)
        Key.DirectionDown -> EditorKeyboardAction.Pan(0.0, PAN_STEP_PX)
        Key.Equals, Key.Plus, Key.NumPadAdd -> EditorKeyboardAction.Zoom(1.2)
        Key.Minus, Key.NumPadSubtract -> EditorKeyboardAction.Zoom(0.8)
        Key.Escape -> EditorKeyboardAction.CancelOrExit
        Key.Delete, Key.Backspace -> EditorKeyboardAction.DeleteSelection
        else -> null
    }
}
