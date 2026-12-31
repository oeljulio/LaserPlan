package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimFoundationIds
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallRuns
import java.util.Locale
import kotlin.math.hypot

// Elegir entre lo que se solapa bajo el dedo, y conservar la selección entre 2D y 3D.

/** Clase de lo que se puede elegir en la lista. */
enum class BimPickKind { OPENING, ELEMENT, WALL, FOUNDATION }

/** Una de las cosas que hay bajo el dedo. */
data class BimPick(val kind: BimPickKind, val id: String, val label: String)

/** Distancia a la cara de un muro a la que un toque todavía lo coge: 12 de los 20 dp de tolerancia. */
internal fun wallReach(hitToleranceMm: Double) = hitToleranceMm * 0.6

/**
 * Huecos, objetos, muros y cimientos bajo [point]. El forjado y la estancia no cuentan,
 * porque están en casi todos los toques; el muro de un hueco listado, tampoco.
 */
internal fun BimEditorViewModel.picksAt(point: BimPoint2, toleranceMm: Double): List<BimPick> {
    val document = state.document
    val picks = ArrayList<BimPick>()
    val opening = openingAt(point, toleranceMm)
    opening?.let {
        val label = when (it.type) {
            BimOpeningType.DOOR -> "Puerta "
            BimOpeningType.WINDOW -> "Ventana "
            BimOpeningType.PASSAGE -> "Paso "
        }
        picks += BimPick(BimPickKind.OPENING, it.id.value, label + meters(it.widthMm))
    }
    elementsAt(point, toleranceMm, false).forEach { picks += BimPick(BimPickKind.ELEMENT, it.id.value, it.name) }
    val listed = HashSet<BimWallId>()
    opening?.let { listed += BimWallRuns.of(document, it.hostWallId).wallIds }
    val reach = wallReach(toleranceMm)
    document.walls().filter { it.levelId == state.activeLevelId && it.id.value !in state.hiddenIds }
        .forEach { wall ->
            if (wall.id in listed) return@forEach
            val a = document.node(wall.startNodeId)?.position ?: return@forEach
            val b = document.node(wall.endNodeId)?.position ?: return@forEach
            if (segmentDistance(point, a, b) > wall.thicknessMm / 2.0 + reach) return@forEach
            listed += BimWallRuns.of(document, wall.id).wallIds
            picks += BimPick(
                BimPickKind.WALL, wall.id.value,
                "Muro " + Math.round(wall.thicknessMm) + " mm · " + meters(a.distanceTo(b))
            )
        }
    foundationAt(point)?.let { id ->
        BimFoundationIds.describe(document, id)?.let { picks += BimPick(BimPickKind.FOUNDATION, id, it) }
    }
    return picks
}

private fun meters(mm: Double) = String.format(Locale("es"), "%.2f m", mm / 1000.0)

private fun segmentDistance(p: BimPoint2, a: BimPoint2, b: BimPoint2): Double {
    val dx = b.xMm - a.xMm
    val dy = b.yMm - a.yMm
    val length = dx * dx + dy * dy
    val t = if (length == 0.0) 0.0 else (((p.xMm - a.xMm) * dx + (p.yMm - a.yMm) * dy) / length).coerceIn(0.0, 1.0)
    return hypot(p.xMm - a.xMm - t * dx, p.yMm - a.yMm - t * dy)
}

/** Lo seleccionado, con el mismo identificador que usa la lista. */
internal fun BimEditorViewModel.selectedPickId(): String? = state.selectedOpeningId?.value
    ?: state.selectedElementId?.value ?: state.selectedWallId?.value ?: state.selectedFoundation

/** Selecciona el elemento [pick] de la lista. */
fun BimEditorViewModel.choosePick(pick: BimPick) {
    val picks = state.picks
    when (pick.kind) {
        BimPickKind.OPENING -> selectOpening(BimOpeningId(pick.id))
        BimPickKind.ELEMENT -> selectElement(BimBuildingId(pick.id))
        BimPickKind.WALL -> {
            selectWall(BimWallId(pick.id))
            state = state.copy(propertiesOpen = false)
        }
        BimPickKind.FOUNDATION -> selectFoundation(pick.id)
    }
    state = state.copy(picks = picks, pickedId = pick.id)
}

/** Segundo toque sobre lo elegido en la lista: abre sus propiedades. */
internal fun BimEditorViewModel.openPicked() {
    state = when {
        state.selectedOpeningId != null -> state.copy(detailsId = state.selectedOpeningId?.value)
        state.selectedElementId != null -> state.copy(detailsId = state.selectedElementId?.value)
        state.selectedWallId != null -> state.copy(propertiesOpen = true)
        else -> state
    }
}

/**
 * Pasa a la herramienta Seleccionar para cambiar entre 2D y 3D. Lo que ya estaba
 * seleccionado sigue así, con la ficha compacta.
 */
fun BimEditorViewModel.keepSelectionForViewChange() {
    val before = state
    setTool(BimEditorTool.SELECT)
    if (before.activeTool != BimEditorTool.SELECT) {
        selectWall(null)
        return
    }
    state = state.copy(
        selectedWallId = before.selectedWallId, selectedOpeningId = before.selectedOpeningId,
        selectedElementId = before.selectedElementId, selectedSlabId = before.selectedSlabId,
        selectedFoundation = before.selectedFoundation, propertiesOpen = false, detailsId = null,
        picks = emptyList(), pickedId = null
    )
}
