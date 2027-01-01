package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

// Distancia al mover y toque con dos dedos.

/** Lo movido por último arrastrando: dónde estaba y en qué revisión quedó. */
data class BimLastMove(
    val id: String,
    val element: BimBuildingElement?,
    val opening: BimOpening?,
    val distanceMm: Double,
    val revision: Long,
    /** Para un muro, la dirección (de longitud 1) en la que se desplazó. */
    val wallDirection: Pair<Double, Double>? = null
)

/** Distancia entre el objeto y el lugar donde estaba; nulo si no se ha desplazado o ha cambiado de muro. */
private fun distance(original: BimBuildingElement, moved: BimBuildingElement): Double? =
    hypot(moved.location.xMm - original.location.xMm, moved.location.yMm - original.location.yMm)
        .takeIf { it >= 0.5 }

private fun distance(original: BimOpening, moved: BimOpening): Double? =
    if (moved.hostWallId != original.hostWallId) null
    else abs(moved.offsetFromStartMm - original.offsetFromStartMm).takeIf { it >= 0.5 }

/** Distancia que lleva recorrida lo que se está arrastrando. */
fun BimEditorViewModel.draggedDistanceMm(): Double? = when (val target = dragTarget) {
    is BimEditorViewModel.DragTarget.Element -> state.elementPreview?.let { distance(target.element, it) }
    is BimEditorViewModel.DragTarget.Opening -> state.openingPreview?.let { distance(target.opening, it) }
    null -> null
}

/** Anota lo que acaba de soltarse, si de verdad se ha movido. */
internal fun BimEditorViewModel.rememberMove(target: BimEditorViewModel.DragTarget) {
    val move = when (target) {
        is BimEditorViewModel.DragTarget.Element -> state.document.element(target.element.id)?.let { now ->
            distance(target.element, now)?.let {
                BimLastMove(now.id.value, target.element, null, it, state.document.revision)
            }
        }
        is BimEditorViewModel.DragTarget.Opening -> state.document.opening(target.opening.id)?.let { now ->
            distance(target.opening, now)?.let {
                BimLastMove(now.id.value, null, target.opening, it, state.document.revision)
            }
        }
    }
    state = state.copy(lastMove = move)
}

/** Anota el muro que acaba de desplazarse ([dxMm], [dyMm]). */
internal fun BimEditorViewModel.rememberWallMove(dxMm: Double, dyMm: Double) {
    val id = state.selectedWallId ?: return
    val length = hypot(dxMm, dyMm)
    state = state.copy(
        lastMove = BimLastMove(
            id.value, null, null, length, state.document.revision, dxMm / length to dyMm / length
        )
    )
}

/** El último movimiento, mientras siga seleccionado lo que se movió y no se haya cambiado nada más. */
fun BimEditorViewModel.editableMove(): BimLastMove? = state.lastMove?.takeIf {
    state.activeTool == BimEditorTool.SELECT && it.revision == state.document.revision && it.id == selectedPickId()
}

/** Deja lo movido a [distanceMm] de donde estaba, en la misma dirección. */
fun BimEditorViewModel.setMoveDistance(distanceMm: Double) {
    val move = editableMove() ?: return
    if (!distanceMm.isFinite() || distanceMm < 0.0) return showMessage("Indica una distancia válida.")
    val before = state.document.revision
    val element = move.element
    val opening = move.opening
    val direction = move.wallDirection
    if (direction != null) {
        val delta = distanceMm - move.distanceMm
        if (delta != 0.0) moveSelectedWall(direction.first * delta, direction.second * delta)
    } else if (element != null) {
        val now = state.document.element(BimBuildingId(move.id)) ?: return
        val dx = now.location.xMm - element.location.xMm
        val dy = now.location.yMm - element.location.yMm
        val length = hypot(dx, dy)
        val x = element.location.xMm + dx / length * distanceMm - now.location.xMm
        val y = element.location.yMm + dy / length * distanceMm - now.location.yMm
        commitElement(now, BimElementPlacement.moved(now, x, y))
    } else if (opening != null) {
        val now = state.document.opening(BimOpeningId(move.id)) ?: return
        val side = sign(now.offsetFromStartMm - opening.offsetFromStartMm)
        updateOpening(now.copy(offsetFromStartMm = opening.offsetFromStartMm + side * distanceMm))
    }
    // A distancia cero ya no hay dirección que seguir.
    if (state.document.revision != before) {
        state = state.copy(
            lastMove = move.takeIf { distanceMm >= 0.5 }
                ?.copy(distanceMm = distanceMm, revision = state.document.revision)
        )
    }
}

/** Toque con dos dedos: abandona lo empezado o, si no hay nada a medias, deshace. */
fun BimEditorViewModel.twoFingerTap() {
    if (!state.twoFingerUndo) return
    val started = state.pendingWallStart != null || state.beamStart != null || state.cotaStart != null ||
        state.cotaElement.isNotEmpty() || state.tagPending != null ||
        state.separatorStart != null || state.pendingStart != null || state.pendingConnection != null ||
        state.divertPipe != null || state.trapdoorCeiling != null
    if (started) {
        setTool(state.activeTool)
        showMessage("Cancelado.")
    } else if (viewHistory?.canUndo ?: state.canUndo) {
        undoHere()
        showMessage("Deshecho. Toca ↷ para rehacer.")
    }
}

/** Activa o desactiva el toque con dos dedos; queda guardado. */
fun BimEditorViewModel.toggleTwoFingerUndo() {
    state = state.copy(twoFingerUndo = !state.twoFingerUndo)
    savePreferences()
}
