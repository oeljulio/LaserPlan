package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDocument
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

private fun millimeters(value: Double): String = value.toString().removeSuffix(".0")

/** Lista de tipos del plano, con el genérico y la creación de uno nuevo. */
@Composable
internal fun BimWallTypeSelector(
    document: BimDocument,
    selected: BimWallTypeId?,
    viewModel: BimEditorViewModel
) {
    var open by remember { mutableStateOf(false) }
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
        }
    }
}

/** Editor de un tipo: sus cambios afectan a todos los muros que lo usan. */
@Composable
internal fun BimWallTypeEditor(type: BimWallType, uses: Int, viewModel: BimEditorViewModel) {
    var name by remember(type.id, type.name) { mutableStateOf(type.name) }
    var thickness by remember(type.id, type.thicknessMm) { mutableStateOf(millimeters(type.thicknessMm)) }
    var function by remember(type.id, type.function) { mutableStateOf(type.function) }
    var functionsOpen by remember { mutableStateOf(false) }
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
                    value = thickness,
                    onValueChange = { thickness = it },
                    label = { Text("Grosor mm") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f).testTag("wall-type-thickness")
                )
            }
            Button(
                onClick = {
                    val value = thickness.trim().replace(',', '.').toDoubleOrNull()
                    if (value == null) viewModel.showMessage("Introduce un grosor válido en milímetros.")
                    else {
                        focusManager.clearFocus(force = true)
                        viewModel.saveWallType(type.copy(name = name, function = function, thicknessMm = value))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Guardar tipo") }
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
