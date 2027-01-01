package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimWallId
import androidx.compose.runtime.getValue
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningStyleCommands

// Puertas y ventanas: colocar, seleccionar y tipos.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

/** Cambia la clase de hueco que se coloca. */
fun BimEditorViewModel.setOpeningType(type: BimOpeningType) {
    state = state.copy(openingType = type, openingPreview = null)
}

/** Recuerda las medidas de los huecos nuevos de la clase activa. */
fun BimEditorViewModel.setOpeningSize(size: BimOpeningSize) {
    if (size.widthMm < 1.0 || size.heightMm < 1.0 || size.sillMm < 0.0) return
    state = state.copy(openingSizes = state.openingSizes + (state.openingType to size))
    savePreferences()
}

/**
 * Elige el tipo de los huecos nuevos y, con un hueco seleccionado, el suyo.
 * Nulo deja el hueco sin carpintería.
 */
fun BimEditorViewModel.chooseOpeningStyle(category: BimOpeningType, styleId: BimOpeningStyleId?) {
    val selected = state.selectedOpeningId
    if (selected != null) {
        runStyleEdit("Tipo del hueco cambiado.") {
            BimOpeningStyleCommands.assign(state.document, selected, styleId)
        }
    }
    state = state.copy(
        openingStyleIds = state.openingStyleIds + (category to (styleId?.value ?: "")), openingPreview = null
    )
    savePreferences()
}

/** Crea un tipo a partir de [source], lo usa y abre su editor. */
fun BimEditorViewModel.newOpeningStyle(source: BimOpeningStyle) {
    if (state.storageError != null || state.migrationRequired) return
    val style = source.copy(
        id = BimOpeningStyleId.generate(),
        name = BimOpeningStyleCommands.freeName(state.document, source.name)
    )
    val selected = state.selectedOpeningId
    runStyleEdit("Tipo «" + style.name + "» creado.") {
        if (selected != null) BimOpeningStyleCommands.assign(state.document, selected, style.id, style)
        else BimCommand.PutOpeningStyle(style)
    }
    if (state.document.openingStyle(style.id) != null) {
        state = state.copy(
            openingStyleIds = state.openingStyleIds + (style.category to style.id.value),
            editingStyleId = style.id
        )
        savePreferences()
    }
}

/** Abre o cierra el editor de un tipo de puerta o ventana. */
fun BimEditorViewModel.editOpeningStyle(id: BimOpeningStyleId?) {
    state = state.copy(editingStyleId = id)
}

/** Guarda el tipo y actualiza todos sus huecos en un solo paso. */
fun BimEditorViewModel.saveOpeningStyle(style: BimOpeningStyle) {
    runStyleEdit("Tipo «" + style.name.trim() + "» guardado.") {
        BimOpeningStyleCommands.update(state.document, style.copy(name = style.name.trim()))
    }
}

/** Borra un tipo que no use ningún hueco. */
fun BimEditorViewModel.deleteOpeningStyle(id: BimOpeningStyleId) {
    if (state.document.openings().any { it.styleId == id }) {
        state = state.copy(message = "Hay huecos con este tipo: cámbialos antes de borrarlo.")
        return
    }
    runWallCommand(BimCommand.RemoveOpeningStyle(id), "Tipo borrado.")
    if (state.document.openingStyle(id) == null) state = state.copy(editingStyleId = null)
}

internal fun BimEditorViewModel.runStyleEdit(message: String, command: () -> BimCommand) {
    try {
        runWallCommand(command(), message)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo aplicar el cambio.")
    }
}

/** Muestra dónde quedaría el hueco bajo el dedo; fuera de un muro no muestra nada. */
fun BimEditorViewModel.previewOpening(point: BimPoint2?, toleranceMm: Double) {
    if (state.activeTool != BimEditorTool.OPENING) return
    val wall = point?.let { wallAt(it, toleranceMm) }
    if (point == null || wall == null) {
        state = state.copy(openingPreview = null)
        return
    }
    previewOpeningOn(wall.id, point)
}

/** Muestra el hueco en el muro [wallId], centrado a la altura de [point]. */
internal fun BimEditorViewModel.previewOpeningOn(wallId: BimWallId, point: BimPoint2) {
    val style = state.drawingStyle
    val size = style?.let { BimOpeningSize(it.holeWidthMm, it.holeHeightMm, it.sillMm) }
        ?: state.openingSizes.getValue(state.openingType)
    try {
        val preview = BimOpeningPlacement.place(
            state.document, wallId, point, state.openingType,
            size.widthMm, size.heightMm, size.sillMm,
            state.openingPreview?.id ?: BimOpeningId.generate()
        )
        state = state.copy(openingPreview = preview.copy(styleId = style?.id))
    } catch (error: Exception) {
        state = state.copy(openingPreview = null, message = error.message ?: "Aquí no cabe.")
    }
}

/** Coloca el hueco que se está viendo, sin confirmación. */
fun BimEditorViewModel.placeOpening() {
    val preview = state.openingPreview ?: return
    state = state.copy(openingPreview = null)
    if (state.storageError != null || state.migrationRequired) return
    try {
        val message = "Hueco colocado. Pulsa Deshacer para quitarlo."
        val style = state.drawingStyle?.takeIf { preview.styleId != null }
        val put = BimOpeningPlacement.put(state.document, preview)
        // Un tipo de catálogo entra en el plano la primera vez que se usa.
        val command = if (style != null && state.document.openingStyle(style.id) == null) {
            val added = style.copy(id = BimOpeningStyleId.generate(),
                name = BimOpeningStyleCommands.freeName(state.document, style.name))
            state = state.copy(openingStyleIds = state.openingStyleIds + (preview.type to added.id.value))
            savePreferences()
            BimCommand.Batch(listOf(
                BimCommand.PutOpeningStyle(added), BimCommand.PutOpening(preview.copy(styleId = added.id))
            ))
        } else put
        runWallCommand(command, message)
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo colocar el hueco.")
    }
}

/** Selecciona un hueco y muestra sus propiedades. */
fun BimEditorViewModel.selectOpening(id: BimOpeningId?) {
    state = state.copy(
        selectedOpeningId = id, selectedFoundation = null, selectedDimensionId = null, selectedTextId = null, selectedSpaceId = null, selectedSlabId = null, selectedElementId = null, selectedSeparatorId = null, selectedWallId = null, propertiesOpen = false, editingTypeId = null, editingSlabTypeId = null,
        editingStyleId = null, detailsId = null,
        message = if (id == null) "Sin selección."
        else "Hueco seleccionado. Arrástralo o tócalo otra vez para ver sus propiedades."
    )
}

/** Guarda los cambios del hueco seleccionado, si sigue cabiendo. */
fun BimEditorViewModel.updateOpening(opening: BimOpening) {
    try {
        runWallCommand(BimOpeningPlacement.put(state.document, opening), "Hueco actualizado.")
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo cambiar el hueco.")
    }
}

/** Borra el hueco seleccionado. */
fun BimEditorViewModel.deleteSelectedOpening() {
    val selected = state.selectedOpeningId ?: return
    runWallCommand(
        BimOpeningPlacement.delete(state.document, selected), "Hueco borrado. Pulsa Deshacer para recuperarlo."
    )
}

internal fun BimEditorViewModel.openingAt(point: BimPoint2, toleranceMm: Double): BimOpening? {
    val wall = wallAt(point, toleranceMm) ?: return null
    val start = state.document.node(wall.startNodeId)!!.position
    val end = state.document.node(wall.endNodeId)!!.position
    val length = start.distanceTo(end)
    val station = ((point.xMm - start.xMm) * (end.xMm - start.xMm) +
        (point.yMm - start.yMm) * (end.yMm - start.yMm)) / length
    return state.document.openings().firstOrNull {
        it.hostWallId == wall.id && it.id.value !in state.hiddenIds && station >= it.offsetFromStartMm &&
            station <= it.offsetFromStartMm + it.widthMm
    }
}
