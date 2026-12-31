package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimSectionType
import com.personal.laserplan.geometry.bim.BimSectionTypeCommands
import com.personal.laserplan.geometry.bim.BimSectionTypeId
import java.util.Locale

// Tipos de pilar y viga en el editor: asignar, crear, editar y borrar.

/** Pilar o viga seleccionado; nulo si la selección es otra cosa. */
private fun BimEditorViewModel.selectedSectionPiece() =
    state.selectedElementId?.let(state.document::element)?.takeIf { it is BimColumn || it is BimBeam }

/** Las piezas nuevas salen con el tipo de la que se acaba de cambiar. */
private fun BimEditorViewModel.rememberSectionType() {
    val old = state.building
    state = state.copy(
        building = when (val piece = selectedSectionPiece()) {
            is BimColumn -> old.copy(
                columnTypeId = piece.typeId?.value, columnCircular = piece.circular,
                columnWidthMm = piece.widthMm, columnDepthMm = piece.depthMm,
                columnMaterial = piece.materialId.value
            )
            is BimBeam -> old.copy(beamTypeId = piece.typeId?.value)
            else -> return
        }
    )
    savePreferences()
}

private fun BimEditorViewModel.runSectionEdit(message: String, command: () -> BimCommand): Boolean {
    val revision = state.document.revision
    runSelectedWallEdit(message, command)
    val changed = state.document.revision != revision
    if (changed) rememberSectionType()
    return changed
}

/** Pone [typeId] a la pieza seleccionada; nulo la deja sin tipo con sus medidas. */
fun BimEditorViewModel.assignSectionType(typeId: BimSectionTypeId?) {
    val piece = selectedSectionPiece() ?: return
    val name = typeId?.let(state.document::sectionType)?.name
    runSectionEdit(if (name == null) "«" + piece.name + "» sin tipo." else "Tipo «$name» puesto.") {
        BimSectionTypeCommands.assign(state.document, piece.id, typeId)
    }
}

/** Crea un tipo con los datos de [type] y lo pone solo en la pieza seleccionada. */
fun BimEditorViewModel.saveSectionTypeForSelection(type: BimSectionType) {
    val piece = selectedSectionPiece() ?: return
    val created = type.copy(
        id = BimSectionTypeId.generate(),
        name = BimSectionTypeCommands.freeName(state.document, type.kind, type.name)
    )
    runSectionEdit("Tipo «" + created.name + "» creado para esta pieza.") {
        BimSectionTypeCommands.assign(state.document, piece.id, created.id, created)
    }
}

/** Guarda los cambios de un tipo y los aplica a todas sus piezas en un paso. */
fun BimEditorViewModel.saveSectionType(type: BimSectionType) {
    runSectionEdit("Tipo «" + type.name + "» guardado.") {
        BimSectionTypeCommands.update(state.document, type.copy(name = type.name.trim()))
    }
}

/** Borra un tipo que no use ninguna pieza. */
fun BimEditorViewModel.deleteSectionType(typeId: BimSectionTypeId) {
    runSectionEdit("Tipo borrado.") { BimCommand.RemoveSectionType(typeId) }
}

/** Piezas que usan [typeId] cuando la seleccionada es una de ellas y hay más; si no, cero. */
fun BimEditorViewModel.piecesSharingSectionType(typeId: BimSectionTypeId): Int {
    val selected = selectedSectionPiece()?.id ?: return 0
    val uses = BimSectionTypeCommands.uses(state.document, typeId)
    return if (uses.size > 1 && uses.any { it.id == selected }) uses.size else 0
}

/**
 * Da tipo a la pieza seleccionada con su forma, medidas y material. Si ya hay un
 * tipo idéntico lo reutiliza.
 */
fun BimEditorViewModel.createSectionTypeFromSelection() {
    val piece = selectedSectionPiece() ?: return
    val draft = when (piece) {
        is BimColumn -> BimSectionType(
            BimSectionTypeId.generate(),
            if (piece.circular) "Pilar Ø" + mm(piece.widthMm) else "Pilar " + mm(piece.widthMm) + "×" + mm(piece.depthMm),
            BimSectionKind.COLUMN, piece.widthMm, if (piece.circular) piece.widthMm else piece.depthMm,
            piece.materialId, piece.circular
        )
        is BimBeam -> BimSectionType(
            BimSectionTypeId.generate(), "Viga " + mm(piece.widthMm) + "×" + mm(piece.depthMm),
            BimSectionKind.BEAM, piece.widthMm, piece.depthMm, piece.materialId
        )
        else -> return
    }
    val twin = state.document.sectionTypes().firstOrNull { draft.copy(id = it.id, name = it.name) == it }
    if (twin != null) assignSectionType(twin.id) else saveSectionTypeForSelection(draft)
}

private fun mm(value: Double) = String.format(Locale.US, "%.1f", value).removeSuffix(".0")
