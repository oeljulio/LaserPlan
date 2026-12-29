package com.personal.laserplan.bim.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDraftingItem
import com.personal.laserplan.geometry.bim.BimSheetSet

// Cambios de las vistas de impresión y del documento que se hacen desde ellas.

/** Guarda cotas o textos de una vista: copias, nuevos o con otro tamaño, como un solo cambio. */
internal fun BimEditorViewModel.addViewNotes(notes: List<BimDraftingItem>, message: String = "Vista cambiada.") {
    if (notes.isNotEmpty()) runWallCommand(BimCommand.Batch(notes.map { BimCommand.PutDrafting(it) }), message)
}

/**
 * Deshacer y rehacer de una vista abierta. Cada paso recuerda las láminas antes y después
 * y cuántos cambios del documento costó, para deshacer justo lo hecho en la vista.
 */
internal class BimViewHistory(private val viewModel: BimEditorViewModel) {
    private class Step(val before: BimSheetSet, val after: BimSheetSet, val commands: Int)

    private var past by mutableStateOf(listOf<Step>())
    private var future by mutableStateOf(listOf<Step>())
    val canUndo: Boolean get() = past.isNotEmpty()
    val canRedo: Boolean get() = future.isNotEmpty()

    /** Apunta como un solo paso todo lo que haga [change]. */
    fun record(change: () -> Unit) {
        val before = viewModel.sheets
        val revision = viewModel.state.document.revision
        val outer = viewModel.recordingStep
        viewModel.recordingStep = true
        try {
            change()
        } finally {
            viewModel.recordingStep = outer
        }
        push(before, viewModel.sheets, (viewModel.state.document.revision - revision).toInt())
    }

    /** Apunta un paso ya hecho, con [commands] cambios del documento. */
    fun push(before: BimSheetSet, after: BimSheetSet, commands: Int) {
        if (commands == 0 && before == after) return
        past = past + Step(before, after, commands)
        future = emptyList()
    }

    fun undo() {
        val step = past.lastOrNull() ?: return
        repeat(step.commands) { viewModel.undo() }
        viewModel.updateSheets(step.before)
        past = past.dropLast(1)
        future = future + step
    }

    fun redo() {
        val step = future.lastOrNull() ?: return
        repeat(step.commands) { viewModel.redo() }
        viewModel.updateSheets(step.after)
        future = future.dropLast(1)
        past = past + step
    }
}
