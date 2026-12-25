package com.personal.laserplan.geometry.bim

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BimHistoryTest {
    private fun rename(history: BimCommandHistory, name: String) = history.execute(
        BimCommand.PutLevel(history.document.levels().single().copy(name = name))
    )

    private fun name(history: BimCommandHistory) = history.document.levels().single().name

    /** Deshacer dos veces seguidas fallaba: el ChangeSet anterior tiene una revisión ya superada. */
    @Test
    fun severalConsecutiveUndosAndRedosRestoreEveryStep() {
        val history = BimCommandHistory(BimDocument.empty())
        listOf("A", "B", "C").forEach { rename(history, it) }

        for (expected in listOf("B", "A", "Nivel 0")) {
            history.undo()
            assertEquals(expected, name(history))
        }
        assertNull(history.undo())
        for (expected in listOf("A", "B", "C")) {
            history.redo()
            assertEquals(expected, name(history))
        }
        assertNull(history.redo())
        history.undo()
        history.undo()
        history.redo()
        history.undo()
        history.undo()
        assertEquals("Nivel 0", name(history))
        assertEquals(14L, history.document.revision)
    }

    @Test
    fun aNewCommandClearsRedoAndDepthIsBounded() {
        val history = BimCommandHistory(BimDocument.empty(), maxDepth = 2)
        listOf("A", "B", "C").forEach { rename(history, it) }
        history.undo()
        rename(history, "D")
        assertFalse(history.canRedo())
        history.undo()
        history.undo()
        assertFalse(history.canUndo())
        assertEquals("A", name(history))
    }

    @Test
    fun preparingATransitionDoesNotChangeTheHistory() {
        val history = BimHistory.of(BimDocument.empty())
        val step = history.execute(
            BimCommand.PutLevel(history.document.levels().single().copy(name = "A"))
        )
        assertFalse(history.canUndo)
        assertEquals(0L, history.document.revision)
        assertTrue(step.history.canUndo)
        assertFalse(step.history.undo()!!.history.canUndo)
        assertTrue(step.history.canUndo)
    }
}
