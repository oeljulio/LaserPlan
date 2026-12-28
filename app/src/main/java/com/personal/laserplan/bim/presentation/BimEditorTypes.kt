package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimSlabCommands
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimRoof
import com.personal.laserplan.geometry.bim.BimSlabType
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeId
import com.personal.laserplan.geometry.bim.BimWallTypeCommands
import com.personal.laserplan.geometry.bim.BimWallFunction
import com.personal.laserplan.geometry.bim.BimWallCatalog
import com.personal.laserplan.geometry.bim.BimMaterial
import com.personal.laserplan.geometry.bim.BimWallLayer
import com.personal.laserplan.geometry.bim.layersThicknessMm

// Tipos de muro, materiales y tipos de forjado.
// Separado de BimEditorViewModel sin cambiar su comportamiento.

/**
 * Elige el tipo con el que se dibuja desde ahora y, con un muro seleccionado,
 * también el de ese muro. Tocar un muro, sin elegir tipo, no lo cambia.
 */
fun BimEditorViewModel.chooseWallType(typeId: BimWallTypeId?) {
    val selected = state.selectedWallId
    if (state.activeTool == BimEditorTool.SELECT && selected != null) {
        runSelectedWallEdit("Tipo del muro cambiado.") {
            BimWallTypeCommands.assign(state.document, selected, typeId)
        }
        state = state.copy(wallTypeId = typeId)
    } else {
        changePrecision(state.copy(wallTypeId = typeId))
    }
    savePreferences()
}

/** Crea un tipo con el grosor actual, lo usa y abre su editor. */
fun BimEditorViewModel.newWallType() {
    val selected = state.selectedWallId?.takeIf { state.activeTool == BimEditorTool.SELECT }
    val wall = selected?.let(state.document::wall)
    createWallType(
        "Tipo de muro", wall?.typeId?.let(state.document::wallType)?.function ?: BimWallFunction.PARTITION,
        wall?.thicknessMm ?: state.drawingThicknessMm
    )
}

/** Copia independiente de un tipo, que pasa a ser el usado. */
fun BimEditorViewModel.duplicateWallType(typeId: BimWallTypeId) {
    val source = state.document.wallType(typeId) ?: return
    createWallType(source.name, source.function, source.thicknessMm, source.layers, source)
}

/** Crea un tipo a partir de una solución predefinida. */
fun BimEditorViewModel.newWallTypeFromTemplate(template: BimWallCatalog.Template) {
    createWallType(
        template.name, template.function, layersThicknessMm(template.layers), template.layers
    )
}

/** Cambia de lado la cara exterior del muro seleccionado. */
fun BimEditorViewModel.flipSelectedWall() {
    val selected = state.selectedWallId ?: return
    runSelectedWallEdit("Muro volteado.") { BimWallTypeCommands.flip(state.document, selected) }
}

internal fun BimEditorViewModel.createWallType(
    baseName: String,
    function: BimWallFunction,
    thicknessMm: Double,
    layers: List<BimWallLayer> = emptyList(),
    source: BimWallType? = null
) {
    if (state.storageError != null || state.migrationRequired) return
    val type = BimWallType(
        BimWallTypeId.generate(), BimWallTypeCommands.freeName(state.document, baseName),
        function, thicknessMm, layers, source?.acousticRaDba, source?.fireResistance
    )
    val selected = state.selectedWallId?.takeIf { state.activeTool == BimEditorTool.SELECT }
    val message = "Tipo «" + type.name + "» creado."
    if (selected != null) {
        runSelectedWallEdit(message) {
            BimWallTypeCommands.assign(state.document, selected, type.id, type)
        }
    } else {
        runWallCommand(BimWallTypeCommands.create(state.document, type), message)
    }
    if (state.document.wallType(type.id) != null) {
        state = state.copy(wallTypeId = type.id, editingTypeId = type.id)
        savePreferences()
    }
}

/** Guarda un material y sus datos; afecta a todos los tipos que lo usan. */
fun BimEditorViewModel.saveMaterial(material: BimMaterial) {
    runWallCommand(BimCommand.PutMaterial(material), "Material «" + material.name + "» guardado.")
}

/** Abre o cierra el editor de un tipo. */
fun BimEditorViewModel.editWallType(typeId: BimWallTypeId?) {
    state = state.copy(editingTypeId = typeId)
}

/** Guarda el tipo y actualiza todos sus muros en un solo paso. */
fun BimEditorViewModel.saveWallType(type: BimWallType) {
    try {
        runWallCommand(
            BimWallTypeCommands.update(state.document, type.copy(name = type.name.trim())),
            "Tipo «" + type.name.trim() + "» guardado."
        )
    } catch (error: Exception) {
        state = state.copy(message = error.message ?: "No se pudo guardar el tipo.")
    }
}

/** Borra un tipo que no use ningún muro. */
fun BimEditorViewModel.deleteWallType(typeId: BimWallTypeId) {
    if (state.document.walls().any { it.typeId == typeId }) {
        state = state.copy(message = "Hay muros con este tipo: cámbialos antes de borrarlo.")
        return
    }
    runWallCommand(BimCommand.RemoveWallType(typeId), "Tipo borrado.")
    if (state.document.wallType(typeId) == null) state = state.copy(editingTypeId = null, editingSlabTypeId = null)
}

/** Elige el tipo de los forjados nuevos hasta que se cambie. */
fun BimEditorViewModel.chooseSlabType(id: BimSlabTypeId?) {
    state = state.copy(slabTypeId = id)
    savePreferences()
}

/** Crea un tipo desde una plantilla, o usa el que ya exista con su nombre. */
fun BimEditorViewModel.slabTypeFromTemplate(template: BimSlabCatalog.Template): BimSlabTypeId? {
    state.document.slabTypes().firstOrNull { it.name == template.name }?.let { return it.id }
    val type = BimSlabType(BimSlabTypeId.generate(), template.name, template.use, template.layers)
    runWallCommand(BimSlabCommands.createType(state.document, type), "Tipo «" + type.name + "» creado.")
    return type.id.takeIf { state.document.slabType(it) != null }
}

/** Asigna un tipo al forjado seleccionado y lo deja elegido. */
fun BimEditorViewModel.assignSlabType(id: BimSlabTypeId?) {
    val slab = state.selectedSlabId?.let(state.document::slab) ?: return
    chooseSlabType(id)
    runWallCommand(BimSlabCommands.assign(slab, id?.let(state.document::slabType)), "Tipo del forjado cambiado.")
}

fun BimEditorViewModel.editSlabType(id: BimSlabTypeId?) {
    state = state.copy(editingSlabTypeId = id)
}

fun BimEditorViewModel.saveSlabType(type: BimSlabType) {
    runWallCommand(BimSlabCommands.updateType(state.document, type), "Tipo de forjado guardado.")
}

fun BimEditorViewModel.duplicateSlabType(id: BimSlabTypeId) {
    val source = state.document.slabType(id) ?: return
    val copy = source.copy(
        id = BimSlabTypeId.generate(), name = BimSlabCommands.freeTypeName(state.document, source.name)
    )
    runWallCommand(BimSlabCommands.createType(state.document, copy), "Tipo duplicado.")
    if (state.document.slabType(copy.id) != null) state = state.copy(editingSlabTypeId = copy.id)
}

fun BimEditorViewModel.deleteSlabType(id: BimSlabTypeId) {
    if (state.document.slabs().any { it.typeId == id } ||
        state.document.elements().any { it is BimRoof && it.typeId == id }
    ) {
        state = state.copy(message = "Ese tipo está en uso: cambia antes sus forjados.")
        return
    }
    runWallCommand(BimCommand.RemoveSlabType(id), "Tipo borrado.")
    if (state.document.slabType(id) == null) {
        state = state.copy(editingSlabTypeId = null)
        if (state.slabTypeId == id) chooseSlabType(null)
        if (state.roofTypeId == id) chooseRoofType(null)
    }
}
