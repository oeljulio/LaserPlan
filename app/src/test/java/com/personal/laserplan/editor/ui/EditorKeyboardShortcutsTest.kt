package com.personal.laserplan.editor.ui

import androidx.compose.ui.input.key.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EditorKeyboardShortcutsTest {

    @Test
    fun flechasDesplazanViewportEnCuatroDirecciones() {
        assertEquals(
            EditorKeyboardAction.Pan(-EditorKeyboardShortcuts.PAN_STEP_PX, 0.0),
            EditorKeyboardShortcuts.actionForKey(Key.DirectionLeft)
        )
        assertEquals(
            EditorKeyboardAction.Pan(EditorKeyboardShortcuts.PAN_STEP_PX, 0.0),
            EditorKeyboardShortcuts.actionForKey(Key.DirectionRight)
        )
        assertEquals(
            EditorKeyboardAction.Pan(0.0, -EditorKeyboardShortcuts.PAN_STEP_PX),
            EditorKeyboardShortcuts.actionForKey(Key.DirectionUp)
        )
        assertEquals(
            EditorKeyboardAction.Pan(0.0, EditorKeyboardShortcuts.PAN_STEP_PX),
            EditorKeyboardShortcuts.actionForKey(Key.DirectionDown)
        )
    }

    @Test
    fun zoomConSignoIgualOMenosYTecladoNumerico() {
        assertEquals(
            EditorKeyboardAction.Zoom(1.2),
            EditorKeyboardShortcuts.actionForKey(Key.Equals)
        )
        assertEquals(
            EditorKeyboardAction.Zoom(1.2),
            EditorKeyboardShortcuts.actionForKey(Key.Plus)
        )
        assertEquals(
            EditorKeyboardAction.Zoom(1.2),
            EditorKeyboardShortcuts.actionForKey(Key.NumPadAdd)
        )
        assertEquals(
            EditorKeyboardAction.Zoom(0.8),
            EditorKeyboardShortcuts.actionForKey(Key.Minus)
        )
        assertEquals(
            EditorKeyboardAction.Zoom(0.8),
            EditorKeyboardShortcuts.actionForKey(Key.NumPadSubtract)
        )
    }

    @Test
    fun escapeYborrarTienenAccionesDeterministas() {
        assertEquals(
            EditorKeyboardAction.CancelOrExit,
            EditorKeyboardShortcuts.actionForKey(Key.Escape)
        )
        assertEquals(
            EditorKeyboardAction.DeleteSelection,
            EditorKeyboardShortcuts.actionForKey(Key.Delete)
        )
        assertEquals(
            EditorKeyboardAction.DeleteSelection,
            EditorKeyboardShortcuts.actionForKey(Key.Backspace)
        )
    }

    @Test
    fun teclasNoMapeadasNoConsumenElEvento() {
        assertNull(EditorKeyboardShortcuts.actionForKey(Key.Tab))
    }
}
