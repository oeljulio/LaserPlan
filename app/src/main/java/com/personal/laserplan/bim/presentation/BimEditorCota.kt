package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCotaChains
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimPoint2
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
 * Con «Elemento» el toque elige un muro, un hueco o un pilar; con «Puntos», un punto o una
 * línea. Nulo si en modo «Elemento» no se ha tocado nada que acotar.
 */
internal fun BimEditorViewModel.cotaTarget(point: BimPoint2, toleranceMm: Double): BimCotaTarget? {
    if (!state.cotaByPoints) {
        (elementAt(point, toleranceMm, false) as? BimColumn)?.let { return BimCotaTarget.Column(it.id) }
        openingAt(point, toleranceMm)?.let { return BimCotaTarget.Opening(it.id) }
        return wallAt(point, toleranceMm)?.let { BimCotaTarget.Wall(it.id) }
    }
    val reach = maxOf(toleranceMm, 1.0)
    val inRoom = inRoom()
    val level = state.activeLevelId
    // Una esquina bajo el dedo manda sobre la referencia elegida.
    val exact = BimDimensions.snap(state.document, level, null, point, reach / 2.0, inRoom)
        ?.takeIf { !it.kind.isLine }
    return BimCotaTarget.Point(
        exact
            ?: BimDimensions.snap(state.document, level, state.cotaReference, point, reach, inRoom)
            ?: BimDimensions.snap(state.document, level, null, point, reach, inRoom)
            ?: BimDimensionAnchor(BimAnchorKind.FREE, null, 0, point)
    )
}

/** Las cotas de un elemento, con su línea pasando por [through]. */
internal fun BimEditorViewModel.cotaLinesThrough(
    lines: List<BimDimensionLine>, through: BimPoint2
): List<BimDimensionLine> = lines.map {
    val layout = BimDimensions.layout(state.document, it)
    it.copy(offsetMm = BimDimensions.offsetThrough(it, layout.from, layout.to, through))
}

internal fun BimEditorViewModel.placeDimension(point: BimPoint2, toleranceMm: Double) {
    try {
        // Tercer toque de una cota por puntos: por dónde pasa la línea; no se engancha a nada.
        if (state.cotaPending != null) return placeCotaLine(point)
        // Las cotas de un elemento se colocan donde se suelta el dedo.
        if (state.cotaElement.isNotEmpty()) return commitElement(cotaLinesThrough(state.cotaElement, point))
        when (val target = cotaTarget(point, toleranceMm)) {
            null -> state = state.copy(message = "Toca un muro, una puerta, una ventana o un pilar.")
            is BimCotaTarget.Wall -> {
                val side = cotaSide(target.id, point)
                addElementDimensions(
                    BimDimensions.wholeWall(state.document, target.id, side, state.cotaCenters).zipWithNext(),
                    chained = true
                )
            }
            is BimCotaTarget.Opening -> {
                val host = state.document.opening(target.id)!!.hostWallId
                addElementDimensions(
                    BimCotaChains.opening(state.document, target.id, cotaSide(host, point), state.cotaCenters),
                    chained = true
                )
            }
            is BimCotaTarget.Column -> addElementDimensions(
                BimCotaChains.column(state.document, state.activeLevelId, target.id, state.cotaReference),
                chained = false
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

/** Prepara las cotas de un elemento, sin las ya puestas; falta colocar su línea. */
private fun BimEditorViewModel.addElementDimensions(
    pairs: List<Pair<BimDimensionAnchor, BimDimensionAnchor>>, chained: Boolean
) {
    if (pairs.isEmpty()) {
        state = state.copy(message = "No hay a qué referirlo: acótalo con «Puntos».")
        return
    }
    var through: BimPoint2? = null
    val lines = pairs.mapNotNull { (from, to) ->
        if (BimCotaChains.exists(state.document, state.activeLevelId, from, to)) return@mapNotNull null
        val line = newDimension(from, to, through, byPoints = false)
        if (chained) through = through ?: BimDimensions.layout(state.document, line).lineFrom
        line
    }
    state = state.copy(
        cotaElement = lines,
        message = if (lines.isEmpty()) "Ya está acotado." else "Arrastra la línea y suelta donde la quieras."
    )
}

private fun BimEditorViewModel.commitElement(lines: List<BimDimensionLine>) {
    state = state.copy(cotaElement = emptyList(), previewCotas = emptyList())
    runWallCommand(BimCommand.Batch(lines.map { BimCommand.PutDrafting(it) }), "Cota creada.")
}

/** Elige entre acotar elementos enteros o por puntos; abandona lo que estaba a medias. */
fun BimEditorViewModel.setCotaByPoints(byPoints: Boolean) {
    state = state.copy(
        cotaByPoints = byPoints, cotaStart = null, cotaThrough = null, cotaPending = null,
        cotaElement = emptyList(), previewCota = null, previewCotas = emptyList(), previewPoint = null,
        message = if (byPoints) "Toca el primer punto de la cota." else "Toca un muro, un hueco o un pilar."
    )
}

/** «Listo»: termina la cota por puntos; si faltaba colocar la línea, la pone en su sitio. */
fun BimEditorViewModel.finishDimension() {
    state.cotaPending?.let { addDimension(it) }
    if (state.cotaElement.isNotEmpty()) commitElement(state.cotaElement)
    state = state.copy(
        cotaStart = null, cotaThrough = null, cotaPending = null, previewCota = null, previewPoint = null,
        message = "Cota terminada."
    )
}
