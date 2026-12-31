package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimLibraryKind
import com.personal.laserplan.bim.presentation.wallsSharingType
import com.personal.laserplan.bim.presentation.saveWallTypeForSelection
import com.personal.laserplan.bim.presentation.chooseWallType
import com.personal.laserplan.bim.presentation.deleteWallType
import com.personal.laserplan.bim.presentation.duplicateWallType
import com.personal.laserplan.bim.presentation.editWallType
import com.personal.laserplan.bim.presentation.newWallType
import com.personal.laserplan.bim.presentation.newWallTypeFromTemplate
import com.personal.laserplan.bim.presentation.saveMaterial
import com.personal.laserplan.bim.presentation.saveWallType
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLayerFunction
import com.personal.laserplan.geometry.bim.BimMaterial
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimSlabCatalog
import com.personal.laserplan.geometry.bim.BimWallCatalog
import com.personal.laserplan.geometry.bim.BimWallLayer
import com.personal.laserplan.geometry.bim.BimWallPhysics
import com.personal.laserplan.geometry.bim.layersThicknessMm
import com.personal.laserplan.geometry.bim.BimWallFunction
import com.personal.laserplan.geometry.bim.BimWallType
import com.personal.laserplan.geometry.bim.BimWallTypeId

private fun BimWallFunction.label(): String = when (this) {
    BimWallFunction.FACADE -> "Fachada"
    BimWallFunction.PARTY -> "Medianería"
    BimWallFunction.PARTITION -> "Tabique"
    BimWallFunction.LOADBEARING -> "Muro de carga"
    BimWallFunction.RETAINING -> "Contención"
}

internal fun millimeters(value: Double): String = value.toString().removeSuffix(".0")

/** Lista de tipos del plano, con el genérico y la creación de uno nuevo. */
@Composable
internal fun BimWallTypeSelector(
    document: BimDocument,
    selected: BimWallTypeId?,
    viewModel: BimEditorViewModel
) {
    var open by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    val library = LocalBimLibrary.current
    if (picking && library != null) {
        BimLibraryPicker(
            library, viewModel, accepts = { _, item -> item.kind == BimLibraryKind.WALL },
            onAdded = { viewModel.chooseWallType(BimWallTypeId(it)) }, onDismiss = { picking = false }
        )
    }
    val type = selected?.let(document::wallType)
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("wall-type-selector")
        ) {
            Text(
                (type?.let { it.name + " · " + millimeters(it.thicknessMm) + " mm" }
                    ?: "Genérico (grosor libre)") + "  ▾"
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(
                text = { Text("Genérico (grosor libre)") },
                onClick = { open = false; viewModel.chooseWallType(null) }
            )
            document.wallTypes().sortedBy { it.name.lowercase() }.forEach { item ->
                DropdownMenuItem(
                    text = { Text(item.name + " · " + millimeters(item.thicknessMm) + " mm") },
                    onClick = { open = false; viewModel.chooseWallType(item.id) }
                )
            }
            DropdownMenuItem(
                text = { Text("Nuevo tipo") },
                onClick = { open = false; viewModel.newWallType() }
            )
            if (library != null) {
                DropdownMenuItem(
                    text = { Text("Desde la biblioteca…") }, onClick = { open = false; picking = true }
                )
            }
            BimWallCatalog.templates.forEach { template ->
                DropdownMenuItem(
                    text = { Text("Plantilla: " + template.name) },
                    onClick = { open = false; viewModel.newWallTypeFromTemplate(template) }
                )
            }
        }
    }
}

internal data class LayerDraft(val materialId: BimMaterialId, val thickness: String, val function: BimLayerFunction)

internal fun BimLayerFunction.label(): String = when (this) {
    BimLayerFunction.STRUCTURE -> "Estructura"
    BimLayerFunction.INSULATION -> "Aislamiento"
    BimLayerFunction.WATERPROOFING -> "Impermeable"
    BimLayerFunction.CAVITY -> "Cámara"
    BimLayerFunction.FINISH -> "Acabado"
}

/** Color «#RRGGBB» de un material. */
internal fun materialColor(hex: String): Color = Color(0xFF000000 or hex.removePrefix("#").toLong(16))

@Composable
internal fun LayerRow(
    draft: LayerDraft,
    index: Int,
    document: BimDocument,
    onChange: (LayerDraft) -> Unit,
    onUp: () -> Unit,
    onRemove: () -> Unit,
    onData: () -> Unit,
    catalog: List<BimMaterial> = BimWallCatalog.materials
) {
    var materialsOpen by remember { mutableStateOf(false) }
    var functionsOpen by remember { mutableStateOf(false) }
    fun material(id: BimMaterialId) = document.material(id) ?: BimSlabCatalog.material(id)
    val current = material(draft.materialId)
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(16.dp).background(materialColor(current?.color ?: "#FFFFFF"))
                    .border(1.dp, MaterialTheme.colorScheme.outline)
            )
            Box(Modifier.weight(1f)) {
                TextButton(onClick = { materialsOpen = true }) { Text((current?.name ?: "Material") + "  ▾") }
                DropdownMenu(expanded = materialsOpen, onDismissRequest = { materialsOpen = false }) {
                    (document.materials() + catalog.filter { document.material(it.id) == null })
                        .forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.name) },
                            onClick = { materialsOpen = false; onChange(draft.copy(materialId = item.id)) }
                        )
                    }
                }
            }
            TextButton(onClick = onData) { Text("Datos") }
            TextButton(onClick = onUp, enabled = index > 0) { Text("↑") }
            TextButton(onClick = onRemove) { Text("✕") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft.thickness,
                onValueChange = { onChange(draft.copy(thickness = it)) },
                label = { Text("mm") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag("layer-thickness-$index")
            )
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { functionsOpen = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(draft.function.label() + "  ▾")
                }
                DropdownMenu(expanded = functionsOpen, onDismissRequest = { functionsOpen = false }) {
                    BimLayerFunction.values().forEach { item ->
                        DropdownMenuItem(
                            text = { Text(item.label()) },
                            onClick = { functionsOpen = false; onChange(draft.copy(function = item)) }
                        )
                    }
                }
            }
        }
    }
}

/** Editor de un tipo: sus cambios afectan a todos los muros que lo usan. */
@Composable
internal fun BimWallTypeEditor(
    document: BimDocument,
    type: BimWallType,
    viewModel: BimEditorViewModel
) {
    var acoustic by remember(type.id, type.acousticRaDba) {
        mutableStateOf(type.acousticRaDba?.let(::millimeters) ?: "")
    }
    var fire by remember(type.id, type.fireResistance) { mutableStateOf(type.fireResistance ?: "") }
    var materialId by remember(type.id) { mutableStateOf<BimMaterialId?>(null) }
    val uses = document.walls().count { it.typeId == type.id }
    var name by remember(type.id, type.name) { mutableStateOf(type.name) }
    var thickness by remember(type.id, type.thicknessMm) { mutableStateOf(millimeters(type.thicknessMm)) }
    var function by remember(type.id, type.function) { mutableStateOf(type.function) }
    var functionsOpen by remember { mutableStateOf(false) }
    var scoped by remember(type.id) { mutableStateOf<BimWallType?>(null) }
    var layers by remember(type.id, type.layers) {
        mutableStateOf(type.layers.map { LayerDraft(it.materialId, millimeters(it.thicknessMm), it.function) })
    }
    fun parsed(): List<BimWallLayer>? = layers.map { draft ->
        val value = draft.thickness.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 && it.isFinite() }
            ?: return null
        BimWallLayer(draft.materialId, value, draft.function)
    }
    val focusManager = LocalFocusManager.current

    Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Tipo de muro · en uso: " + uses,
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { viewModel.editWallType(null) }) { Text("Cerrar") }
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nombre") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("wall-type-name")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    OutlinedButton(
                        onClick = { functionsOpen = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(function.label() + "  ▾") }
                    DropdownMenu(expanded = functionsOpen, onDismissRequest = { functionsOpen = false }) {
                        BimWallFunction.values().forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label()) },
                                onClick = { functionsOpen = false; function = item }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = if (layers.isEmpty()) thickness
                        else parsed()?.let { millimeters(layersThicknessMm(it)) } ?: "—",
                    onValueChange = { thickness = it },
                    readOnly = layers.isNotEmpty(),
                    label = { Text(if (layers.isEmpty()) "Grosor mm" else "Total mm") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("wall-type-thickness")
                )
            }
            if (layers.isNotEmpty()) {
                Text("Capas, de exterior a interior", style = MaterialTheme.typography.labelSmall)
            }
            layers.forEachIndexed { index, draft ->
                LayerRow(
                    draft = draft,
                    index = index,
                    document = document,
                    onChange = { changed -> layers = layers.toMutableList().also { it[index] = changed } },
                    onUp = {
                        if (index > 0) layers = layers.toMutableList().also {
                            it[index] = it[index - 1]
                            it[index - 1] = draft
                        }
                    },
                    onRemove = { layers = layers.filterIndexed { i, _ -> i != index } },
                    onData = { materialId = draft.materialId }
                )
            }
            OutlinedButton(
                onClick = {
                    // La primera capa parte del grosor que ya tenía el tipo.
                    layers = layers + LayerDraft(
                        BimWallCatalog.materials.first().id,
                        if (layers.isEmpty()) thickness else "10",
                        if (layers.isEmpty()) BimLayerFunction.STRUCTURE else BimLayerFunction.FINISH
                    )
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Añadir capa") }
            parsed()?.takeIf { it.isNotEmpty() }?.let { current ->
                val preview = type.copy(
                    function = function, layers = current, thicknessMm = layersThicknessMm(current)
                )
                BimWallResults(
                    BimWallPhysics.analyze(preview) { document.material(it) ?: BimWallCatalog.material(it) },
                    viewModel.state.climateZone,
                    viewModel::setClimateZone
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = acoustic, onValueChange = { acoustic = it }, label = { Text("RA dBA") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = fire, onValueChange = { fire = it }, label = { Text("Fuego EI") },
                    singleLine = true, modifier = Modifier.weight(1f)
                )
            }
            materialId?.let { id ->
                (document.material(id) ?: BimWallCatalog.material(id))?.let { material ->
                    BimMaterialDialog(
                        material = material,
                        onSave = { saved ->
                            viewModel.saveMaterial(saved)
                            // Un material nuevo sustituye al anterior en las capas abiertas.
                            layers = layers.map {
                                if (it.materialId == id) it.copy(materialId = saved.id) else it
                            }
                            materialId = null
                        },
                        onDismiss = { materialId = null }
                    )
                }
            }
            Button(
                onClick = {
                    val drafted = parsed()
                    val value = if (layers.isEmpty()) thickness.trim().replace(',', '.').toDoubleOrNull()
                        else drafted?.let(::layersThicknessMm)
                    val ra = acoustic.trim().replace(',', '.').toDoubleOrNull()
                    if (value == null || drafted == null || (acoustic.isNotBlank() && ra == null)) {
                        viewModel.showMessage("Revisa los números del tipo.")
                    } else {
                        focusManager.clearFocus(force = true)
                        val edited = type.copy(
                            name = name, function = function, thicknessMm = value, layers = drafted,
                            acousticRaDba = ra, fireResistance = fire.trim().ifEmpty { null }
                        )
                        if (edited != type && viewModel.wallsSharingType(type.id) > 0) scoped = edited
                        else viewModel.saveWallType(edited)
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Guardar tipo") }
            scoped?.let { edited ->
                BimTypeScopeDialog(
                    viewModel.wallsSharingType(type.id), "muros",
                    onAll = { scoped = null; viewModel.saveWallType(edited) },
                    onOne = { scoped = null; viewModel.saveWallTypeForSelection(edited) },
                    onDismiss = { scoped = null }
                )
            }
            BimSaveToLibraryButton(document, BimLibraryKind.WALL, type.id.value)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = { viewModel.duplicateWallType(type.id) },
                    modifier = Modifier.weight(1f)
                ) { Text("Duplicar") }
                OutlinedButton(
                    onClick = { viewModel.deleteWallType(type.id) },
                    modifier = Modifier.weight(1f)
                ) { Text("Borrar tipo", color = MaterialTheme.colorScheme.error) }
            }
        }
    }
}
