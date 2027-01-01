package com.personal.laserplan.bim.presentation

import com.personal.laserplan.bim.presentation.BimEditorViewModel.DragTarget
import com.personal.laserplan.geometry.bim.BimObjects
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimColumnPlacement
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningPlacement

// Arrastrar, girar y soltar objetos en planta.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

/**
 * Toma para arrastrarlo el hueco u objeto seleccionado, si está en [point]; `false` si no.
 * Lo que no está seleccionado no se mueve: ese dedo desplaza el plano.
 */
fun BimEditorViewModel.grabAt(point: BimPoint2, toleranceMm: Double): Boolean {
    dragTarget = null
    // Eligiendo varios, el dedo solo desplaza el plano.
    if (state.group != null) return false
    if (state.storageError != null || state.migrationRequired || outsideOpenView(point)) return false
    val draggingTools = setOf(
        BimEditorTool.SELECT, BimEditorTool.COLUMN, BimEditorTool.STAIR,
        BimEditorTool.HOLE, BimEditorTool.ROOF, BimEditorTool.OBJECT
    )
    if (state.activeTool !in draggingTools) return false
    // La escalera recién puesta por el asistente también se puede recolocar.
    val selected = state.selectedElementId ?: state.stairFit?.stairId
    dragTarget = openingAt(point, toleranceMm)?.takeIf { it.id == state.selectedOpeningId }
        ?.let { DragTarget.Opening(it) }
        ?: elementsAt(point, toleranceMm, false).firstOrNull { it.id == selected }?.let { DragTarget.Element(it) }
    return dragTarget != null
}

/** Toma el objeto seleccionado por su tirador de giro. */
fun BimEditorViewModel.grabSelected(): Boolean {
    val element = state.selectedElementId?.let(state.document::element)
    dragTarget = element?.let { DragTarget.Element(it) }
    return element != null
}

/** Vista previa del arrastre: desplazamiento desde donde se tomó, y el punto bajo el dedo. */
fun BimEditorViewModel.dragBy(dxMm: Double, dyMm: Double, finger: BimPoint2, toleranceMm: Double) {
    when (val target = dragTarget) {
        is DragTarget.Opening -> dragOpening(target.opening, dxMm, dyMm, finger, toleranceMm)
        is DragTarget.Element -> {
            val original = target.element
            val raw = BimElementPlacement.moved(original, dxMm, dyMm)
            val aligned = if (raw is BimColumn && state.snapEnabled) {
                onAxes(raw, toleranceMm) ?: aligned(raw, toleranceMm)
            } else if (raw is BimObject && state.snapEnabled) {
                // Los de pared siguen la cara del muro mientras el dedo esté cerca de él.
                BimObjects.seated(state.document, raw, maxOf(toleranceMm, 400.0))
            } else raw
            val snap = if (!state.snapEnabled || aligned != raw) null else BimElementPlacement.snap(
                state.document, raw, toleranceMm, stackedWith(original).map { it.id }.toSet()
            )
            state = state.copy(
                elementPreview = snap?.element ?: aligned, elementGuides = snap?.guides.orEmpty(),
                message = when {
                    aligned != raw -> "Ajustado."
                    snap?.toWall == true -> "Apoyado en la cara del muro."
                    snap?.guides?.isNotEmpty() == true -> "Alineado con otro objeto."
                    else -> "Suelta para dejarlo aquí."
                }
            )
        }
        null -> return
    }
}

/** Vista previa del giro, con imán a los muros y a los múltiplos de 45°. */
fun BimEditorViewModel.turnTo(degrees: Double) {
    val element = (dragTarget as? DragTarget.Element)?.element ?: return
    val angle = if (state.snapEnabled) {
        BimElementPlacement.magnetAngle(state.document, element.levelId, degrees)
    } else degrees
    val turned = BimElementPlacement.turned(element, angle)
    state = state.copy(
        elementPreview = turned, elementGuides = emptyList(),
        message = "Giro " + Math.round(BimElementPlacement.angle(turned)) + "°."
    )
}

/** Gira 90° el objeto seleccionado. */
fun BimEditorViewModel.turnSelectedElement() {
    val element = state.selectedElementId?.let(state.document::element) ?: return
    commitElement(element, BimElementPlacement.turned(element, BimElementPlacement.angle(element) + 90.0))
}

/** Guarda lo arrastrado; se puede deshacer. */
fun BimEditorViewModel.dropDrag() {
    val target = dragTarget ?: return
    dragTarget = null
    // Al moverlo, la lista de lo solapado deja de valer.
    state = state.copy(picks = emptyList(), pickedId = null)
    when (target) {
        is DragTarget.Element -> {
            val preview = state.elementPreview
            state = state.copy(elementPreview = null, elementGuides = emptyList())
            if (preview == null) return
            if (state.activeTool != BimEditorTool.SELECT) setTool(BimEditorTool.SELECT)
            selectElement(preview.id)
            if (preview != target.element) {
                commitElement(target.element, preview)
                rememberMove(target)
            }
        }
        is DragTarget.Opening -> {
            val preview = state.openingPreview
            state = state.copy(openingPreview = null)
            if (preview == null) return
            if (state.activeTool != BimEditorTool.SELECT) setTool(BimEditorTool.SELECT)
            selectOpening(preview.id)
            if (preview != target.opening) {
                updateOpening(preview)
                rememberMove(target)
            }
        }
    }
}

/** Abandona el arrastre sin cambiar nada. */
fun BimEditorViewModel.cancelDrag() {
    if (dragTarget == null) return
    dragTarget = null
    state = state.copy(elementPreview = null, elementGuides = emptyList(), openingPreview = null)
}

/** El hueco se desliza por su muro y salta a otro si el dedo llega a él. */
internal fun BimEditorViewModel.dragOpening(
    original: BimOpening, dxMm: Double, dyMm: Double, finger: BimPoint2, toleranceMm: Double
) {
    val host = state.document.wall(original.hostWallId) ?: return
    val start = state.document.node(host.startNodeId)!!.position
    val end = state.document.node(host.endNodeId)!!.position
    val length = start.distanceTo(end)
    val ux = (end.xMm - start.xMm) / length
    val uy = (end.yMm - start.yMm) / length
    val wall = wallAt(finger, toleranceMm) ?: host
    // En el mismo muro conserva el punto por el que se tomó.
    val station = original.offsetFromStartMm + original.widthMm / 2.0 + dxMm * ux + dyMm * uy
    val touch = if (wall.id != host.id) finger
    else BimPoint2(start.xMm + ux * station, start.yMm + uy * station)
    try {
        val placed = BimOpeningPlacement.place(
            state.document, wall.id, touch, original.type, original.widthMm, original.heightMm,
            0.0, original.id
        )
        state = state.copy(
            openingPreview = original.copy(
                hostWallId = wall.id, offsetFromStartMm = placed.offsetFromStartMm
            ),
            message = "Suelta para dejar el hueco aquí."
        )
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "Aquí no cabe.")
    }
}

/** Un pilar apilado en varias plantas es uno solo para quien dibuja: se mueve entero. */
internal fun BimEditorViewModel.stackedWith(element: BimBuildingElement): List<BimColumn> =
    if (element !is BimColumn) emptyList() else state.document.elements()
        .filterIsInstance<BimColumn>()
        .filter { it.id != element.id && it.location.distanceTo(element.location) < 1.0 }

internal fun BimEditorViewModel.commitElement(original: BimBuildingElement, moved: BimBuildingElement) {
    val stacked = if (moved !is BimColumn) emptyList() else stackedWith(original)
        .map { BimCommand.PutElement(it.copy(location = moved.location, rotationDeg = moved.rotationDeg)) }
    runWallCommand(
        if (stacked.isEmpty()) BimCommand.PutElement(moved)
        else BimCommand.Batch(listOf(BimCommand.PutElement(moved)) + stacked),
        "«" + original.name + "» colocado." +
            if (stacked.isEmpty()) "" else " También " + stacked.size + " alineado(s) en otras plantas."
    )
}

internal fun BimEditorViewModel.nearestNode(point: BimPoint2, toleranceMm: Double): BimPoint2 =
    state.document.nodes().filter { it.levelId == state.activeLevelId }.map { it.position }
        .filter { it.distanceTo(point) <= toleranceMm }.minByOrNull { it.distanceTo(point) } ?: point

/** El pilar centrado en el cruce de ejes más cercano y orientado con ellos, si lo hay a mano. */
internal fun BimEditorViewModel.onAxes(column: BimColumn, toleranceMm: Double): BimColumn? {
    if (!state.snapEnabled) return null
    val at = BimGridCommands.crossings(BimGridCommands.lines(state.document))
        .filter { it.distanceTo(column.location) <= toleranceMm }
        .minByOrNull { it.distanceTo(column.location) } ?: return null
    val turn = BimGridCommands.spec(state.document)?.angleDeg ?: column.rotationDeg
    return column.copy(location = at, rotationDeg = turn)
}

internal fun BimEditorViewModel.aligned(column: BimColumn, toleranceMm: Double): BimColumn =
    BimColumnPlacement.align(state.document, column, slabShells(), toleranceMm)

fun BimEditorViewModel.deleteSelectedElement() {
    val id = state.selectedElementId ?: return
    // Las zapatas y riostras que usaban el pilar se ajustan en la misma acción.
    val levels = state.document.levels().mapNotNull { level ->
        val foundation = level.foundation ?: return@mapNotNull null
        val pruned = foundation.without(setOf(id))
        if (pruned == foundation) null else BimCommand.PutLevel(level.copy(foundation = pruned))
    }
    val remove = BimCommand.RemoveElement(id)
    runWallCommand(
        if (levels.isEmpty()) remove else BimCommand.Batch(levels + remove),
        "Borrado. Pulsa Deshacer para recuperarlo."
    )
}
