package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimCopies
import com.personal.laserplan.geometry.bim.BimPoint2
import kotlin.math.hypot

// Copiar, repetir en fila y mover varios.

/** Elige varios objetos, empezando por el seleccionado; tocar añade o quita. */
fun BimEditorViewModel.startGroup() {
    val first = state.selectedElementId?.let(state.document::element)?.takeIf(BimCopies::copyable) ?: return
    selectWall(null)
    state = state.copy(group = listOf(first.id), message = "Toca más objetos para añadirlos o quitarlos.")
}

fun BimEditorViewModel.endGroup() {
    state = state.copy(group = null)
}

/** Lo elegido que sigue existiendo: deshacer puede haber quitado algo. */
fun BimEditorViewModel.groupIds(): List<BimBuildingId> =
    state.group.orEmpty().filter { state.document.element(it) != null }

internal fun BimEditorViewModel.toggleGroup(point: BimPoint2, toleranceMm: Double) {
    val found = elementsAt(point, toleranceMm, false).filter(BimCopies::copyable)
    val group = groupIds()
    // Con dos solapados, primero quita el que ya estaba.
    val hit = found.firstOrNull { it.id in group } ?: found.firstOrNull() ?: return
    state = state.copy(group = if (hit.id in group) group - hit.id else group + hit.id)
}

private fun BimEditorViewModel.run(message: String, command: () -> com.personal.laserplan.geometry.bim.BimCommand): Boolean {
    val revision = state.document.revision
    try {
        runWallCommand(command(), message)
    } catch (error: Exception) {
        showMessage(error.message ?: "No se pudo aplicar el cambio.")
    }
    return state.document.revision != revision
}

/** Mueve juntos los elegidos. */
fun BimEditorViewModel.moveGroup(dxMm: Double, dyMm: Double): Boolean =
    run("Movidos. Deshacer los devuelve a la vez.") { BimCopies.move(state.document, groupIds(), dxMm, dyMm) }

/**
 * Copia lo elegido o, sin grupo, lo seleccionado, [times] veces separadas [distanceMm]
 * hacia ([ux], [uy]). Un hueco solo se copia a lo largo de su muro.
 */
fun BimEditorViewModel.copySelection(times: Int, distanceMm: Double, ux: Double, uy: Double): Boolean {
    if (!distanceMm.isFinite() || distanceMm <= 0.0) {
        showMessage("Indica una separación de al menos 1 mm.")
        return false
    }
    val message = if (times == 1) "Copiado." else "$times copias creadas."
    val opening = state.selectedOpeningId?.takeIf { state.group == null }?.let(state.document::opening)
    return run(message) {
        if (opening != null) {
            val sign = if (alongWall(ux, uy) < 0.0) -1.0 else 1.0
            BimCopies.openings(state.document, opening.id, times, sign * distanceMm)
        } else {
            val ids = if (state.group != null) groupIds() else listOfNotNull(state.selectedElementId)
            BimCopies.elements(state.document, ids, times, ux * distanceMm, uy * distanceMm)
        }
    }
}

/** Cuánto va la dirección ([ux], [uy]) en el sentido del muro del hueco seleccionado, de -1 a 1. */
internal fun BimEditorViewModel.alongWall(ux: Double, uy: Double): Double {
    val wall = state.selectedOpeningId?.let(state.document::opening)?.let { state.document.wall(it.hostWallId) }
        ?: return 0.0
    val a = state.document.node(wall.startNodeId)?.position ?: return 0.0
    val b = state.document.node(wall.endNodeId)?.position ?: return 0.0
    val length = hypot(b.xMm - a.xMm, b.yMm - a.yMm)
    return if (length == 0.0) 0.0 else (ux * (b.xMm - a.xMm) + uy * (b.yMm - a.yMm)) / length
}
