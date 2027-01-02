package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimFreeContour
import com.personal.laserplan.geometry.bim.BimOutlines
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSlabHole
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimStairFit
import com.personal.laserplan.geometry.bim.BimStoreys
import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.jts.BimRoomGeometry

// Vista previa común a todas las herramientas de dibujo: mientras el dedo apunta se ve
// dónde quedará cada cosa; al soltar, el toque hace exactamente lo mostrado.

/** Actualiza la vista previa de la herramienta activa; con [point] nulo la borra. */
internal fun BimEditorViewModel.previewTool(point: BimPoint2?, toleranceMm: Double) {
    val tool = state.activeTool
    if (tool == BimEditorTool.SELECT || tool == BimEditorTool.AREA) return
    if (point == null || state.storageError != null || state.migrationRequired) {
        state = state.copy(
            previewPoint = null, snapCandidate = null, previewGhost = null, previewRing = null,
            previewNote = null, openingPreview = null, previewCota = null, previewReference = null,
            previewCotas = emptyList()
        )
        return
    }
    var at: BimPoint2 = point
    var ghost: BimBuildingElement? = null
    var ring: List<BimPoint2>? = null
    var note: String? = null
    var cota: BimDimensionLine? = null
    var reference: BimDimensionAnchor? = null
    var chain = emptyList<BimDimensionLine>()
    try {
        when (tool) {
            BimEditorTool.OPENING -> {
                previewOpening(point, toleranceMm)
                if (state.openingPreview == null) note = "Apunta a un muro"
            }
            BimEditorTool.OBJECT -> {
                val (draft, text) = previewObject(point, toleranceMm)
                ghost = draft
                draft?.let { at = it.location }
                note = text
            }
            BimEditorTool.COLUMN, BimEditorTool.STAIR, BimEditorTool.HOLE -> {
                val existing = elementAt(point, toleranceMm, false)
                val same = tool == BimEditorTool.COLUMN && existing is BimColumn ||
                    tool == BimEditorTool.STAIR && existing is BimStair ||
                    tool == BimEditorTool.HOLE && existing is BimSlabHole
                val cell = if (tool == BimEditorTool.STAIR && !same) {
                    BimStairFit.cell(state.document, state.activeLevelId, point)
                } else null
                when {
                    same -> note = "Suelta para seleccionar"
                    cell != null -> {
                        ring = slabShellsAt(point)
                        note = "Escalera ajustada al recuadro"
                    }
                    tool == BimEditorTool.COLUMN -> {
                        val base = BimBuildingCommands.column(
                            state.document, state.activeLevelId, point, state.building
                        )
                        val column = onAxes(base, toleranceMm) ?: aligned(base, toleranceMm)
                        ghost = column
                        at = column.location
                        if (column.location != point) note = "Ajustado"
                    }
                    else -> {
                        at = nearestNode(point, toleranceMm)
                        ghost = if (tool == BimEditorTool.STAIR) {
                            BimBuildingCommands.stair(state.document, state.activeLevelId, at, state.building)
                        } else BimBuildingCommands.hole(state.document, state.activeLevelId, at, state.building)
                        if (at != point) note = "En la esquina"
                    }
                }
            }
            BimEditorTool.TILING -> {
                ring = BimRoomGeometry.faceAt(faces(), point)?.outerRing
                note = if (ring == null) "Aquí no hay una zona cerrada" else "Esta estancia"
            }
            BimEditorTool.CEILING -> if (state.freeContour) {
                val angle = BimFreeContour.angle(state.document, state.activeLevelId)
                at = BimOutlines.snappedVertex(
                    BimOutlines.references(state.document, state.activeLevelId),
                    emptyList(), -1, point, toleranceMm, angle
                ).first
                ring = state.beamStart?.let { BimFreeContour.rectangle(it, at, angle) }
                note = if (state.beamStart == null) "Primera esquina" else "Esquina opuesta"
            } else {
                ring = BimRoomGeometry.faceAt(faces(), point)?.outerRing
                note = if (ring == null) "Aquí no hay una zona cerrada" else "Esta estancia"
            }
            BimEditorTool.SLAB, BimEditorTool.ROOF -> if (state.freeContour) {
                val angle = BimFreeContour.angle(state.document, state.activeLevelId)
                at = BimOutlines.snappedVertex(
                    BimOutlines.references(state.document, state.activeLevelId),
                    emptyList(), -1, point, toleranceMm, angle
                ).first
                ring = state.beamStart?.let { BimFreeContour.rectangle(it, at, angle) }
                note = if (state.beamStart == null) "Primera esquina" else "Esquina opuesta"
            } else {
                ring = slabShellsAt(point)
                note = if (ring == null) "Aquí no hay un espacio cerrado" else "Dentro de este contorno"
            }
            BimEditorTool.ROOM -> if (state.dividingRooms) {
                val snapped = BimRoomGeometry.snapToBoundary(faces(), point, toleranceMm)
                if (snapped == null) note = "Apunta a la cara de un muro" else at = snapped
            } else {
                ring = BimRoomGeometry.faceAt(faces(), point)?.outerRing
                note = if (ring == null) "Aquí no hay una zona cerrada" else "Este recinto"
            }
            BimEditorTool.BEAM -> {
                val column = BimStoreys.columnsOn(state.document, state.activeLevelId)
                    .map { it.column.location }.filter { it.distanceTo(point) <= maxOf(toleranceMm, 300.0) }
                    .minByOrNull { it.distanceTo(point) }
                at = column ?: nearestNode(point, toleranceMm)
                note = if (column != null) "En el pilar" else if (at != point) "En la esquina" else null
            }
            BimEditorTool.RAILING, BimEditorTool.GATE -> {
                at = nearestNode(point, toleranceMm)
                note = if (at != point) "En la esquina" else null
            }
            BimEditorTool.DIMENSION -> if (state.cotaPending != null) {
                val pending = state.cotaPending!!
                cota = pending.copy(offsetMm = BimDimensions.offsetThrough(
                    pending, pending.from.point, pending.to.point, point
                ))
                note = "Coloca la línea"
            } else if (state.cotaElement.isNotEmpty()) {
                chain = cotaLinesThrough(state.cotaElement, point)
                note = "Suelta para fijar la línea"
            } else when (val target = cotaTarget(point, toleranceMm)) {
                null -> note = "Apunta a un muro, hueco o pilar"
                is BimCotaTarget.Wall -> note = "Acotar este muro"
                is BimCotaTarget.Opening -> note = "Acotar este hueco"
                is BimCotaTarget.Column -> note = "Acotar este pilar"
                is BimCotaTarget.Point -> {
                    val end = target.anchor
                    val free = end.kind == BimAnchorKind.FREE
                    if (!free) at = end.point
                    if (end.kind.isLine) reference = end
                    val start = state.cotaStart
                    var skew = false
                    if (start != null) {
                        val line = newDimension(start, end, state.cotaThrough)
                        val layout = BimDimensions.layout(state.document, line)
                        skew = layout.broken
                        if (!skew && layout.valueMm >= 1.0) {
                            cota = line
                            at = if (end.kind.isLine) layout.to else end.point
                        }
                    }
                    note = when {
                        skew -> "Las líneas no son paralelas"
                        cota != null && (start?.kind?.isLine == true || end.kind.isLine) -> "A escuadra"
                        free -> "Punto libre"
                        end.kind.isLine -> "Línea"
                        else -> "Punto de cota"
                    }
                }
            }
            BimEditorTool.TAG -> note = if (state.tagPending != null) "Suelta para fijar la etiqueta"
                else if (tagTargetAt(point, toleranceMm) != null) "Etiquetar esto"
                else "Apunta a una puerta, ventana, pilar o recinto"
            else -> Unit
        }
    } catch (error: Exception) {
        // La vista previa no avisa: el motivo se muestra al soltar.
        ghost = null
        ring = null
        note = "Aquí no se puede"
    }
    state = state.copy(
        previewPoint = at, previewGhost = ghost, previewRing = ring, previewNote = note,
        previewCota = cota, previewReference = reference, previewCotas = chain
    )
}

private fun BimEditorViewModel.faces(): List<BimRoomFace> {
    val key = state.document.revision to state.activeLevelId
    previewFaces?.takeIf { it.first == key }?.let { return it.second }
    return roomFaces().also { previewFaces = key to it }
}

private fun BimEditorViewModel.slabShellsAt(point: BimPoint2): List<BimPoint2>? {
    val key = state.document.revision to state.activeLevelId
    val shells = previewShells?.takeIf { it.first == key }?.second
        ?: slabShells().also { previewShells = key to it }
    return BimRoomGeometry.shellAt(shells, point)
}
