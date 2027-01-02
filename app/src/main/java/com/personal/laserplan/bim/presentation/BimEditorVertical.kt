package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningPlacement

/** Alzado o sección abierto en la pantalla principal; [before] es lo que se ocultaba antes. */
data class BimOpenVertical(
    val viewId: String,
    val sheetId: String?,
    val before: com.personal.laserplan.geometry.bim.BimVisibility
)

/** Abre un alzado o una sección para trabajar en él; [sheetId] dice de qué lámina viene. */
fun BimEditorViewModel.openVertical(viewId: String, sheetId: String? = null) {
    val view = sheets.view(viewId)?.takeIf { it.kind.isVertical } ?: return
    closeVertical()
    closeView()
    closeSpatialView()
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    vertical = BimOpenVertical(view.id, sheetId, state.visibility)
    state = state.copy(visibility = view.visibility(), message = view.name)
}

/** Vuelve al modelo tal como se veía. */
fun BimEditorViewModel.closeVertical() {
    val open = vertical ?: return
    vertical = null
    selectWall(null)
    state = state.copy(visibility = open.before, message = "Sin selección.")
}

/** Guarda el hueco movido con el dedo en un alzado; si no cabe, no cambia y se dice por qué. */
fun BimEditorViewModel.moveOpeningTo(changed: BimOpening) {
    val old = state.document.openings().firstOrNull { it.id == changed.id } ?: return
    if (old == changed || state.storageError != null || state.migrationRequired) return
    runStyleEdit("Hueco movido. Pulsa Deshacer para volver.") {
        BimOpeningPlacement.put(state.document, changed)
    }
}
