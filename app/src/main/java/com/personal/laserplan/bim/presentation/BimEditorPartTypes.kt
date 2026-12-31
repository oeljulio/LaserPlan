package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimPartType
import com.personal.laserplan.geometry.bim.BimPartTypeCommands
import com.personal.laserplan.geometry.bim.BimPartTypeId
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimTiling
import java.util.Locale

// Tipos de escalera, cerrajería, falso techo y alicatado en el editor.

/** Pieza seleccionada que admite estos tipos; nulo si la selección es otra cosa. */
private fun BimEditorViewModel.selectedPart() = state.selectedElementId?.let(state.document::element)
    ?.takeIf {
        it is BimStair || it is BimRailing || it is BimGate || it is BimCeiling || it is BimTiling
    }

/** Las piezas nuevas salen con el tipo de la que se acaba de cambiar. */
private fun BimEditorViewModel.rememberPartType() {
    val old = state.building
    state = state.copy(
        building = when (val piece = selectedPart()) {
            is BimStair -> old.copy(
                stairTypeId = piece.typeId?.value, stairWidthMm = piece.widthMm, stairTreadMm = piece.treadMm
            )
            is BimRailing -> if (piece.kind == BimRailingKind.HANDRAIL) old.copy(handrailTypeId = piece.typeId?.value)
            else old.copy(railingTypeId = piece.typeId?.value)
            is BimGate -> old.copy(gateTypeId = piece.typeId?.value)
            is BimCeiling -> if (piece.outline.isEmpty()) old.copy(ceilingTypeId = piece.typeId?.value) else return
            is BimTiling -> old.copy(tilingTypeId = piece.typeId?.value)
            else -> return
        }
    )
    savePreferences()
}

private fun BimEditorViewModel.runPartEdit(message: String, command: () -> BimCommand) {
    val revision = state.document.revision
    runSelectedWallEdit(message, command)
    if (state.document.revision != revision) {
        // Las propuestas del asistente de escalera se calcularon con las medidas anteriores.
        state = state.copy(stairFit = null)
        rememberPartType()
    }
}

/** Pone [typeId] a la pieza seleccionada; nulo la deja sin tipo con sus medidas. */
fun BimEditorViewModel.assignPartType(typeId: BimPartTypeId?) {
    val piece = selectedPart() ?: return
    val name = typeId?.let(state.document::partType)?.name
    runPartEdit(if (name == null) "«" + piece.name + "» sin tipo." else "Tipo «$name» puesto.") {
        BimPartTypeCommands.assign(state.document, piece.id, typeId)
    }
}

/** Crea un tipo con los datos de [type] y lo pone solo en la pieza seleccionada. */
fun BimEditorViewModel.savePartTypeForSelection(type: BimPartType) {
    val piece = selectedPart() ?: return
    val created = BimPartTypeCommands.renamed(
        type, BimPartTypeId.generate(), BimPartTypeCommands.freeName(state.document, type.kind, type.name)
    )
    runPartEdit("Tipo «" + created.name + "» creado para esta pieza.") {
        BimPartTypeCommands.assign(state.document, piece.id, created.id, created)
    }
}

/** Guarda los cambios de un tipo y los aplica a todas sus piezas en un paso. */
fun BimEditorViewModel.savePartType(type: BimPartType) {
    runPartEdit("Tipo «" + type.name + "» guardado.") {
        BimPartTypeCommands.update(state.document, BimPartTypeCommands.renamed(type, name = type.name.trim()))
    }
}

/** Borra un tipo que no use ninguna pieza. */
fun BimEditorViewModel.deletePartType(typeId: BimPartTypeId) {
    runPartEdit("Tipo borrado.") { BimCommand.RemovePartType(typeId) }
}

/** Piezas que usan [typeId] cuando la seleccionada es una de ellas y hay más; si no, cero. */
fun BimEditorViewModel.piecesSharingPartType(typeId: BimPartTypeId): Int {
    val selected = selectedPart()?.id ?: return 0
    val uses = BimPartTypeCommands.uses(state.document, typeId)
    return if (uses.size > 1 && uses.any { it.id == selected }) uses.size else 0
}

/** Da tipo a la pieza seleccionada con sus medidas. Si ya hay un tipo idéntico lo reutiliza. */
fun BimEditorViewModel.createPartTypeFromSelection() {
    val piece = selectedPart() ?: return
    val name = when (piece) {
        is BimStair -> "Escalera " + number(piece.widthMm)
        is BimRailing -> (if (piece.kind == BimRailingKind.HANDRAIL) "Pasamanos " else "Barandilla ") +
            number(piece.heightMm)
        is BimGate -> "Puerta " + number(piece.heightMm)
        is BimCeiling -> piece.finish.label + " " + number(piece.boardMm)
        is BimTiling -> "Alicatado " + number(piece.thicknessMm) + " mm"
        else -> return
    }
    val draft = BimPartTypeCommands.draftFrom(piece, BimPartTypeId.generate(), name) ?: return
    val twin = state.document.partTypes().firstOrNull {
        BimPartTypeCommands.renamed(draft, it.id, it.name) == it
    }
    if (twin != null) assignPartType(twin.id) else savePartTypeForSelection(draft)
}


private fun number(value: Double) = String.format(Locale.US, "%.1f", value).removeSuffix(".0")
