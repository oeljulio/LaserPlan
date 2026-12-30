package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimDimensionReference
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimTitleBlock
import com.personal.laserplan.geometry.bim.BimAnchorKind
import com.personal.laserplan.geometry.bim.BimDimensionAnchor
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensionOrientation
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimWallDimensions
import com.personal.laserplan.geometry.bim.BimWallRuns
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.BimOpeningId

// Textos, cotas permanentes y cajetín del plano.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

internal fun BimEditorViewModel.selectedText(): BimDraftingText? = state.selectedTextId?.let { id ->
    state.document.draftingItems().firstOrNull { it.id == id } as? BimDraftingText
}

/** El texto se ancla por su esquina inferior izquierda. */
internal fun BimEditorViewModel.textAt(point: BimPoint2, toleranceMm: Double): BimDraftingText? =
    state.document.draftingItems().filterIsInstance<BimDraftingText>()
        .filter { it.levelId == state.activeLevelId && it.id.value !in state.ownedDrafting }
        .firstOrNull {
            point.xMm >= it.anchor.xMm - toleranceMm &&
                point.xMm <= it.anchor.xMm + it.heightMm * 0.55 * it.text.length + toleranceMm &&
                point.yMm >= it.anchor.yMm - toleranceMm &&
                point.yMm <= it.anchor.yMm + it.heightMm + toleranceMm
        }

/** Selecciona un texto o, con nulo, lo suelta. */
fun BimEditorViewModel.selectText(id: BimDraftingId?) {
    state = state.copy(
        selectedTextId = id, textPoint = null, movingText = false, selectedWallId = null,
        selectedOpeningId = null, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null,
        selectedDimensionId = null, propertiesOpen = false,
        message = if (id == null) "Sin selección." else "Texto seleccionado."
    )
}

/** Coloca el texto nuevo o cambia el elegido, con la altura actual en papel. */
fun BimEditorViewModel.saveText(content: String) {
    val value = content.trim()
    if (value.isEmpty()) return
    val height = state.textSizeMm * noteScale()
    val current = selectedText()
    val next = current?.copy(text = value) ?: state.textPoint?.let {
        BimDraftingText(BimDraftingId.generate(), state.activeLevelId, it, value, height)
    } ?: return
    runDimensionEdit("Texto guardado.") { BimCommand.PutDrafting(next) }
    if (current == null) updateSheets(sheets.withTextScale(next.id.value, noteScale()))
    state = state.copy(textPoint = null)
}

/** Altura en papel de los textos; cambia también la del elegido. */
fun BimEditorViewModel.setTextSize(sizeMm: Double) {
    state = state.copy(textSizeMm = sizeMm)
    val current = selectedText() ?: return
    runDimensionEdit("Tamaño cambiado.") {
        BimCommand.PutDrafting(current.copy(heightMm = sizeMm * noteScale()))
    }
    if (state.openView?.asking != true) updateSheets(sheets.withTextScale(current.id.value, noteScale()))
}

/** Activa o cancela la recolocación del texto elegido. */
fun BimEditorViewModel.startMovingText() {
    state = state.copy(
        movingText = !state.movingText,
        message = if (state.movingText) "Texto seleccionado." else "Toca su nuevo sitio."
    )
}

/** Borra el texto elegido o descarta el que se estaba escribiendo. */
fun BimEditorViewModel.deleteText() {
    selectedText()?.let { current ->
        runDimensionEdit("Texto borrado.") { BimCommand.RemoveDrafting(current.id) }
    }
    state = state.copy(selectedTextId = null, textPoint = null)
}

/** Guarda el cajetín y el norte del proyecto. */
fun BimEditorViewModel.setTitleBlock(block: BimTitleBlock) {
    state = state.copy(titleBlock = block)
    savePreferences()
}

internal fun BimEditorViewModel.selectedDimension(): BimDimensionLine? = state.selectedDimensionId?.let { id ->
    state.document.draftingItems().firstOrNull { it.id == id } as? BimDimensionLine
}

internal fun BimEditorViewModel.dimensions() = state.document.draftingItems().filterIsInstance<BimDimensionLine>()
    .filter { it.levelId == state.activeLevelId && it.id.value !in state.ownedDrafting }

internal fun BimEditorViewModel.dimensionAt(point: BimPoint2, toleranceMm: Double): BimDimensionLine? = dimensions()
    .map { it to BimDimensions.layout(state.document, it) }
    .map { (line, layout) -> line to distanceToSegment(point, layout.lineFrom, layout.lineTo) }
    .filter { it.second <= toleranceMm }
    .minByOrNull { it.second }?.first

/** Selecciona una cota o, con nulo, la suelta. */
fun BimEditorViewModel.selectDimension(id: BimDraftingId?) {
    state = state.copy(
        selectedDimensionId = id, movingDimension = false, selectedWallId = null, selectedTextId = null,
        selectedOpeningId = null, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null,
        propertiesOpen = false, message = if (id == null) "Sin selección." else "Cota seleccionada."
    )
}

internal fun BimEditorViewModel.runDimensionEdit(message: String, command: () -> BimCommand) {
    try {
        runWallCommand(command(), message)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo cambiar la cota.")
    }
}

/** Cambia el modelo para que la cota seleccionada mida [valueMm]; [flip] mueve el otro extremo. */
fun BimEditorViewModel.setDimensionValue(valueMm: Double, flip: Boolean = false) {
    val line = selectedDimension() ?: return
    runDimensionEdit("Medida cambiada.") { BimDimensions.change(state.document, line, valueMm, flip) }
}

/** El candado impide cambios que alteren la medida. */
fun BimEditorViewModel.toggleDimensionLock() {
    val line = selectedDimension() ?: return
    runDimensionEdit(if (line.locked) "Cota libre." else "Cota con candado.") {
        BimCommand.PutDrafting(line.copy(locked = !line.locked))
    }
}

/** Activa o cancela la recolocación de la línea de cota. */
fun BimEditorViewModel.startMovingDimension() {
    state = state.copy(
        movingDimension = !state.movingDimension,
        message = if (state.movingDimension) "Cota seleccionada." else "Toca dónde quieres la línea."
    )
}

internal fun BimEditorViewModel.moveDimension(line: BimDimensionLine, point: BimPoint2) {
    val layout = BimDimensions.layout(state.document, line)
    state = state.copy(movingDimension = false)
    runDimensionEdit("Cota movida.") {
        BimCommand.PutDrafting(
            line.copy(offsetMm = BimDimensions.offsetThrough(line, layout.from, layout.to, point))
        )
    }
}

/** Borra la cota seleccionada. */
fun BimEditorViewModel.deleteDimension() {
    val line = selectedDimension() ?: return
    runDimensionEdit("Cota borrada.") { BimCommand.RemoveDrafting(line.id) }
    state = state.copy(selectedDimensionId = null)
}

internal fun BimEditorViewModel.changeCota(next: BimEditorUiState) {
    state = next.copy(cotaStart = null, cotaThrough = null, cotaPending = null)
    savePreferences()
}

/** Referencia de las cotas nuevas; nula, de punto a punto. */
fun BimEditorViewModel.setCotaReference(reference: BimDimensionReference?) = changeCota(state.copy(cotaReference = reference))

fun BimEditorViewModel.setCotaWholeWall(wholeWall: Boolean) = changeCota(state.copy(cotaWholeWall = wholeWall))

fun BimEditorViewModel.toggleCotaCenters() = changeCota(state.copy(cotaCenters = !state.cotaCenters))

fun BimEditorViewModel.setCotaOrientation(orientation: BimDimensionOrientation) =
    changeCota(state.copy(cotaOrientation = orientation))

internal fun BimEditorViewModel.inRoom(): (BimPoint2) -> Boolean {
    val projection = BimPlanProjector.project(state.document, state.activeLevelId)
    return if (projection is BimProjectionOutcome.Success) BimDimensions.roomTest(projection.projection)
    else { _ -> false }
}

/** Separación hacia fuera del muro del primer punto. */
internal fun BimEditorViewModel.defaultOffset(line: BimDimensionLine): Double {
    val anchor = line.from
    val wallId = when (anchor.kind) {
        BimAnchorKind.WALL_START, BimAnchorKind.WALL_END, BimAnchorKind.WALL_LINE ->
            anchor.target?.let { BimWallId(it) }
        BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END ->
            anchor.target?.let { state.document.opening(BimOpeningId(it))?.hostWallId }
        else -> null
    }
    val wall = wallId?.let(state.document::wall) ?: return BimEditorViewModel.DIMENSION_OFFSET_MM
    val a = state.document.node(wall.startNodeId)!!.position
    val b = state.document.node(wall.endNodeId)!!.position
    val (ux, uy) = BimDimensions.direction(line, line.from.point, line.to.point)
    val away = (-(b.yMm - a.yMm) * -uy + (b.xMm - a.xMm) * ux) * (if (anchor.side == 0) 1 else anchor.side)
    return if (away >= 0) BimEditorViewModel.DIMENSION_OFFSET_MM else -BimEditorViewModel.DIMENSION_OFFSET_MM
}

internal fun BimEditorViewModel.newDimension(from: BimDimensionAnchor, to: BimDimensionAnchor, through: BimPoint2?): BimDimensionLine {
    val perpendicular = from.kind.isLine || to.kind.isLine
    val orientation = if (state.cotaReference == null && !perpendicular) state.cotaOrientation
        else BimDimensionOrientation.ALIGNED
    val line = BimDimensionLine(
        BimDraftingId.generate(), state.activeLevelId, from, to, 0.0, orientation
    )
    // Los extremos sobre una línea quedan en el pie de la perpendicular.
    val layout = BimDimensions.layout(state.document, line)
    val placed = line.copy(from = from.copy(point = layout.from), to = to.copy(point = layout.to))
    val offset = if (through == null) defaultOffset(placed)
        else BimDimensions.offsetThrough(placed, layout.from, layout.to, through)
    return placed.copy(offsetMm = offset)
}

internal fun BimEditorViewModel.placeDimension(point: BimPoint2, toleranceMm: Double) {
    try {
        if (state.cotaWholeWall && state.cotaReference != null) placeWallDimensions(point, toleranceMm)
        else placeSingleDimension(point, toleranceMm)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo acotar.")
    }
}

/** Cadena del muro tocado; en un tabique cuenta la cara más cercana al dedo. */
internal fun BimEditorViewModel.placeWallDimensions(point: BimPoint2, toleranceMm: Double) {
    val reference = state.cotaReference ?: return
    val wall = wallAt(point, toleranceMm)
    if (wall == null) {
        state = state.copy(message = "Toca un muro para acotarlo entero.")
        return
    }
    val test = inRoom()
    val interior = BimWallDimensions.interiorSide(state.document, wall.id, test)
    val run = BimWallRuns.of(state.document, wall.id)
    val a = state.document.node(run.startNodeId)!!.position
    val b = state.document.node(run.endNodeId)!!.position
    val touched = if ((b.xMm - a.xMm) * (point.yMm - a.yMm) - (b.yMm - a.yMm) * (point.xMm - a.xMm) >= 0) 1 else -1
    val sides = BimDimensions.facingSides(state.document, wall.id, reference, interior, test)
    val side = if (touched in sides) touched else sides.first()
    val chain = BimDimensions.wholeWall(state.document, wall.id, side, state.cotaCenters)
    var through: BimPoint2? = null
    val commands = chain.zipWithNext().map { (from, to) ->
        val line = newDimension(from, to, through)
        through = through ?: BimDimensions.layout(state.document, line).lineFrom
        BimCommand.PutDrafting(line)
    }
    if (commands.isNotEmpty()) runWallCommand(BimCommand.Batch(commands), "Muro acotado.")
}

internal fun BimEditorViewModel.placeSingleDimension(point: BimPoint2, toleranceMm: Double) {
    state.cotaPending?.let { pending ->
        // Tercer toque: por dónde pasa la línea; no se engancha a nada.
        addDimension(pending.copy(offsetMm = BimDimensions.offsetThrough(
            pending, pending.from.point, pending.to.point, point
        )))
        return
    }
    val reach = maxOf(toleranceMm, 1.0)
    val found = BimDimensions.snap(state.document, state.activeLevelId, state.cotaReference, point, reach, inRoom())
        ?: if (state.cotaReference == null) BimDimensionAnchor(BimAnchorKind.FREE, null, 0, point) else null
    if (found == null) {
        state = state.copy(message = "Acerca el toque a una esquina o a una línea.")
        return
    }
    val start = state.cotaStart
    if (start == null) {
        state = state.copy(cotaStart = found, cotaThrough = null, message = "Toca el segundo punto.")
        return
    }
    val line = newDimension(start, found, state.cotaThrough)
    val layout = BimDimensions.layout(state.document, line)
    // Tocar otra vez la misma referencia o un punto sobre ella cierra la cadena.
    val same = start.kind.isLine && found.kind == start.kind && found.target == start.target &&
        found.side == start.side && found.index == start.index
    if (!same && layout.broken) {
        state = state.copy(message = "Las dos líneas no son paralelas.")
        return
    }
    if (same || layout.valueMm < 1.0) {
        state = state.copy(cotaStart = null, cotaThrough = null, message = "Cadena terminada.")
        return
    }
    if (state.cotaThrough == null) {
        state = state.copy(cotaPending = line, message = "Toca dónde va la línea de cota.")
        return
    }
    addDimension(line)
}

/** Crea la cota y deja su segundo extremo como principio de la siguiente de la cadena. */
private fun BimEditorViewModel.addDimension(line: BimDimensionLine) {
    val through = BimDimensions.layout(state.document, line).lineFrom
    runWallCommand(BimCommand.PutDrafting(line), "Cota creada. Toca otro punto para seguir la cadena.")
    if (state.document.draftingItems().any { it.id == line.id }) {
        state = state.copy(cotaStart = line.to, cotaThrough = through, cotaPending = null)
    }
}

/** Pasa a medir por la siguiente línea y lo recuerda. */
fun BimEditorViewModel.cycleDimensionReference() {
    val all = BimDimensionReference.values()
    state = state.copy(dimensionReference = all[(state.dimensionReference.ordinal + 1) % all.size])
    savePreferences()
}
