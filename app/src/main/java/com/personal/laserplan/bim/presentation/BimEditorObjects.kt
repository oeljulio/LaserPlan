package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimObject
import com.personal.laserplan.geometry.bim.BimObjectCatalog
import com.personal.laserplan.geometry.bim.BimObjectCategory
import com.personal.laserplan.geometry.bim.BimObjectDefinition
import com.personal.laserplan.geometry.bim.BimObjectMount
import com.personal.laserplan.geometry.bim.BimObjectPart
import com.personal.laserplan.geometry.bim.BimObjectType
import com.personal.laserplan.geometry.bim.BimObjects
import com.personal.laserplan.geometry.bim.BimPartFinish
import com.personal.laserplan.geometry.bim.BimPartShape
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSpan
import com.personal.laserplan.geometry.bim.BimAnchor

// Objetos paramétricos: elegirlos de la biblioteca, colocarlos y editar sus definiciones.

/** Definiciones que se pueden colocar: primero las del proyecto y luego las de partida. */
fun BimEditorViewModel.objectLibrary(): List<BimObjectDefinition> {
    val own = state.document.objectDefinitions()
    val ids = own.mapTo(HashSet()) { it.id }
    return own + BimObjectCatalog.all.filter { it.id !in ids }
}

fun BimEditorViewModel.chosenObject(): BimObjectDefinition =
    objectLibrary().firstOrNull { it.id == state.objectId } ?: BimObjectCatalog.all.first()

fun BimEditorViewModel.chooseObject(id: String) {
    state = state.copy(objectId = id, previewGhost = null, message = "Toca donde va.")
}

private fun BimEditorViewModel.objectDraft(point: BimPoint2, toleranceMm: Double): BimObject {
    val definition = chosenObject()
    // Los exentos se centran en el punto; los de pared, además, se apoyan en el muro cercano.
    val draft = BimObjects.create(state.document, definition, state.activeLevelId, point, 0.0)
    return BimObjects.seated(state.document, draft, maxOf(toleranceMm, OBJECT_REACH_MM))
}

/** El objeto ya puesto bajo el dedo que ocupa la misma altura que el que se va a poner. */
private fun BimEditorViewModel.objectInTheWay(point: BimPoint2, toleranceMm: Double, draft: BimObject) =
    elementsAt(point, toleranceMm, false).filterIsInstance<BimObject>().firstOrNull {
        it.elevationMm < draft.elevationMm + draft.heightMm && draft.elevationMm < it.elevationMm + it.heightMm
    }

internal fun BimEditorViewModel.previewObject(point: BimPoint2, toleranceMm: Double): Pair<BimObject?, String?> {
    val draft = objectDraft(point, toleranceMm)
    if (objectInTheWay(point, toleranceMm, draft) != null) return null to "Suelta para seleccionar"
    return draft to if (draft.location != point) "Apoyado en el muro" else null
}

internal fun BimEditorViewModel.placeObject(point: BimPoint2, toleranceMm: Double) {
    val draft = objectDraft(point, toleranceMm)
    val existing = objectInTheWay(point, toleranceMm, draft)
    if (existing != null) {
        setTool(BimEditorTool.SELECT)
        selectElement(existing.id)
        return
    }
    runWallCommand(BimObjects.place(state.document, draft), "«" + draft.name + "» colocado.")
}

/** Aplica las medidas de un tipo a un objeto colocado. */
fun BimEditorViewModel.applyObjectType(element: BimObject, type: BimObjectType) {
    updateElement(element.copy(
        widthMm = type.widthMm, depthMm = type.depthMm, heightMm = type.heightMm, values = type.values
    ))
}

/** Abre el editor con un objeto nuevo de una sola caja. */
fun BimEditorViewModel.newObject() {
    state = state.copy(
        objectDraft = BimObjectDefinition(
            BimObjects.newId(), "Objeto nuevo", BimObjectCategory.OTHER, BimObjectMount.FLOOR,
            600.0, 600.0, 800.0, 0.0,
            listOf(
                BimObjectPart(
                    "Pieza 1", BimPartShape.BOX, BimSpan(BimAnchor.STRETCH, 0.0, 0.0),
                    BimSpan(BimAnchor.STRETCH, 0.0, 0.0), BimSpan(BimAnchor.STRETCH, 0.0, 0.0),
                    BimPartFinish.WOOD
                )
            )
        )
    )
}

fun BimEditorViewModel.editObject(definition: BimObjectDefinition) {
    state = state.copy(objectDraft = definition)
}

fun BimEditorViewModel.changeObjectDraft(definition: BimObjectDefinition) {
    state = state.copy(objectDraft = definition)
}

fun BimEditorViewModel.closeObjectEditor() {
    state = state.copy(objectDraft = null)
}

/** Cuántos objetos colocados cambiarían al guardar sobre [id]. */
fun BimEditorViewModel.objectUses(id: String): Int =
    state.document.elements().count { it is BimObject && it.definition.id == id }

/**
 * Guarda lo editado. Con [asCopy], o si es uno de partida que el proyecto aún no usa, queda
 * como objeto propio y no cambia ninguno de los colocados.
 */
fun BimEditorViewModel.saveObjectDraft(asCopy: Boolean) {
    val draft = state.objectDraft ?: return
    BimObjects.problem(draft)?.let { showMessage(it); return }
    val stored = state.document.objectDefinition(draft.id)
    val original = objectLibrary().firstOrNull { it.id == draft.id }
    val copy = asCopy || stored == null && original != null && original != draft
    val definition = if (!copy) draft else draft.copy(
        id = BimObjects.newId(),
        name = if (objectLibrary().any { it.name == draft.name }) draft.name + " (propio)" else draft.name
    )
    val command: BimCommand = BimObjects.redefine(state.document, definition)
    runWallCommand(command, "«" + definition.name + "» guardado en la biblioteca del proyecto.")
    if (state.document.objectDefinition(definition.id) == definition) {
        state = state.copy(objectDraft = null, objectId = definition.id)
    }
}

/** Quita de la biblioteca del proyecto un objeto que no está colocado. */
fun BimEditorViewModel.removeObjectDefinition(id: String) {
    if (state.document.objectDefinition(id) == null) return
    if (objectUses(id) > 0) {
        showMessage("Está colocado en el proyecto: bórralo primero de las plantas.")
        return
    }
    runWallCommand(BimCommand.RemoveObjectDefinition(id), "Quitado de la biblioteca.")
    state = state.copy(objectDraft = null)
}

private const val OBJECT_REACH_MM = 400.0
