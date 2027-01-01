package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCotaChains
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimViewPick
import com.personal.laserplan.geometry.bim.BimWallDimensions
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimWallRuns

/**
 * Lo que acotaría la herramienta Cota al tocar: un elemento entero o un punto (o línea) de
 * una cota por puntos.
 */
internal sealed interface BimCotaTarget {
    data class Wall(val id: BimWallId) : BimCotaTarget
    data class Opening(val id: com.personal.laserplan.geometry.bim.BimOpeningId) : BimCotaTarget
    data class Column(val id: com.personal.laserplan.geometry.bim.BimBuildingId) : BimCotaTarget
    data class Point(val anchor: BimDimensionAnchor) : BimCotaTarget
}

/**
 * Sobre un elemento se acota el elemento; en una esquina, junto a una cara o en el vacío,
 * un punto. Con una cota por puntos empezada, todo toque es un punto.
 */
internal fun BimEditorViewModel.cotaTarget(point: BimPoint2, toleranceMm: Double): BimCotaTarget {
    val reach = maxOf(toleranceMm, 1.0)
    val inRoom = inRoom()
    val level = state.activeLevelId
    val exact = BimDimensions.snap(state.document, level, null, point, reach / 2.0, inRoom)
        ?.takeIf { !it.kind.isLine }
    if (state.cotaStart == null && state.cotaPending == null) {
        (elementAt(point, toleranceMm, false) as? BimColumn)?.let { return BimCotaTarget.Column(it.id) }
        if (exact == null) {
            openingAt(point, toleranceMm)?.let { return BimCotaTarget.Opening(it.id) }
            wallAt(point, toleranceMm)?.let { wall ->
                val a = state.document.node(wall.startNodeId)!!.position
                val b = state.document.node(wall.endNodeId)!!.position
                if (BimViewPick.distance(point, a, b) <= wall.thicknessMm / 2.0) return BimCotaTarget.Wall(wall.id)
            }
        }
    }
    return BimCotaTarget.Point(
        exact
            ?: BimDimensions.snap(state.document, level, state.cotaReference, point, reach, inRoom)
            ?: BimDimensions.snap(state.document, level, null, point, reach, inRoom)
            ?: BimDimensionAnchor(BimAnchorKind.FREE, null, 0, point)
    )
}

internal fun BimEditorViewModel.placeDimension(point: BimPoint2, toleranceMm: Double) {
    try {
        // Tercer toque de una cota por puntos: por dónde pasa la línea; no se engancha a nada.
        if (state.cotaPending != null) return placeCotaLine(point)
        when (val target = cotaTarget(point, toleranceMm)) {
            is BimCotaTarget.Wall -> {
                val side = cotaSide(target.id, point)
                addElementDimensions(
                    BimDimensions.wholeWall(state.document, target.id, side, state.cotaCenters).zipWithNext(),
                    chained = true, done = "Muro acotado."
                )
            }
            is BimCotaTarget.Opening -> {
                val host = state.document.opening(target.id)!!.hostWallId
                addElementDimensions(
                    BimCotaChains.opening(state.document, target.id, cotaSide(host, point), state.cotaCenters),
                    chained = true, done = "Hueco acotado."
                )
            }
            is BimCotaTarget.Column -> addElementDimensions(
                BimCotaChains.column(state.document, state.activeLevelId, target.id, state.cotaReference),
                chained = false, done = "Pilar acotado."
            )
            is BimCotaTarget.Point -> placeCotaPoint(target.anchor)
        }
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo acotar.")
    }
}

/** Lado del muro que se acota: el tocado si vale para la referencia elegida. */
private fun BimEditorViewModel.cotaSide(wallId: BimWallId, point: BimPoint2): Int {
    val test = inRoom()
    val interior = BimWallDimensions.interiorSide(state.document, wallId, test)
    val run = BimWallRuns.of(state.document, wallId)
    val a = state.document.node(run.startNodeId)!!.position
    val b = state.document.node(run.endNodeId)!!.position
    val touched = if ((b.xMm - a.xMm) * (point.yMm - a.yMm) - (b.yMm - a.yMm) * (point.xMm - a.xMm) >= 0) 1 else -1
    val sides = BimDimensions.facingSides(state.document, wallId, state.cotaReference, interior, test)
    return if (touched in sides) touched else sides.first()
}

/** Crea de una vez las cotas de un elemento, sin repetir las que ya están puestas. */
private fun BimEditorViewModel.addElementDimensions(
    pairs: List<Pair<BimDimensionAnchor, BimDimensionAnchor>>, chained: Boolean, done: String
) {
    if (pairs.isEmpty()) {
        state = state.copy(message = "No hay a qué referirlo: acótalo por puntos.")
        return
    }
    var through: BimPoint2? = null
    val commands = pairs.mapNotNull { (from, to) ->
        if (BimCotaChains.exists(state.document, state.activeLevelId, from, to)) return@mapNotNull null
        val line = newDimension(from, to, through)
        if (chained) through = through ?: BimDimensions.layout(state.document, line).lineFrom
        BimCommand.PutDrafting(line)
    }
    if (commands.isEmpty()) state = state.copy(message = "Ya está acotado.")
    else runWallCommand(BimCommand.Batch(commands), done)
}

/** «Listo»: termina la cota por puntos; si faltaba colocar la línea, la pone en su sitio. */
fun BimEditorViewModel.finishDimension() {
    state.cotaPending?.let { addDimension(it) }
    state = state.copy(
        cotaStart = null, cotaThrough = null, cotaPending = null, previewCota = null, previewPoint = null,
        message = "Cota terminada."
    )
}
