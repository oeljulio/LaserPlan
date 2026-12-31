package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.personal.laserplan.bim.presentation.assignSectionType
import com.personal.laserplan.bim.presentation.createSectionTypeFromSelection
import com.personal.laserplan.bim.presentation.deleteSectionType
import com.personal.laserplan.bim.presentation.piecesSharingSectionType
import com.personal.laserplan.bim.presentation.saveSectionType
import com.personal.laserplan.bim.presentation.saveSectionTypeForSelection
import com.personal.laserplan.geometry.bim.BimBeam
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLibraryKind
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimSectionKind
import com.personal.laserplan.geometry.bim.BimSectionType
import com.personal.laserplan.geometry.bim.BimSectionTypeCatalog
import com.personal.laserplan.geometry.bim.BimSectionTypeCommands
import com.personal.laserplan.geometry.bim.BimSectionTypeId
import com.personal.laserplan.geometry.bim.BimSlabCatalog

private fun materialName(document: BimDocument, id: BimMaterialId) =
    (document.material(id) ?: BimSlabCatalog.material(id))?.name ?: id.value

private fun summary(document: BimDocument, type: BimSectionType) = type.name + " · " +
    (if (type.circular) "Ø" + millimeters(type.widthMm)
    else millimeters(type.widthMm) + "×" + millimeters(type.depthMm)) + " mm · " +
    materialName(document, type.materialId)

@Composable
private fun SectionMenu(label: String, tag: String, content: @Composable (() -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
        ) { Text("$label  ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { content { open = false } }
    }
}

/** Tipo del pilar o viga [element]: elegirlo, crearlo, editarlo o traerlo de la biblioteca. */
@Composable
internal fun BimSectionTypeRow(document: BimDocument, element: BimBuildingElement, viewModel: BimEditorViewModel) {
    val kind = if (element is BimColumn) BimSectionKind.COLUMN else BimSectionKind.BEAM
    val typeId = when (element) {
        is BimColumn -> element.typeId
        is BimBeam -> element.typeId
        else -> return
    }
    val type = typeId?.let(document::sectionType)
    var picking by remember(element.id) { mutableStateOf(false) }
    var editing by remember(element.id) { mutableStateOf(false) }
    val library = LocalBimLibrary.current
    if (picking && library != null) {
        BimLibraryPicker(
            library, viewModel,
            accepts = { source, item ->
                item.kind == BimLibraryKind.SECTION &&
                    source.sectionType(BimSectionTypeId(item.id))?.kind == kind
            },
            onAdded = { viewModel.assignSectionType(BimSectionTypeId(it)) }, onDismiss = { picking = false }
        )
    }
    val types = document.sectionTypes().filter { it.kind == kind }.sortedBy { it.name.lowercase() }
    SectionMenu(type?.let { summary(document, it) } ?: "Sin tipo (medidas libres)", "section-type-selector") { close ->
        DropdownMenuItem(
            text = { Text("Sin tipo (medidas libres)") },
            onClick = { close(); viewModel.assignSectionType(null) }
        )
        types.forEach { item ->
            DropdownMenuItem(
                text = { Text(summary(document, item)) },
                onClick = { close(); viewModel.assignSectionType(item.id) }
            )
        }
        if (library != null) {
            DropdownMenuItem(text = { Text("Desde la biblioteca…") }, onClick = { close(); picking = true })
        }
        BimSectionTypeCatalog.templates
            .filter { template -> template.kind == kind && types.none { it.name == template.name } }
            .forEach { template ->
                DropdownMenuItem(
                    text = { Text("Plantilla: " + template.name) },
                    onClick = { close(); viewModel.saveSectionTypeForSelection(template) }
                )
            }
        types.filter { BimSectionTypeCommands.uses(document, it.id).isEmpty() }.forEach { item ->
            DropdownMenuItem(
                text = { Text("Borrar sin usar: " + item.name, color = MaterialTheme.colorScheme.error) },
                onClick = { close(); viewModel.deleteSectionType(item.id) }
            )
        }
    }
    if (type == null) {
        TextButton(onClick = viewModel::createSectionTypeFromSelection) { Text("Crear tipo con estas medidas") }
    } else {
        TextButton(
            onClick = { editing = !editing }, modifier = Modifier.testTag("section-type-edit")
        ) { Text(if (editing) "Cerrar el tipo" else "Editar el tipo") }
        if (editing) SectionTypeEditor(document, type, viewModel)
    }
}

@Composable
private fun SectionTypeEditor(document: BimDocument, type: BimSectionType, viewModel: BimEditorViewModel) {
    var name by remember(type) { mutableStateOf(type.name) }
    var circular by remember(type) { mutableStateOf(type.circular) }
    var width by remember(type) { mutableStateOf(millimeters(type.widthMm)) }
    var depth by remember(type) { mutableStateOf(millimeters(type.depthMm)) }
    var material by remember(type) { mutableStateOf(type.materialId) }
    var scoped by remember(type) { mutableStateOf<BimSectionType?>(null) }
    val focus = LocalFocusManager.current
    val beam = type.kind == BimSectionKind.BEAM

    fun drafted(): BimSectionType? {
        val w = width.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
        val d = if (circular) w else depth.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }
        if (w == null || d == null) {
            viewModel.showMessage("Revisa los números.")
            return null
        }
        return type.copy(name = name.trim(), circular = circular, widthMm = w, depthMm = d, materialId = material)
    }

    @Composable
    fun number(value: String, label: String, tag: String, modifier: Modifier, change: (String) -> Unit) {
        OutlinedTextField(
            value = value, onValueChange = change, label = { Text(label) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text), modifier = modifier.testTag(tag)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = name, onValueChange = { name = it }, label = { Text("Nombre del tipo") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("section-type-name")
        )
        if (!beam) {
            SectionMenu(if (circular) "Circular" else "Rectangular", "section-type-shape") { close ->
                DropdownMenuItem(text = { Text("Rectangular") }, onClick = { close(); circular = false })
                DropdownMenuItem(text = { Text("Circular") }, onClick = { close(); circular = true })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            val label = if (circular) "Diámetro mm" else "Ancho mm"
            number(width, label, "section-type-width", Modifier.weight(1f)) { width = it }
            if (!circular) {
                number(depth, if (beam) "Canto mm" else "Fondo mm", "section-type-depth", Modifier.weight(1f)) {
                    depth = it
                }
            }
        }
        SectionMenu(materialName(document, material), "section-type-material") { close ->
            (listOf("hormigon-armado", "acero").map(::BimMaterialId) + type.materialId).distinct().forEach { id ->
                DropdownMenuItem(text = { Text(materialName(document, id)) }, onClick = { close(); material = id })
            }
        }
        OutlinedButton(
            onClick = {
                val edited = drafted()
                if (edited != null && edited != type) {
                    focus.clearFocus(force = true)
                    if (viewModel.piecesSharingSectionType(type.id) > 0) scoped = edited
                    else viewModel.saveSectionType(edited)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("section-type-save")
        ) { Text("Guardar tipo") }
        scoped?.let { edited ->
            BimTypeScopeDialog(
                viewModel.piecesSharingSectionType(type.id), if (beam) "vigas" else "pilares",
                onAll = { scoped = null; viewModel.saveSectionType(edited) },
                onOne = { scoped = null; viewModel.saveSectionTypeForSelection(edited) },
                onDismiss = { scoped = null }
            )
        }
        OutlinedButton(
            onClick = { viewModel.saveSectionTypeForSelection(type) }, modifier = Modifier.fillMaxWidth()
        ) { Text("Duplicar para esta pieza") }
        BimSaveToLibraryButton(document, BimLibraryKind.SECTION, type.id.value)
    }
}
