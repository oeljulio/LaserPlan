package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimLibraryKind
import com.personal.laserplan.bim.presentation.slabTypeUses
import com.personal.laserplan.bim.presentation.piecesSharingSlabType
import com.personal.laserplan.bim.presentation.saveSlabTypeForSelection
import com.personal.laserplan.bim.presentation.createSlabTypeFromSelection
import com.personal.laserplan.bim.presentation.assignSlabType
import com.personal.laserplan.bim.presentation.deleteSlabType
import com.personal.laserplan.bim.presentation.duplicateSlabType
import com.personal.laserplan.bim.presentation.editSlabType
import com.personal.laserplan.bim.presentation.saveMaterial
import com.personal.laserplan.bim.presentation.saveSlabType
import com.personal.laserplan.bim.presentation.slabTypeFromTemplate
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLayerFunction
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimSlabPhysics
import com.personal.laserplan.geometry.bim.BimSlabType
import com.personal.laserplan.geometry.bim.BimSlabTypeId
import com.personal.laserplan.geometry.bim.BimSlabUse
import com.personal.laserplan.geometry.bim.BimWallLayer
import com.personal.laserplan.geometry.bim.layersThicknessMm
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.ui.Alignment
import java.util.Locale
import com.personal.laserplan.geometry.bim.BimSlab
import java.math.BigDecimal

/** Tipo genérico, tipos del plano y plantillas. */
@Composable
internal fun BimSlabTypeSelector(
    document: BimDocument,
    selected: BimSlabTypeId?,
    viewModel: BimEditorViewModel,
    onChoose: (BimSlabTypeId?) -> Unit,
    roof: Boolean = false
) {
    var open by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val library = LocalBimLibrary.current
    if (picking && library != null) {
        BimLibraryPicker(
            library, viewModel,
            accepts = { source, item ->
                item.kind == BimLibraryKind.SLAB &&
                    (source.slabType(BimSlabTypeId(item.id))?.use == BimSlabUse.ROOF) == roof
            },
            onAdded = { onChoose(BimSlabTypeId(it)) }, onDismiss = { picking = false }
        )
    }
    val type = selected?.let(document::slabType)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("slab-type-selector")
        ) {
            Text((type?.let { it.name + " · " + millimeters(it.thicknessMm) + " mm" }
                ?: "Genérico (espesor libre)") + "  ▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Genérico (espesor libre)") }, onClick = { open = false; onChoose(null) }
            )
            document.slabTypes().filter { (it.use == BimSlabUse.ROOF) == roof }.sortedBy { it.name.lowercase() }
                .forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name + " · " + millimeters(item.thicknessMm) + " mm") },
                    onClick = { open = false; onChoose(item.id) }
                )
            }
            if (library != null) {
                DropdownMenuItem(
                    text = { Text("Desde la biblioteca…") }, onClick = { open = false; picking = true }
                )
            }
            BimSlabCatalog.templates.filter { template ->
                (template.use == BimSlabUse.ROOF) == roof && document.slabTypes().none { it.name == template.name }
            }
                .forEach { template ->
                    DropdownMenuItem(
                        text = { Text("Plantilla: " + template.name) },
                        onClick = {
                            open = false
                            viewModel.slabTypeFromTemplate(template)?.let(onChoose)
                        }
                    )
                }
        }
    }
}

private fun decimals(value: Double) = String.format(Locale.US, "%.2f", value)

/** Editor de un tipo de forjado: sus cambios afectan a todos los que lo usan. */
@Composable
internal fun BimSlabTypeEditor(document: BimDocument, type: BimSlabType, viewModel: BimEditorViewModel) {
    var name by remember(type) { mutableStateOf(type.name) }
    var use by remember(type) { mutableStateOf(type.use) }
    var usesOpen by remember { mutableStateOf(false) }
    var materialId by remember(type.id) { mutableStateOf<BimMaterialId?>(null) }
    var scoped by remember(type) { mutableStateOf<BimSlabType?>(null) }
    var layers by remember(type) {
        mutableStateOf(type.layers.map { LayerDraft(it.materialId, millimeters(it.thicknessMm), it.function) })
    }
    fun parsed(): List<BimWallLayer>? = layers.map { draft ->
        val value = draft.thickness.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
            ?: return null
        BimWallLayer(draft.materialId, value, draft.function)
    }
    fun material(id: BimMaterialId) = document.material(id) ?: BimSlabCatalog.material(id)
    val focus = LocalFocusManager.current

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Tipo de forjado · en uso: " + slabTypeUses(document, type.id),
                style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f)
            )
            TextButton(onClick = { viewModel.editSlabType(null) }) { Text("Cerrar") }
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it }, label = { Text("Nombre") }, singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Box {
            OutlinedButton(onClick = { usesOpen = true }, modifier = Modifier.fillMaxWidth()) {
                Text(use.label + "  ▾")
            }
            DropdownMenu(expanded = usesOpen, onDismissRequest = { usesOpen = false }) {
                BimSlabUse.values().forEach { item ->
                    DropdownMenuItem(text = { Text(item.label) }, onClick = { usesOpen = false; use = item })
                }
            }
        }
        Text(
            "Capas, de arriba abajo · total " +
                (parsed()?.let { millimeters(layersThicknessMm(it)) } ?: "—") + " mm",
            style = MaterialTheme.typography.labelSmall
        )
        layers.forEachIndexed { index, draft ->
            LayerRow(
                draft = draft, index = index, document = document,
                onChange = { changed -> layers = layers.toMutableList().also { it[index] = changed } },
                onUp = {
                    if (index > 0) layers = layers.toMutableList().also {
                        it[index] = it[index - 1]
                        it[index - 1] = draft
                    }
                },
                onRemove = { layers = layers.filterIndexed { i, _ -> i != index } },
                onData = { materialId = draft.materialId },
                catalog = BimSlabCatalog.offered
            )
        }
        OutlinedButton(
            onClick = {
                layers = layers + LayerDraft(BimSlabCatalog.materials.first().id, "10", BimLayerFunction.FINISH)
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Añadir capa") }
        parsed()?.takeIf { it.isNotEmpty() }?.let { current ->
            val result = BimSlabPhysics.analyze(type.copy(use = use, layers = current), ::material)
            Text(
                "Peso: " + decimals(result.massKgM2 * 9.81 / 1000.0) + " kN/m² (" +
                    result.massKgM2.toInt() + " kg/m²)" +
                    if (result.withoutDensity.isEmpty()) "" else " sin contar " + result.withoutDensity.joinToString(),
                style = MaterialTheme.typography.bodySmall
            )
            val up = result.transmittanceUpWM2K
            val down = result.transmittanceDownWM2K
            Text(
                if (up != null && down != null) {
                    "U: " + decimals(up) + " (calor hacia arriba) · " + decimals(down) + " (hacia abajo) W/m²·K"
                } else if (use == BimSlabUse.GROUND) "U: no se calcula sobre terreno o cámara."
                else "U: sin dato (falta λ).",
                style = MaterialTheme.typography.bodySmall
            )
        }
        materialId?.let { id ->
            material(id)?.let { item ->
                BimMaterialDialog(
                    material = item,
                    onSave = { saved ->
                        viewModel.saveMaterial(saved)
                        layers = layers.map { if (it.materialId == id) it.copy(materialId = saved.id) else it }
                        materialId = null
                    },
                    onDismiss = { materialId = null }
                )
            }
        }
        Button(
            onClick = {
                val drafted = parsed()
                if (drafted.isNullOrEmpty()) {
                    viewModel.showMessage("Revisa los espesores de las capas.")
                } else {
                    focus.clearFocus(force = true)
                    val edited = type.copy(name = name.trim(), use = use, layers = drafted)
                    if (edited != type && viewModel.piecesSharingSlabType(type.id) > 0) scoped = edited
                    else viewModel.saveSlabType(edited)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar tipo") }
        scoped?.let { edited ->
            BimTypeScopeDialog(
                viewModel.piecesSharingSlabType(type.id), "forjados o cubiertas",
                onAll = { scoped = null; viewModel.saveSlabType(edited) },
                onOne = { scoped = null; viewModel.saveSlabTypeForSelection(edited) },
                onDismiss = { scoped = null }
            )
        }
        BimSaveToLibraryButton(document, BimLibraryKind.SLAB, type.id.value)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = { viewModel.duplicateSlabType(type.id) }, modifier = Modifier.weight(1f)) {
                Text("Duplicar")
            }
            OutlinedButton(onClick = { viewModel.deleteSlabType(type.id) }, modifier = Modifier.weight(1f)) {
                Text("Borrar tipo", color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

private fun plain(value: Double) = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

/** Tipo, espesor y cota del forjado seleccionado. */
@Composable
internal fun BimSlabProperties(document: BimDocument, slab: BimSlab, viewModel: BimEditorViewModel) {
    var thickness by remember(slab) { mutableStateOf(plain(slab.thicknessMm)) }
    var top by remember(slab) { mutableStateOf(plain(slab.topOffsetMm)) }
    val focus = LocalFocusManager.current
    val numbers = KeyboardOptions(keyboardType = KeyboardType.Text)
    Column {
        Text(slab.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(4.dp))
        BimSlabTypeSelector(document, slab.typeId, viewModel, viewModel::assignSlabType)
        slab.typeId?.let { id ->
            TextButton(onClick = { viewModel.editSlabType(id) }) { Text("Editar capas del tipo") }
        }
        if (slab.typeId == null) {
            TextButton(onClick = { viewModel.createSlabTypeFromSelection() }) {
                Text("Crear tipo: hormigón con este espesor")
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = thickness, onValueChange = { thickness = it }, label = { Text("Espesor mm") },
                readOnly = slab.typeId != null,
                singleLine = true, keyboardOptions = numbers,
                modifier = Modifier.weight(1f).testTag("slab-thickness-field")
            )
            OutlinedTextField(
                value = top, onValueChange = { top = it }, label = { Text("Cota superior mm") },
                singleLine = true, keyboardOptions = numbers, modifier = Modifier.weight(1f)
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                focus.clearFocus()
                viewModel.updateSelectedSlab(
                    thickness.replace(',', '.').toDoubleOrNull(), top.replace(',', '.').toDoubleOrNull()
                )
            }) { Text("Guardar") }
            TextButton(onClick = viewModel::deleteSelectedSlab) {
                Text("Borrar", color = MaterialTheme.colorScheme.error)
            }
            TextButton(onClick = { viewModel.selectSlab(null) }) { Text("Cerrar") }
        }
    }
}
