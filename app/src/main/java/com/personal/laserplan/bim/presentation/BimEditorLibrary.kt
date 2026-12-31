package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLayerFunction
import com.personal.laserplan.geometry.bim.BimLibraryItem
import com.personal.laserplan.geometry.bim.BimLibraryResolution
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimOpeningCatalog
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimOpeningStyleCommands
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimSlab
import com.personal.laserplan.geometry.bim.BimSlabCommands
import com.personal.laserplan.geometry.bim.BimSlabType
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimSlabUse
import com.personal.laserplan.geometry.bim.BimTypeLibrary
import com.personal.laserplan.geometry.bim.BimWallLayer
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeCommands
import com.personal.laserplan.geometry.bim.BimWallTypeId
import java.util.Locale

// Biblioteca de tipos en el proyecto, alcance de un cambio de tipo y creación de
// un tipo a partir de una pieza sin tipo.

/** Resultado de pedir un tipo de la biblioteca. */
data class BimLibraryAddition(
    /** ID del tipo en el proyecto; nulo si no se añadió. */
    val typeId: String?,
    /** Lo que choca; si no está vacío y [typeId] es nulo, hay que elegir cómo resolverlo. */
    val conflicts: List<String> = emptyList()
)

/** Copia al proyecto el tipo [item] de la biblioteca [library]. */
fun BimEditorViewModel.addFromLibrary(
    library: BimDocument,
    item: BimLibraryItem,
    resolution: BimLibraryResolution? = null
): BimLibraryAddition {
    return try {
        val transfer = BimTypeLibrary.transfer(library, state.document, item, resolution)
        val command = transfer.command
        if (command == null) {
            if (transfer.conflicts.isNotEmpty() && resolution == null) {
                BimLibraryAddition(null, transfer.conflicts)
            } else {
                BimLibraryAddition(transfer.targetId)
            }
        } else {
            val revision = state.document.revision
            runWallCommand(command, "«" + item.name + "» añadido desde la biblioteca.")
            BimLibraryAddition(transfer.targetId.takeIf { state.document.revision != revision })
        }
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo añadir el tipo.")
        BimLibraryAddition(null)
    }
}

/**
 * Muros que usan [typeId] cuando el seleccionado es uno de ellos y hay más; si
 * no, cero. Un muro de varios tramos cuenta como uno.
 */
fun BimEditorViewModel.wallsSharingType(typeId: BimWallTypeId): Int {
    state.selectedWallId?.let(state.document::wall)?.takeIf { it.typeId == typeId } ?: return 0
    return state.document.walls().filter { it.typeId == typeId }.map { it.runId }.distinct().size
        .takeIf { it > 1 } ?: 0
}

/** Crea un tipo con los datos de [type] y lo asigna solo al muro seleccionado. */
fun BimEditorViewModel.saveWallTypeForSelection(type: BimWallType) {
    val selected = state.selectedWallId ?: return
    val created = type.copy(
        id = BimWallTypeId.generate(), name = BimWallTypeCommands.freeName(state.document, type.name)
    )
    runSelectedWallEdit("Tipo «" + created.name + "» creado para este muro.") {
        BimWallTypeCommands.assign(state.document, selected, created.id, created)
    }
    if (state.document.wallType(created.id) != null) state = state.copy(editingTypeId = created.id)
}

/** Huecos que usan [styleId] cuando el seleccionado es uno de ellos y hay más; si no, cero. */
fun BimEditorViewModel.openingsSharingStyle(styleId: BimOpeningStyleId): Int {
    state.selectedOpeningId?.let(state.document::opening)?.takeIf { it.styleId == styleId } ?: return 0
    return state.document.openings().count { it.styleId == styleId }.takeIf { it > 1 } ?: 0
}

/** Crea un tipo con los datos de [style] y lo pone solo en el hueco seleccionado. */
fun BimEditorViewModel.saveOpeningStyleForSelection(style: BimOpeningStyle) {
    val selected = state.selectedOpeningId ?: return
    val created = style.copy(
        id = BimOpeningStyleId.generate(),
        name = BimOpeningStyleCommands.freeName(state.document, style.name.trim())
    )
    runStyleEdit("Tipo «" + created.name + "» creado para este hueco.") {
        BimOpeningStyleCommands.assign(state.document, selected, created.id, created)
    }
    if (state.document.openingStyle(created.id) != null) state = state.copy(editingStyleId = created.id)
}

private fun BimEditorViewModel.selectedRoof(): BimRoof? =
    state.selectedElementId?.let(state.document::element) as? BimRoof

private fun BimEditorViewModel.selectedSlab(): BimSlab? = state.selectedSlabId?.let(state.document::slab)

/** Forjados y cubiertas que usan [typeId]. */
fun slabTypeUses(document: BimDocument, typeId: BimSlabTypeId): Int =
    document.slabs().count { it.typeId == typeId } +
        document.elements().count { it is BimRoof && it.typeId == typeId }

/** Piezas que usan [typeId] cuando la seleccionada es una de ellas y hay más; si no, cero. */
fun BimEditorViewModel.piecesSharingSlabType(typeId: BimSlabTypeId): Int {
    if (selectedSlab()?.typeId != typeId && selectedRoof()?.typeId != typeId) return 0
    return slabTypeUses(state.document, typeId).takeIf { it > 1 } ?: 0
}

/** Crea [type] y lo asigna al forjado o cubierta seleccionado, en un solo paso. */
private fun BimEditorViewModel.createAndAssign(type: BimSlabType, message: String) {
    val slab = selectedSlab()
    val roof = selectedRoof()
    val assignment = when {
        slab != null -> BimSlabCommands.assign(slab, type)
        roof != null -> BimCommand.PutElement(roof.copy(typeId = type.id, thicknessMm = type.thicknessMm))
        else -> return
    }
    runSelectedWallEdit(message) {
        BimCommand.Batch(listOf(BimSlabCommands.createType(state.document, type), assignment))
    }
}

/** Crea un tipo con los datos de [type] solo para la pieza seleccionada. */
fun BimEditorViewModel.saveSlabTypeForSelection(type: BimSlabType) {
    val created = type.copy(
        id = BimSlabTypeId.generate(), name = BimSlabCommands.freeTypeName(state.document, type.name)
    )
    createAndAssign(created, "Tipo «" + created.name + "» creado para esta pieza.")
    if (state.document.slabType(created.id) != null) state = state.copy(editingSlabTypeId = created.id)
}

/**
 * Da tipo a un forjado o cubierta que no lo tiene: una sola capa de hormigón
 * armado con su espesor, para completar después.
 */
fun BimEditorViewModel.createSlabTypeFromSelection() {
    val roof = selectedRoof()
    val thickness = selectedSlab()?.thicknessMm ?: roof?.thicknessMm ?: return
    val base = (if (roof != null) "Cubierta " else "Forjado ") + plainMm(thickness)
    val type = BimSlabType(
        BimSlabTypeId.generate(), BimSlabCommands.freeTypeName(state.document, base),
        if (roof != null) BimSlabUse.ROOF else BimSlabUse.INTERMEDIATE,
        listOf(BimWallLayer(BimMaterialId("hormigon-armado"), thickness, BimLayerFunction.STRUCTURE))
    )
    createAndAssign(type, "Tipo «" + type.name + "» creado.")
    if (state.document.slabType(type.id) != null) state = state.copy(editingSlabTypeId = type.id)
}

private fun plainMm(value: Double) = String.format(Locale.US, "%.1f", value).removeSuffix(".0")

/**
 * Da tipo a la puerta o ventana seleccionada conservando su hueco de obra. El
 * marco, las hojas y la apertura parten de la plantilla y se editan después.
 */
fun BimEditorViewModel.createOpeningStyleFromSelection() {
    val opening = state.selectedOpeningId?.let(state.document::opening) ?: return
    if (opening.type == BimOpeningType.PASSAGE) return
    val templates = BimOpeningCatalog.templates.filter { it.category == opening.type }
    val door = opening.type == BimOpeningType.DOOR
    val base = if (door || opening.widthMm >= 900.0) templates.first()
        else templates.firstOrNull { it.leaves == 1 } ?: templates.first()
    val width = if (door) opening.widthMm - 2 * base.frameWidthMm else opening.widthMm
    val height = if (door) opening.heightMm - base.frameWidthMm else opening.heightMm
    newOpeningStyle(
        base.copy(
            name = (if (door) "Puerta " else "Ventana ") + plainMm(opening.widthMm) + "×" +
                plainMm(opening.heightMm),
            widthMm = width, heightMm = height,
            sillMm = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: base.sillMm
        )
    )
}
