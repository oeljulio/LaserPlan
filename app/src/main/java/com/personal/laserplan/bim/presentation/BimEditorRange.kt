package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimDrawingView
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimRangeKind
import com.personal.laserplan.geometry.bim.BimViewKind
import com.personal.laserplan.geometry.bim.BimViewRange

/** Planta cuyo rango se está viendo: su clase, desde qué nivel mide y lo cambiado a mano. */
internal data class BimRangeTarget(
    val kind: BimRangeKind,
    val levelId: BimLevelId,
    /** Dónde se guarda cuando no es una vista. */
    val key: String,
    val range: BimViewRange
)

/** El rango de la vista abierta o, sin ella, de la planta del modelo de clase [kind]. */
internal fun BimEditorUiState.rangeTarget(kind: BimRangeKind, view: BimDrawingView?): BimRangeTarget {
    val lowest = document.levels().minByOrNull { it.elevationMm }?.id ?: activeLevelId
    if (view != null) {
        val shown = when (view.kind) {
            BimViewKind.ROOF -> BimRangeKind.ROOFS
            BimViewKind.FOUNDATION -> BimRangeKind.FOUNDATION
            else -> BimRangeKind.PLAN
        }
        return BimRangeTarget(
            shown, if (shown == BimRangeKind.ROOFS) lowest else activeLevelId, view.id,
            BimViewRange(view.topMm, view.cutHeightMm, view.bottomMm)
        )
    }
    val level = if (kind == BimRangeKind.PLAN) activeLevelId else lowest
    val key = when (kind) {
        BimRangeKind.PLAN -> level.value
        BimRangeKind.FOUNDATION -> "foundation"
        BimRangeKind.ROOFS -> "roofs"
    }
    val stored = workRanges[key] ?: BimViewRange()
    return BimRangeTarget(
        kind, level, key,
        if (kind == BimRangeKind.PLAN) stored.copy(cutMm = levelCuts[level.value]) else stored
    )
}

/** Guarda [range] donde toca; un rango automático borra lo guardado. */
internal fun BimEditorViewModel.setViewRange(target: BimRangeTarget, range: BimViewRange) {
    if (state.openView != null) {
        changeView { it.copy(topMm = range.topMm, cutHeightMm = range.cutMm, bottomMm = range.bottomMm) }
        syncOpenView()
        return
    }
    var cuts = state.levelCuts
    var stored = range
    if (target.kind == BimRangeKind.PLAN) {
        // El corte de cada planta se sigue guardando donde siempre.
        val cut = range.cutMm
        cuts = if (cut == null) cuts - target.levelId.value else cuts + (target.levelId.value to cut)
        stored = range.copy(cutMm = null)
    }
    storeRanges(
        cuts, if (stored.isAutomatic) state.workRanges - target.key else state.workRanges + (target.key to stored)
    )
}

/** Texto de las preferencias: «clave=desde,corte,hasta;…», con huecos para lo automático. */
internal fun encodeRanges(ranges: Map<String, BimViewRange>): String = ranges.entries.joinToString(";") { (key, it) ->
    key + "=" + listOf(it.topMm, it.cutMm, it.bottomMm).joinToString(",") { value -> value?.toString().orEmpty() }
}

internal fun decodeRanges(text: String?): Map<String, BimViewRange> = text.orEmpty().split(';').mapNotNull { entry ->
    val values = entry.substringAfter('=', "").split(',')
        .map { it.toDoubleOrNull()?.takeIf(Double::isFinite) }
    if (values.size != 3) null
    else entry.substringBefore('=') to BimViewRange(values[0], values[1], values[2])
}.toMap()
