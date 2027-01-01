package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimTag
import com.personal.laserplan.geometry.bim.BimTagTarget
import com.personal.laserplan.geometry.bim.BimTags
import com.personal.laserplan.geometry.jts.BimRoomGeometry

/** Las etiquetas de la planta que se ve. */
internal fun BimEditorUiState.shownTags(): List<BimTag> = document.draftingItems().filterIsInstance<BimTag>()
    .filter { it.levelId == activeLevelId && it.id.value !in ownedDrafting && it.targetId !in hiddenIds }

/** El pilar, hueco o recinto que hay bajo el dedo. */
internal fun BimEditorViewModel.tagTargetAt(point: BimPoint2, toleranceMm: Double): Pair<BimTagTarget, String>? {
    (elementAt(point, toleranceMm, false) as? BimColumn)?.let { return BimTagTarget.COLUMN to it.id.value }
    openingAt(point, toleranceMm)?.let { return BimTagTarget.OPENING to it.id.value }
    val faces = roomFaces()
    val face = BimRoomGeometry.faceAt(faces, point) ?: return null
    return state.document.spaces().firstOrNull { room ->
        room.levelId == state.activeLevelId && room.location?.let { BimRoomGeometry.faceAt(faces, it) } == face
    }?.let { BimTagTarget.ROOM to it.id.value }
}

/** La etiqueta puesta que hay bajo el dedo. */
internal fun BimEditorViewModel.tagAt(point: BimPoint2, toleranceMm: Double): BimTag? = state.shownTags()
    .mapNotNull { tag -> BimTags.position(state.document, tag)?.let { tag to it.distanceTo(point) } }
    .filter { it.second <= maxOf(toleranceMm, 1.0) }.minByOrNull { it.second }?.first

/**
 * Primer toque: elige el elemento o coge una etiqueta puesta. Segundo: la deja donde se
 * suelta el dedo.
 */
internal fun BimEditorViewModel.placeTag(point: BimPoint2, toleranceMm: Double) {
    try {
        state.tagPending?.let { pending ->
            commitTag(BimTags.moved(state.document, pending, point))
            return
        }
        val touched = tagAt(point, toleranceMm)
        val target = touched?.let { it.target to it.targetId } ?: tagTargetAt(point, toleranceMm)
        if (target == null) {
            state = state.copy(message = "Toca una puerta, ventana, pilar o recinto.")
            return
        }
        val existing = touched ?: state.shownTags().firstOrNull { it.target == target.first && it.targetId == target.second }
        val found = existing ?: BimTags.draft(
            state.document, state.activeLevelId, target.first, target.second, roomFaces(), state.tagLeader
        )
        // En un recinto el campo enseña su número, o el que va a recibir.
        val tag = found?.let {
            if (it.target != BimTagTarget.ROOM) it
            else it.copy(code = BimTags.automaticCode(state.document, it)
                .ifBlank { BimTags.nextRoomNumber(state.document) })
        }
        state = if (tag == null) state.copy(message = "Este hueco no lleva código.")
        else state.copy(
            tagPending = tag, tagLeader = tag.leader,
            message = "Arrastra la etiqueta y suelta donde la quieras."
        )
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo etiquetar.")
    }
}

private fun BimEditorViewModel.commitTag(tag: BimTag) {
    val back = state.tagFromSelect
    state = state.copy(tagPending = null, previewPoint = null)
    // Sin cambios no hay nada que anotar ni que deshacer.
    val commands = BimTags.commands(state.document, listOf(tag)).filterNot { command ->
        command is BimCommand.PutDrafting && state.document.draftingItems().any { it == command.value }
    }
    if (commands.isNotEmpty()) {
        val twin = state.document.spaces().firstOrNull {
            tag.target == BimTagTarget.ROOM && it.id.value != tag.targetId && it.number == tag.code.trim()
        }
        runWallCommand(
            commands.singleOrNull() ?: BimCommand.Batch(commands),
            if (twin == null) "Etiqueta puesta." else "Ojo: «" + twin.name + "» ya tiene ese número."
        )
    }
    if (back) setTool(BimEditorTool.SELECT)
}

/** «Listo»: deja la etiqueta donde está. */
fun BimEditorViewModel.finishTag() {
    state.tagPending?.let { commitTag(it) }
}

fun BimEditorViewModel.setTagCode(code: String) {
    state.tagPending?.let { state = state.copy(tagPending = it.copy(code = code.take(12))) }
}

fun BimEditorViewModel.setTagLeader(leader: Boolean) {
    state = state.copy(tagLeader = leader, tagPending = state.tagPending?.copy(leader = leader))
}

/** Borra la etiqueta cogida, o la abandona si aún no estaba puesta. */
fun BimEditorViewModel.deleteTag() {
    val pending = state.tagPending ?: return
    val back = state.tagFromSelect
    state = state.copy(tagPending = null, previewPoint = null)
    if (state.document.draftingItems().any { it.id == pending.id }) {
        runWallCommand(BimCommand.RemoveDrafting(pending.id), "Etiqueta borrada.")
    }
    if (back) setTool(BimEditorTool.SELECT)
}

/** «Todas»: etiqueta de una vez lo que en la planta no tiene etiqueta. */
fun BimEditorViewModel.tagAll() {
    try {
        val done = state.shownTags().map { it.target to it.targetId }.toSet()
        val faces = roomFaces()
        val tags = BimTags.taggable(state.document, state.activeLevelId)
            .filter { it !in done && it.second !in state.hiddenIds }
            .mapNotNull { (target, id) ->
                BimTags.draft(state.document, state.activeLevelId, target, id, faces, state.tagLeader)
            }
        val commands = BimTags.commands(state.document, tags)
        state = state.copy(tagPending = null)
        if (commands.isEmpty()) state = state.copy(message = "No queda nada por etiquetar.")
        else runWallCommand(BimCommand.Batch(commands), "Etiquetas puestas: " + tags.size + ".")
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo etiquetar.")
    }
}
