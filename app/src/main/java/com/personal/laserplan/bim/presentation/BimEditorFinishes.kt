package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPartKind
import com.personal.laserplan.geometry.bim.BimPartTypeCommands
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimCeilingFinish
import com.personal.laserplan.geometry.bim.BimFinishGeometry
import com.personal.laserplan.geometry.bim.BimFreeContour
import com.personal.laserplan.geometry.bim.BimOutlines
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.jts.BimRoomGeometry

// Falsos techos y alicatados.

/** Altura libre con la que se coloca un falso techo interior. */
private const val CEILING_HEIGHT_MM = 2500.0

/** Altura libre con la que se dibuja un techo exterior de friso. */
private const val SOFFIT_HEIGHT_MM = 2100.0

private fun BimEditorViewModel.finishName(base: String): String {
    val used = state.document.elements().map { it.name }.toSet()
    return generateSequence(1) { it + 1 }.map { "$base $it" }.first { it !in used }
}

private fun BimEditorViewModel.putFinish(element: BimBuildingElement, message: String) =
    runWallCommand(BimBuildingCommands.put(state.document, element), message)

/**
 * Toque con la herramienta Falso techo o Alicatado: crea el acabado de la estancia tocada o
 * selecciona el que ya tiene. Con «Sin muros» el falso techo se dibuja por dos esquinas.
 */
internal fun BimEditorViewModel.placeFinish(point: BimPoint2, toleranceMm: Double) {
    val level = state.activeLevelId
    val ceiling = state.activeTool == BimEditorTool.CEILING
    val pending = state.trapdoorCeiling?.let { state.document.element(it) as? BimCeiling }
    if (ceiling && pending != null) {
        state = state.copy(trapdoorCeiling = null)
        putFinish(pending.copy(trapdoors = pending.trapdoors + point), "Trampilla añadida.")
        setTool(BimEditorTool.SELECT)
        selectElement(pending.id)
        return
    }
    if (ceiling && state.freeContour) return placeSoffit(point, toleranceMm)
    try {
        val room = BimFinishGeometry.room(state.document, level, point)
            ?: return showMessage(
                if (ceiling) "Toca dentro de una estancia cerrada, o activa «Sin muros» para un techo exterior."
                else "Toca dentro de una estancia cerrada."
            )
        fun inRoom(at: BimPoint2) = BimRoomGeometry.shellAt(listOf(room.first), at) != null
        val existing = state.document.elements().firstOrNull {
            it.levelId == level && inRoom(it.location) &&
                if (ceiling) it is BimCeiling && it.outline.isEmpty() else it is BimTiling
        }
        if (existing != null) {
            setTool(BimEditorTool.SELECT)
            selectElement(existing.id)
            return
        }
        if (ceiling) {
            val sloped = BimFinishGeometry.underSlope(state.document, level, point)
            val element = typedFinish(
                BimCeiling(
                    BimBuildingId.generate(), finishName("Falso techo"), level, point,
                    if (sloped) null else CEILING_HEIGHT_MM
                ),
                state.building.ceilingTypeId, BimPartKind.CEILING
            )
            putFinish(element, "«" + element.name + "» creado" + if (sloped) ", inclinado como la cubierta." else ".")
        } else {
            val element = typedFinish(
                BimTiling(BimBuildingId.generate(), finishName("Alicatado"), level, point),
                state.building.tilingTypeId, BimPartKind.TILING
            )
            putFinish(element, "«" + element.name + "» creado.")
        }
    } catch (error: Exception) {
        showMessage(error.message ?: "No se pudo crear el acabado.")
    }
}

/** El acabado nuevo sale con el último tipo usado de su clase, si sigue existiendo. */
private fun BimEditorViewModel.typedFinish(
    element: BimBuildingElement, typeId: String?, kind: BimPartKind
): BimBuildingElement = BimPartTypeCommands.find(state.document, typeId, kind)
    ?.let { BimPartTypeCommands.applied(element, it) } ?: element

/** Techo exterior por dos esquinas opuestas, de friso y con faldón en sus lados libres. */
private fun BimEditorViewModel.placeSoffit(point: BimPoint2, toleranceMm: Double) {
    val level = state.activeLevelId
    val angle = BimFreeContour.angle(state.document, level)
    val at = BimOutlines.snappedVertex(
        BimOutlines.references(state.document, level), emptyList(), -1, point, toleranceMm, angle
    ).first
    val start = state.beamStart
    if (start == null) {
        state = state.copy(beamStart = at, message = "Toca la esquina opuesta.")
        return
    }
    val ring = BimFreeContour.rectangle(start, at, angle)
    state = state.copy(beamStart = null)
    if (ring == null) return showMessage("Demasiado pequeño: empieza otra vez.")
    val centre = BimPoint2(ring.sumOf { it.xMm } / ring.size, ring.sumOf { it.yMm } / ring.size)
    val element = BimCeiling(
        BimBuildingId.generate(), finishName("Techo exterior"), level, centre, SOFFIT_HEIGHT_MM,
        BimCeilingFinish.WOOD, outline = ring, fascia = true
    )
    putFinish(element, "«" + element.name + "» creado.")
}

/** Deja la herramienta Falso techo esperando el centro de una trampilla. */
internal fun BimEditorViewModel.addTrapdoor(id: BimBuildingId) {
    setTool(BimEditorTool.CEILING)
    state = state.copy(trapdoorCeiling = id, message = "Toca dónde va el centro de la trampilla.")
}
