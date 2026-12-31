package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.wallBaseCommand
import com.personal.laserplan.geometry.bim.BimWallId
import kotlin.math.abs
import com.personal.laserplan.geometry.bim.BimSiteIssue
import com.personal.laserplan.geometry.bim.BimStructureData
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimGridSpec
import com.personal.laserplan.geometry.bim.BimFoundation
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimVent
import com.personal.laserplan.geometry.bim.BimSanitaryGeometry
import com.personal.laserplan.geometry.bim.BimFoundationGeometry
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimLevelCommands

// Ejes de replanteo, avisos y niveles.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

/** Crea, cambia o quita (con `null`) los ejes de replanteo. */
fun BimEditorViewModel.editAxes(selected: BimDraftingId? = null) {
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    state = state.copy(
        axis = BimAxisEdit(selected), selectedElementId = null, selectedSlabId = null,
        message = "Toca un eje y arrástralo, o usa los botones de abajo."
    )
}

fun BimEditorViewModel.closeAxes() {
    state = state.copy(axis = null, message = "Ejes guardados.")
}

fun BimEditorViewModel.updateAxis(edit: BimAxisEdit) {
    state = state.copy(axis = edit)
}

/** Mueve el eje elegido [delta] mm: hacia la derecha o hacia arriba si es positivo. */
fun BimEditorViewModel.moveAxis(delta: Double) {
    val edit = state.axis ?: return
    val id = edit.selected ?: return
    state = state.copy(axis = edit.copy(delta = null))
    if (Math.abs(delta) < 1.0) return
    applyAxis(
        if (edit.withElements) "Eje movido con sus muros y pilares." else "Eje movido."
    ) { BimGridCommands.move(state.document, id, delta, edit.withElements) }
}

fun BimEditorViewModel.addAxis(offset: Double) {
    val edit = state.axis ?: return
    val id = edit.selected ?: return
    state = state.copy(axis = edit.copy(adding = false))
    applyAxis("Eje añadido.") { BimGridCommands.add(state.document, id, offset) }
}

fun BimEditorViewModel.removeAxis() {
    val edit = state.axis ?: return
    val id = edit.selected ?: return
    state = state.copy(axis = edit.copy(selected = null, adding = false))
    applyAxis("Eje borrado.") { BimGridCommands.remove(state.document, id) }
}

internal fun BimEditorViewModel.applyAxis(message: String, command: () -> BimCommand) {
    try {
        runWallCommand(command(), message)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudieron cambiar los ejes.")
    }
}

/** Pone, cambia o quita la cimentación bajo la planta más baja. */
fun BimEditorViewModel.setFoundation(foundation: BimFoundation?, column: BimColumn? = null) {
    val level = state.document.levels().minByOrNull { it.elevationMm } ?: return
    // Los pilares con un tipo quitado vuelven a la zapata general.
    val names = foundation?.types?.map { it.name }.orEmpty().toSet()
    val columns = state.document.elements().filterIsInstance<BimColumn>().mapNotNull { current ->
        val wanted = if (current.id == column?.id) column.footing else current.footing
        val footing = wanted?.takeIf { it in names }
        if (footing == current.footing) null else BimCommand.PutElement(current.copy(footing = footing))
    }
    runWallCommand(
        BimCommand.Batch(columns + BimCommand.PutLevel(level.copy(foundation = foundation))),
        if (foundation == null) "Cimentación quitada." else "Cimentación guardada en «" + level.name + "»."
    )
}

/** Añade una rejilla de la cámara ventilada en el muro exterior más cercano al toque. */
internal fun BimEditorViewModel.placeVent(point: BimPoint2) {
    val level = state.document.levels().minByOrNull { it.elevationMm } ?: return
    val foundation = level.foundation
    val floor = foundation?.sanitary
        ?: return showMessage("Primero activa el forjado sanitario en «Cimientos».")
    val name = generateSequence(1) { it + 1 }.map { "V$it" }.first { wanted -> floor.vents.none { it.name == wanted } }
    val vent = BimVent(name, point)
    val spot = BimFoundationGeometry.shells(state.document, level)
        .mapNotNull { BimSanitaryGeometry.spot(it, vent) }.minByOrNull { it.distanceMm }
    if (spot == null || spot.distanceMm > VENT_REACH_MM) return showMessage("Toca junto a un muro exterior.")
    val updated = foundation.copy(sanitary = floor.copy(vents = floor.vents + vent.copy(location = spot.at)))
    runWallCommand(
        BimCommand.PutLevel(level.copy(foundation = updated)),
        "Rejilla " + name + " puesta. Se quita en «Cimientos»."
    )
}

private const val VENT_REACH_MM = 700.0

/** Guarda los datos de cálculo en la planta activa o en todas. */
fun BimEditorViewModel.setStructure(data: BimStructureData, everyLevel: Boolean) {
    val levels = state.document.levels().filter { everyLevel || it.id == state.activeLevelId }
    runWallCommand(
        BimCommand.Batch(levels.map { BimCommand.PutLevel(it.copy(structure = data.takeUnless { d -> d.isEmpty })) }),
        "Datos de cálculo guardados."
    )
}

/** Va a la planta de un elemento y lo selecciona. */
fun BimEditorViewModel.showElement(levelId: BimLevelId, id: BimBuildingId) {
    state.document.level(levelId)?.let(::showLevel)
    selectElement(id)
    state = state.copy(detailsId = id.value)
}

/** Lleva a lo que señala un aviso de la revisión. */
fun BimEditorViewModel.showIssue(issue: BimSiteIssue) {
    state.document.level(issue.levelId)?.let(::showLevel)
    issue.elementId?.let { showElement(issue.levelId, it) }
    issue.openingId?.let {
        selectOpening(it)
        state = state.copy(detailsId = it.value)
    }
    issue.slabId?.let(::selectSlab)
    state = state.copy(message = issue.message)
}

fun BimEditorViewModel.setGrid(spec: BimGridSpec?) {
    try {
        runWallCommand(
            if (spec == null) BimGridCommands.clear(state.document)
            else BimGridCommands.replace(state.document, spec),
            if (spec == null) "Ejes borrados." else "Ejes guardados."
        )
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudieron crear los ejes.")
    }
}

internal fun BimEditorViewModel.showLevel(level: BimLevel) {
    // Una vista es de su planta: al pasar a otra se vuelve al modelo.
    if (state.openView != null && openDrawingView()?.levelId != level.id.value) closeView()
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    state = state.copy(
        activeLevelId = level.id, selectedElementId = null, projection = null, projectionRevision = null,
        message = level.name + " · cota " + level.elevationMm.toInt() + " mm"
    )
    scheduleProjection()
}

/** Planta nueva encima, vacía o con los muros de la actual. */
fun BimEditorViewModel.addLevel(copyWalls: Boolean) {
    val (level, command) = BimBuildingCommands.addLevel(
        state.document, state.activeLevelId.takeIf { copyWalls },
        state.slabTypeId?.let(state.document::slabType)?.thicknessMm ?: state.slabThicknessMm
    )
    runWallCommand(command, level.name + " creada.")
    if (state.document.level(level.id) != null) showLevel(level)
}

/** Cambia nombre y cota de una planta; lo unido a ella se ajusta. */
fun BimEditorViewModel.updateLevel(name: String, elevationMm: Double, id: BimLevelId = state.activeLevelId) {
    try {
        val command = BimLevelCommands.update(state.document, id, name, elevationMm)
        runWallCommand(command, "Planta guardada.")
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo cambiar la planta.")
    }
}

/** Borra la planta activa con todo su contenido. */
fun BimEditorViewModel.deleteLevel() {
    val level = state.document.level(state.activeLevelId) ?: return
    val command = try {
        BimLevelCommands.delete(state.document, level.id)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo borrar la planta.")
        return
    }
    setTool(BimEditorTool.SELECT)
    selectWall(null)
    runWallCommand(command, level.name + " borrada. Pulsa Deshacer para recuperarla.")
}

/** Cambia de dónde arrancan los muros de [ids]. */
fun BimEditorViewModel.setWallBase(ids: Collection<BimWallId>, onStructure: Boolean) {
    val command = state.document.wallBaseCommand(ids, onStructure) ?: return
    runDimensionEdit(if (onStructure) "Arranca del forjado." else "Arranca del piso terminado.") { command }
}
