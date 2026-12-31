package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPartKind
import com.personal.laserplan.geometry.bim.BimPartTypeCommands
import com.personal.laserplan.geometry.bim.BimRailingType
import com.personal.laserplan.geometry.bim.BimBuildingCommands
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimBuildingId
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimMetalwork
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimStair

// Barandillas, pasamanos y puertas de cerrajería.

/** La barandilla o puerta que hay en [point]. */
internal fun BimEditorViewModel.metalworkAt(point: BimPoint2, toleranceMm: Double): BimBuildingElement? =
    metalworkAllAt(point, toleranceMm).firstOrNull()

/** Barandillas y puertas exteriores bajo el dedo. */
internal fun BimEditorViewModel.metalworkAllAt(point: BimPoint2, toleranceMm: Double): List<BimBuildingElement> {
    val level = state.activeLevelId
    val hidden = state.hiddenIds
    return state.document.elements().filter { it.levelId == level && it.id.value !in hidden }.filter { element ->
        val runs = when (element) {
            is BimRailing -> BimMetalwork.runs(element, element.stairId?.let { state.document.element(it) as? BimStair })
            is BimGate -> listOf(BimMetalwork.Run(element.location, element.end, 0.0, 0.0))
            else -> emptyList()
        }
        // Sobre una escalera solo cuenta el toque pegado al pasamanos.
        val reach = if (element is BimRailing && element.stairId != null) toleranceMm / 2.0 else toleranceMm
        runs.any { run ->
            run.length >= 1.0 && run.station(point).coerceIn(0.0, run.length).let { run.at(it).distanceTo(point) } <= reach
        }
    }
}

/**
 * Barandilla: sobre una escalera pone un pasamanos en el lado tocado; fuera, dos toques
 * trazan una barandilla de barrotes. Puerta de cerrajería: dos toques.
 */
internal fun BimEditorViewModel.placeMetalwork(point: BimPoint2, toleranceMm: Double) {
    val gate = state.activeTool == BimEditorTool.GATE
    val start = state.beamStart
    val elements = state.document.elements()
    fun name(label: String): String {
        val used = elements.map { it.name }.toSet()
        return generateSequence(1) { it + 1 }.map { "$label $it" }.first { it !in used }
    }
    fun typed(element: BimBuildingElement, typeId: String?, kind: BimPartKind): BimBuildingElement {
        val type = BimPartTypeCommands.find(state.document, typeId, kind) ?: return element
        // Un tipo de otra clase de barandilla no cambia la que se está dibujando.
        if (type is BimRailingType && element is BimRailing && type.railingKind != element.kind) return element
        return BimPartTypeCommands.applied(element, type)
    }
    fun create(element: BimBuildingElement) =
        runWallCommand(BimBuildingCommands.put(state.document, element), "«" + element.name + "» creado.")
    if (start == null) {
        val existing = metalworkAt(point, toleranceMm)
        if (existing != null && (existing is BimGate) == gate) {
            setTool(BimEditorTool.SELECT)
            selectElement(existing.id)
            return
        }
        val stair = if (gate) null else elementAt(point, toleranceMm, false) as? BimStair
        if (stair != null) {
            // El lado es el del tiro más cercano al toque.
            val flight = BimMetalwork.flights(stair).minByOrNull { run ->
                run.at(run.station(point).coerceIn(0.0, run.length)).distanceTo(point)
            } ?: return
            val left = flight.at(flight.station(point), 1.0).distanceTo(point) <
                flight.at(flight.station(point), -1.0).distanceTo(point)
            val handrail = BimRailing(
                BimBuildingId.generate(), name(BimRailingKind.HANDRAIL.label), stair.levelId, stair.location,
                BimRailingKind.HANDRAIL, heightMm = BimRailing.HANDRAIL_HEIGHT_MM, stairId = stair.id,
                rightSide = !left
            )
            create(typed(handrail, state.building.handrailTypeId, BimPartKind.RAILING))
            return
        }
        state = state.copy(
            beamStart = nearestNode(point, toleranceMm),
            message = if (gate) "Toca el otro extremo de la puerta." else "Toca el final de la barandilla."
        )
        return
    }
    val end = nearestNode(point, toleranceMm)
    state = state.copy(beamStart = null)
    if (start.distanceTo(end) < 100.0) return showMessage("Cancelado.")
    val drawn =
        if (gate) BimGate(
            BimBuildingId.generate(), name("Puerta exterior"), state.activeLevelId, start, end,
            leaves = if (start.distanceTo(end) >= 1500.0) 2 else 1
        ) else BimRailing(
            BimBuildingId.generate(), name("Barandilla"), state.activeLevelId, start, BimRailingKind.BARS, end
        )
    create(
        if (gate) typed(drawn, state.building.gateTypeId, BimPartKind.GATE)
        else typed(drawn, state.building.railingTypeId, BimPartKind.RAILING)
    )
}
