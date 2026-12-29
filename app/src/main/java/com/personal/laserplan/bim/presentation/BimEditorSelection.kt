package com.personal.laserplan.bim.presentation

/** Abre las propiedades de lo seleccionado, igual que un segundo toque. */
fun BimEditorViewModel.openSelectionDetails() {
    state = if (state.selectedWallId != null) state.copy(propertiesOpen = true)
    else state.copy(detailsId = state.selectedOpeningId?.value ?: state.selectedElementId?.value
        ?: state.selectedSlabId?.value)
}

/** Borra el muro, el hueco o el elemento seleccionado; se puede deshacer. */
fun BimEditorViewModel.deleteSelection() {
    when {
        state.selectedOpeningId != null -> deleteSelectedOpening()
        state.selectedElementId != null -> deleteSelectedElement()
        state.selectedWallId != null -> deleteSelectedWall()
    }
}
