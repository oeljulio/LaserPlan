package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDraftingItem

// Cambios del documento que se hacen desde una vista abierta.

/** Añade las copias de cotas y textos que recibe una vista duplicada. */
internal fun BimEditorViewModel.addViewNotes(notes: List<BimDraftingItem>) {
    if (notes.isNotEmpty()) runWallCommand(BimCommand.Batch(notes.map { BimCommand.PutDrafting(it) }), "Vista duplicada.")
}
