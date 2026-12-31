package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.unit.dp
import com.personal.laserplan.geometry.bim.BimCeiling
import com.personal.laserplan.geometry.bim.BimCeilingFinish
import com.personal.laserplan.geometry.bim.BimCeilingType
import com.personal.laserplan.geometry.bim.BimTiling
import com.personal.laserplan.geometry.bim.BimTilingType
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.assignPartType
import com.personal.laserplan.bim.presentation.createPartTypeFromSelection
import com.personal.laserplan.bim.presentation.deletePartType
import com.personal.laserplan.bim.presentation.piecesSharingPartType
import com.personal.laserplan.bim.presentation.savePartType
import com.personal.laserplan.bim.presentation.savePartTypeForSelection
import com.personal.laserplan.geometry.bim.BimBuildingElement
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimGate
import com.personal.laserplan.geometry.bim.BimGateInfill
import com.personal.laserplan.geometry.bim.BimGateType
import com.personal.laserplan.geometry.bim.BimLibraryKind
import com.personal.laserplan.geometry.bim.BimPartKind
import com.personal.laserplan.geometry.bim.BimPartType
import com.personal.laserplan.geometry.bim.BimPartTypeCatalog
import com.personal.laserplan.geometry.bim.BimPartTypeCommands
import com.personal.laserplan.geometry.bim.BimPartTypeId
import com.personal.laserplan.geometry.bim.BimRailing
import com.personal.laserplan.geometry.bim.BimRailingKind
import com.personal.laserplan.geometry.bim.BimRailingType
import com.personal.laserplan.geometry.bim.BimStair
import com.personal.laserplan.geometry.bim.BimStairType
import com.personal.laserplan.geometry.bim.partTypeId

private fun summary(type: BimPartType) = type.name + " · " + when (type) {
    is BimStairType -> "ancho " + millimeters(type.widthMm) + ", huella " + millimeters(type.treadMm)
    is BimRailingType -> type.railingKind.label.lowercase() + ", " + millimeters(type.heightMm) + " mm"
    is BimGateType -> millimeters(type.heightMm) + " mm, " +
        (if (type.leaves == 1) "una hoja, " else "dos hojas, ") + type.infill.label.lowercase()
    is BimCeilingType -> type.finish.label.lowercase() + ", " + millimeters(type.boardMm) + " mm"
    is BimTilingType -> millimeters(type.thicknessMm) + " mm"
}

@Composable
private fun PartMenu(label: String, tag: String, content: @Composable (() -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(
            onClick = { open = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag(tag)
        ) { Text("$label  ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) { content { open = false } }
    }
}

/** Tipo de la pieza [element]: elegirlo, crearlo, editarlo o traerlo. */
@Composable
internal fun BimPartTypeRow(document: BimDocument, element: BimBuildingElement, viewModel: BimEditorViewModel) {
    val kind = when (element) {
        is BimStair -> BimPartKind.STAIR
        is BimRailing -> BimPartKind.RAILING
        is BimGate -> BimPartKind.GATE
        is BimCeiling -> BimPartKind.CEILING
        is BimTiling -> BimPartKind.TILING
        else -> return
    }
    val type = element.partTypeId?.let(document::partType)
    var picking by remember(element.id) { mutableStateOf(false) }
    var editing by remember(element.id) { mutableStateOf(false) }
    val library = LocalBimLibrary.current
    fun fits(item: BimPartType) = item.kind == kind
    if (picking && library != null) {
        BimLibraryPicker(
            library, viewModel,
            accepts = { source, item ->
                item.kind == BimLibraryKind.PART &&
                    source.partType(BimPartTypeId(item.id))?.let(::fits) == true
            },
            onAdded = { viewModel.assignPartType(BimPartTypeId(it)) }, onDismiss = { picking = false }
        )
    }
    val types = document.partTypes().filter(::fits).sortedBy { it.name.lowercase() }
    PartMenu(type?.let(::summary) ?: "Sin tipo (medidas libres)", "part-type-selector") { close ->
        DropdownMenuItem(
            text = { Text("Sin tipo (medidas libres)") },
            onClick = { close(); viewModel.assignPartType(null) }
        )
        types.forEach { item ->
            DropdownMenuItem(text = { Text(summary(item)) }, onClick = { close(); viewModel.assignPartType(item.id) })
        }
        if (library != null) {
            DropdownMenuItem(text = { Text("Desde la biblioteca…") }, onClick = { close(); picking = true })
        }
        BimPartTypeCatalog.templates
            .filter { template -> fits(template) && types.none { it.name == template.name } }
            .forEach { template ->
                DropdownMenuItem(
                    text = { Text("Plantilla: " + template.name) },
                    onClick = { close(); viewModel.savePartTypeForSelection(template) }
                )
            }
        types.filter { BimPartTypeCommands.uses(document, it.id).isEmpty() }.forEach { item ->
            DropdownMenuItem(
                text = { Text("Borrar sin usar: " + item.name, color = MaterialTheme.colorScheme.error) },
                onClick = { close(); viewModel.deletePartType(item.id) }
            )
        }
    }
    if (type == null) {
        TextButton(onClick = viewModel::createPartTypeFromSelection) { Text("Crear tipo con estas medidas") }
    } else {
        TextButton(
            onClick = { editing = !editing }, modifier = Modifier.testTag("part-type-edit")
        ) { Text(if (editing) "Cerrar el tipo" else "Editar el tipo") }
        if (editing) PartTypeEditor(document, type, viewModel)
    }
}

/** Campos de un tipo; los números van en el orden en que se leen abajo. */
@Composable
private fun PartTypeEditor(document: BimDocument, type: BimPartType, viewModel: BimEditorViewModel) {
    val fields: List<Pair<String, Double>> = when (type) {
        is BimStairType -> listOf(
            "Ancho mm" to type.widthMm, "Huella mm" to type.treadMm, "Espesor losa mm" to type.waistMm,
            "Altura libre mm" to type.headroomMm
        )
        is BimRailingType -> if (type.railingKind == BimRailingKind.BARS) listOf(
            "Altura mm" to type.heightMm, "Hueco máximo mm" to type.clearMm, "Barrote mm" to type.barMm,
            "Barandal mm" to type.railMm
        ) else listOf("Altura mm" to type.heightMm, "Diámetro mm" to type.railMm)
        is BimGateType -> listOf("Alto de hoja mm" to type.heightMm)
        is BimCeilingType -> listOf("Placa mm" to type.boardMm)
        is BimTilingType -> listOf("Espesor mm" to type.thicknessMm)
    }
    var name by remember(type) { mutableStateOf(type.name) }
    var values by remember(type) { mutableStateOf(fields.map { millimeters(it.second) }) }
    var restricted by remember(type) { mutableStateOf((type as? BimStairType)?.restrictedUse ?: false) }
    var leaves by remember(type) { mutableStateOf((type as? BimGateType)?.leaves ?: 1) }
    var infill by remember(type) { mutableStateOf((type as? BimGateType)?.infill ?: BimGateInfill.SHEET) }
    var finish by remember(type) {
        mutableStateOf((type as? BimCeilingType)?.finish ?: BimCeilingFinish.PLASTERBOARD)
    }
    var scoped by remember(type) { mutableStateOf<BimPartType?>(null) }
    val focus = LocalFocusManager.current

    fun drafted(): BimPartType? {
        val numbers = values.map { it.trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite) }
        if (numbers.any { it == null }) {
            viewModel.showMessage("Revisa los números.")
            return null
        }
        val n = numbers.map { it!! }
        return when (type) {
            is BimStairType -> type.copy(
                name = name.trim(), widthMm = n[0], treadMm = n[1], waistMm = n[2], headroomMm = n[3],
                restrictedUse = restricted
            )
            is BimRailingType -> if (type.railingKind == BimRailingKind.BARS) type.copy(
                name = name.trim(), heightMm = n[0], clearMm = n[1], barMm = n[2], railMm = n[3]
            ) else type.copy(name = name.trim(), heightMm = n[0], railMm = n[1])
            is BimGateType -> type.copy(name = name.trim(), heightMm = n[0], leaves = leaves, infill = infill)
            is BimCeilingType -> type.copy(name = name.trim(), finish = finish, boardMm = n[0])
            is BimTilingType -> type.copy(name = name.trim(), thicknessMm = n[0])
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedTextField(
            value = name, onValueChange = { name = it }, label = { Text("Nombre del tipo") }, singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("part-type-name")
        )
        fields.forEachIndexed { index, field ->
            BimNumberField(
                value = values[index],
                onValueChange = { text -> values = values.toMutableList().also { it[index] = text } },
                label = { Text(field.first) },
                steps = bimMillimetreSteps(field.first),
                modifier = Modifier.fillMaxWidth().testTag("part-type-field-$index")
            )
        }
        if (type is BimStairType) {
            PartMenu(if (restricted) "Uso restringido (vivienda)" else "Uso general", "part-type-use") { close ->
                DropdownMenuItem(text = { Text("Uso general") }, onClick = { close(); restricted = false })
                DropdownMenuItem(
                    text = { Text("Uso restringido (vivienda)") }, onClick = { close(); restricted = true }
                )
            }
        }
        if (type is BimCeilingType) {
            PartMenu(finish.label, "part-type-finish") { close ->
                BimCeilingFinish.values().forEach { item ->
                    DropdownMenuItem(text = { Text(item.label) }, onClick = { close(); finish = item })
                }
            }
        }
        if (type is BimGateType) {
            PartMenu(if (leaves == 1) "Una hoja" else "Dos hojas", "part-type-leaves") { close ->
                DropdownMenuItem(text = { Text("Una hoja") }, onClick = { close(); leaves = 1 })
                DropdownMenuItem(text = { Text("Dos hojas") }, onClick = { close(); leaves = 2 })
            }
            PartMenu(infill.label, "part-type-infill") { close ->
                BimGateInfill.values().forEach { item ->
                    DropdownMenuItem(text = { Text(item.label) }, onClick = { close(); infill = item })
                }
            }
        }
        OutlinedButton(
            onClick = {
                val edited = drafted()
                if (edited != null && edited != type) {
                    focus.clearFocus(force = true)
                    if (viewModel.piecesSharingPartType(type.id) > 0) scoped = edited
                    else viewModel.savePartType(edited)
                }
            },
            modifier = Modifier.fillMaxWidth().testTag("part-type-save")
        ) { Text("Guardar tipo") }
        scoped?.let { edited ->
            BimTypeScopeDialog(
                viewModel.piecesSharingPartType(type.id), type.kind.plural,
                onAll = { scoped = null; viewModel.savePartType(edited) },
                onOne = { scoped = null; viewModel.savePartTypeForSelection(edited) },
                onDismiss = { scoped = null }
            )
        }
        OutlinedButton(
            onClick = { viewModel.savePartTypeForSelection(type) }, modifier = Modifier.fillMaxWidth()
        ) { Text("Duplicar para esta pieza") }
        BimSaveToLibraryButton(document, BimLibraryKind.PART, type.id.value)
    }
}
