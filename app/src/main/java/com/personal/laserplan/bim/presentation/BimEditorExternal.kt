package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand

/**
 * Aplica un lote llegado de fuera (Claude) como una sola operación, que «Deshacer»
 * revierte entera. Falla si el modelo ya no está en [revision].
 */
fun BimEditorViewModel.applyExternal(command: BimCommand, revision: Long): Long {
    check(state.storageError == null && !state.migrationRequired) { "El proyecto abierto no se puede modificar." }
    val result = session.dispatch(command, revision)
    commitDocument(
        result.document, selectedWallId = state.selectedWallId,
        message = "Claude modificó el modelo. «Deshacer» lo revierte.", adopt = false
    )
    return result.document.revision
}
