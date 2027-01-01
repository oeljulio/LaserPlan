package com.personal.laserplan.bim.presentation

import kotlin.math.abs
import com.personal.laserplan.geometry.bim.BimFreeContour
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimSpaceVerticalExtent
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimRoomCommands
import com.personal.laserplan.geometry.bim.BimTags
import com.personal.laserplan.geometry.bim.BimSlab
import com.personal.laserplan.geometry.bim.BimSlabCommands
import com.personal.laserplan.geometry.bim.BimSlabId
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimSpaceId
import com.personal.laserplan.geometry.bim.BimSpace
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimOutlines

// Recintos, separadores y forjados.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

/** Zonas cerradas de la planta vigente. */
internal fun BimEditorViewModel.roomFaces(): List<BimRoomFace> {
    val current = state.projection?.takeIf { state.projectionRevision == state.document.revision }
        ?: (BimPlanProjector.project(state.document, state.activeLevelId) as? BimProjectionOutcome.Success)
            ?.projection
    return current?.let { BimRoomGeometry.faces(it.wallRegions, separators()) }.orEmpty()
}

internal fun BimEditorViewModel.roomAt(point: BimPoint2): BimSpace? {
    if (state.document.spaces().isEmpty()) return null
    val face = BimRoomGeometry.faceAt(roomFaces(), point) ?: return null
    return BimRoomCommands.roomIn(state.document, state.activeLevelId, face)
}

internal fun BimEditorViewModel.placeRoom(point: BimPoint2) {
    val face = BimRoomGeometry.faceAt(roomFaces(), point)
    if (face == null) {
        state = state.copy(message = "Ahí no hay una zona cerrada por muros.")
        return
    }
    try {
        val room = BimRoomCommands.create(state.document, state.activeLevelId, face, state.roomName)
            .copy(number = BimTags.nextRoomNumber(state.document))
        runWallCommand(BimCommand.PutSpace(room), "«" + room.name + "» creado.")
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo crear el recinto.")
    }
}

internal fun BimEditorViewModel.slabShells(): List<List<BimPoint2>> {
    val current = state.projection?.takeIf { state.projectionRevision == state.document.revision }
        ?: (BimPlanProjector.project(state.document, state.activeLevelId) as? BimProjectionOutcome.Success)
            ?.projection
    return current?.let { BimRoomGeometry.shells(it.wallRegions) }.orEmpty()
}

internal fun BimEditorViewModel.slabAt(point: BimPoint2): BimSlab? {
    if (state.document.slabs().isEmpty()) return null
    // Primero los de contorno propio, que pueden estar fuera de los muros.
    val hidden = state.hiddenIds
    state.document.slabs().firstOrNull {
        it.levelId == state.activeLevelId && it.id.value !in hidden && it.outline.isNotEmpty() &&
            BimRoomGeometry.shellAt(listOf(it.outline), point) != null
    }?.let { return it }
    val ring = BimRoomGeometry.shellAt(slabShells(), point) ?: return null
    return BimSlabCommands.slabIn(state.document, state.activeLevelId, ring)?.takeIf { it.id.value !in hidden }
}

fun BimEditorViewModel.toggleFreeContour() {
    val free = !state.freeContour
    state = state.copy(
        freeContour = free, beamStart = null,
        message = if (free) "Toca una esquina y después la opuesta." else "Toca dentro del edificio."
    )
}

/** Dos esquinas opuestas; se engancha a muros, pilares, ejes y contornos, y no solapa lo existente. */
internal fun BimEditorViewModel.placeFree(point: BimPoint2, toleranceMm: Double) {
    val levelId = state.activeLevelId
    val angle = BimFreeContour.angle(state.document, levelId)
    val at = BimOutlines.snappedVertex(
        BimOutlines.references(state.document, levelId), emptyList(), -1, point, toleranceMm, angle
    ).first
    val start = state.beamStart
    if (start == null) {
        state = state.copy(beamStart = at, message = "Toca la esquina opuesta.")
        return
    }
    val ring = BimFreeContour.rectangle(start, at, angle)
    if (ring == null) {
        state = state.copy(beamStart = null, message = "Demasiado pequeño: empieza otra vez.")
        return
    }
    try {
        val shells = slabShells()
        fun own(outline: List<BimPoint2>, location: BimPoint2) =
            outline.ifEmpty { BimRoomGeometry.shellAt(shells, location).orEmpty() }
        val roof = state.activeTool == BimEditorTool.ROOF
        val taken = if (roof) {
            state.document.elements().filterIsInstance<BimRoof>().filter { it.levelId == levelId }
                .map { own(it.outline, it.location) }
        } else {
            state.document.slabs().filter { it.levelId == levelId }.map { own(it.outline, it.location) }
        }.filter { it.isNotEmpty() }
        val outline = BimFreeContour.without(ring, taken)
        val note = if (abs(BimRoomGeometry.signedArea(outline) - BimRoomGeometry.signedArea(ring)) > 1.0) {
            " Recortado para no solapar lo que ya había."
        } else ""
        val centre = BimPoint2(outline.sumOf { it.xMm } / outline.size, outline.sumOf { it.yMm } / outline.size)
        if (roof) {
            val element = BimBuildingCommands.roof(
                state.document, levelId, centre, state.building,
                state.roofTypeId?.let(state.document::slabType)
            ).copy(outline = outline, overhangMm = 0.0)
            checkRoof(element)
            runWallCommand(
                BimBuildingCommands.put(state.document, element), "«" + element.name + "» creada." + note
            )
        } else {
            val type = state.slabTypeId?.let(state.document::slabType)
            val used = state.document.slabs().map { it.name }.toSet()
            val slab = BimSlab(
                BimSlabId.generate(), generateSequence(1) { it + 1 }.map { "Forjado $it" }.first { it !in used },
                levelId, centre, type?.thicknessMm ?: state.slabThicknessMm, typeId = type?.id, outline = outline
            )
            runWallCommand(BimCommand.PutSlab(slab), "«" + slab.name + "» creado." + note)
        }
        state = state.copy(beamStart = null)
    } catch (error: Exception) {
        state = state.copy(beamStart = null, message = error.message ?: "No se pudo crear el contorno.")
    }
}

internal fun BimEditorViewModel.placeSlab(point: BimPoint2) {
    val existing = slabAt(point)
    if (existing != null) {
        editOutline(BimOutlineEdit(slabId = existing.id), existing.name)
        return
    }
    try {
        val slab = BimSlabCommands.create(
            state.document, state.activeLevelId, slabShells(), point, state.slabThicknessMm,
            state.slabTypeId?.let(state.document::slabType)
        )
        runWallCommand(BimCommand.PutSlab(slab), "«" + slab.name + "» creado. Míralo en 3D.")
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo crear el forjado.")
    }
}

fun BimEditorViewModel.setRoomName(name: String) {
    state = state.copy(roomName = name, dividingRooms = false, separatorStart = null)
}

/** Pasa a trazar líneas divisorias. */
fun BimEditorViewModel.startDividing() {
    state = state.copy(dividingRooms = true, separatorStart = null, message = "Toca los dos extremos de la línea.")
}

internal fun BimEditorViewModel.separators() = state.document.draftingItems()
    .filterIsInstance<BimRoomSeparator>().filter { it.levelId == state.activeLevelId }

internal fun BimEditorViewModel.separatorAt(point: BimPoint2, toleranceMm: Double) =
    separators().map { it to distanceToSegment(point, it.start, it.end) }
        .filter { it.second <= toleranceMm }.minByOrNull { it.second }?.first

internal fun BimEditorViewModel.placeSeparatorPoint(point: BimPoint2, toleranceMm: Double) {
    val faces = roomFaces()
    var target = BimRoomGeometry.snapToBoundary(faces, point, toleranceMm)
    if (target == null) {
        state = state.copy(message = "Toca sobre la cara de un muro.")
        return
    }
    val first = state.separatorStart
    if (first == null) {
        state = state.copy(separatorStart = target, message = "Toca el otro extremo.")
        return
    }
    // Se endereza si casi es horizontal o vertical y sigue cayendo sobre una cara.
    val level = if (abs(target.yMm - first.yMm) < abs(target.xMm - first.xMm)) {
        BimPoint2(target.xMm, first.yMm)
    } else {
        BimPoint2(first.xMm, target.yMm)
    }
    if (level.distanceTo(target) <= toleranceMm) {
        BimRoomGeometry.snapToBoundary(faces, level, STRAIGHTEN_MM)?.takeIf { it.distanceTo(level) <= STRAIGHTEN_MM }
            ?.let { target = level }
    }
    val line = BimRoomSeparator(BimDraftingId.generate(), state.activeLevelId, first, target!!)
    runWallCommand(BimCommand.PutDrafting(line), "Línea divisoria creada.")
    state = state.copy(separatorStart = null)
}

fun BimEditorViewModel.selectSeparator(id: BimDraftingId?) {
    state = state.copy(
        selectedSeparatorId = id, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedOpeningId = null, selectedWallId = null,
        propertiesOpen = false, editingTypeId = null, editingSlabTypeId = null, editingStyleId = null,
        message = if (id == null) "Sin selección." else "Línea divisoria seleccionada."
    )
}

fun BimEditorViewModel.deleteSelectedSeparator() {
    val id = state.selectedSeparatorId ?: return
    runWallCommand(BimCommand.RemoveDrafting(id), "Línea borrada. Pulsa Deshacer para recuperarla.")
    state = state.copy(selectedSeparatorId = null)
}

fun BimEditorViewModel.selectSpace(id: BimSpaceId?) {
    state = state.copy(
        selectedSpaceId = id, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null, selectedOpeningId = null, selectedWallId = null, propertiesOpen = false,
        editingTypeId = null, editingSlabTypeId = null, editingStyleId = null,
        message = if (id == null) "Sin selección." else "Recinto seleccionado."
    )
}

/** Cambia nombre y altura libre del recinto seleccionado. */
fun BimEditorViewModel.updateSelectedSpace(name: String, heightMm: Double?, number: String? = null) {
    val room = state.selectedSpaceId?.let(state.document::space) ?: return
    if (name.isBlank() || heightMm == null || !heightMm.isFinite() || heightMm <= 0.0) {
        state = state.copy(message = "Indica un nombre y una altura válida en milímetros.")
        return
    }
    runWallCommand(
        BimCommand.PutSpace(
            room.copy(
                name = name.trim(), verticalExtent = BimSpaceVerticalExtent.Unconnected(heightMm),
                number = number?.trim()?.take(12) ?: room.number
            )
        ),
        state.document.spaces().firstOrNull {
            it.id != room.id && !number.isNullOrBlank() && it.number == number.trim()
        }?.let { "Ojo: «" + it.name + "» ya tiene ese número." } ?: "Recinto actualizado."
    )
}

fun BimEditorViewModel.deleteSelectedSpace() {
    val id = state.selectedSpaceId ?: return
    runWallCommand(BimCommand.RemoveSpace(id), "Recinto borrado. Pulsa Deshacer para recuperarlo.")
    if (state.document.space(id) == null) state = state.copy(selectedSpaceId = null)
}
