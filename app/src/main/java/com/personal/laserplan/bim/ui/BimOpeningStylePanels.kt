package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimOpeningCatalog
import com.personal.laserplan.geometry.bim.BimOpeningOperation
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningType
import java.util.Locale

/** Lista de tipos del plano, plantillas y «Sin carpintería». */
@Composable
internal fun BimOpeningStyleSelector(
    document: BimDocument,
    category: BimOpeningType,
    current: BimOpeningStyleId?,
    viewModel: BimEditorViewModel
) {
    var open by remember { mutableStateOf(false) }
    val name = current?.let { id ->
        document.openingStyle(id)?.name
            ?: BimOpeningCatalog.templates.firstOrNull { it.category == category }?.name
    } ?: "Sin carpintería"
    Box {
        OutlinedButton(
            onClick = { open = true },
            modifier = Modifier.fillMaxWidth().testTag("opening-style-selector")
        ) { Text("$name  ▾") }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            document.openingStyles().filter { it.category == category }.forEach { style ->
                DropdownMenuItem(
                    text = { Text(style.name) },
                    onClick = { open = false; viewModel.chooseOpeningStyle(category, style.id) }
                )
            }
            DropdownMenuItem(
                text = { Text("Sin carpintería") },
                onClick = { open = false; viewModel.chooseOpeningStyle(category, null) }
            )
            BimOpeningCatalog.templates.filter { it.category == category }.forEach { template ->
                DropdownMenuItem(
                    text = { Text("Plantilla: " + template.name) },
                    onClick = { open = false; viewModel.newOpeningStyle(template) }
                )
            }
        }
    }
}

private fun text(value: Double?) =
    value?.let { String.format(Locale.US, "%.1f", it).removeSuffix(".0") } ?: ""

/** Editor de un tipo de puerta o ventana. */
@Composable
internal fun BimOpeningStyleEditor(style: BimOpeningStyle, viewModel: BimEditorViewModel) {
    val door = style.category == BimOpeningType.DOOR
    var name by remember(style) { mutableStateOf(style.name) }
    var operation by remember(style) { mutableStateOf(style.operation) }
    var leaves by remember(style) { mutableStateOf(style.leaves) }
    var operationsOpen by remember { mutableStateOf(false) }
    val initial = listOf(
        text(style.widthMm), text(style.heightMm), text(style.sillMm), text(style.frameWidthMm),
        text(style.frameDepthMm), text(style.setbackMm), text(style.leafThicknessMm),
        text(style.sashWidthMm), text(style.glassThicknessMm)
    )
    var values by remember(style) { mutableStateOf(initial) }

    @Composable
    fun field(index: Int, label: String, modifier: Modifier) = OutlinedTextField(
        value = values[index],
        onValueChange = { value -> values = values.toMutableList().also { it[index] = value } },
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.testTag("style-field-$index")
    )

    Column(modifier = Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (door) "Tipo de puerta (mm)" else "Tipo de ventana (mm)",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f).padding(top = 12.dp)
            )
            TextButton(onClick = { viewModel.editOpeningStyle(null) }) { Text("Cerrar") }
        }
        OutlinedTextField(
            value = name, onValueChange = { name = it }, label = { Text("Nombre") },
            singleLine = true, modifier = Modifier.fillMaxWidth()
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.weight(1f)) {
                OutlinedButton(onClick = { operationsOpen = true }) { Text(operation.label + "  ▾") }
                DropdownMenu(expanded = operationsOpen, onDismissRequest = { operationsOpen = false }) {
                    BimOpeningOperation.values()
                        .filter {
                            if (door) it != BimOpeningOperation.TILT_TURN
                            else it != BimOpeningOperation.SLIDING_POCKET
                        }
                        .forEach { item ->
                            DropdownMenuItem(
                                text = { Text(item.label) },
                                onClick = { operationsOpen = false; operation = item }
                            )
                        }
                }
            }
            listOf(1, 2).forEach { count ->
                FilterChip(
                    selected = leaves == count, onClick = { leaves = count },
                    label = { Text(if (count == 1) "1 hoja" else "2 hojas") }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            field(0, if (door) "Ancho de hoja" else "Ancho", Modifier.weight(1f))
            field(1, if (door) "Alto de hoja" else "Alto", Modifier.weight(1f))
            if (!door) field(2, "Alféizar", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            field(3, "Ancho marco", Modifier.weight(1f))
            field(4, "Fondo marco", Modifier.weight(1f))
            field(5, "Retranqueo", Modifier.weight(1f))
        }
        Text("Fondo vacío: el cerco ocupa todo el muro.", style = MaterialTheme.typography.labelSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            field(6, "Grosor hoja", Modifier.weight(1f))
            if (!door) {
                field(7, "Perfil hoja", Modifier.weight(1f))
                field(8, "Vidrio", Modifier.weight(1f))
            }
        }
        Button(
            onClick = {
                val numbers = values.map { it.trim().replace(',', '.').toDoubleOrNull() }
                val required = listOf(0, 1, 2, 3, 5, 6, 7, 8)
                if (required.any { numbers[it] == null } || (values[4].isNotBlank() && numbers[4] == null)) {
                    viewModel.showMessage("Revisa las medidas del tipo.")
                } else {
                    viewModel.saveOpeningStyle(
                        style.copy(
                            name = name, operation = operation, leaves = leaves,
                            widthMm = numbers[0]!!, heightMm = numbers[1]!!, sillMm = numbers[2]!!,
                            frameWidthMm = numbers[3]!!, frameDepthMm = numbers[4], setbackMm = numbers[5]!!,
                            leafThicknessMm = numbers[6]!!, sashWidthMm = numbers[7]!!,
                            glassThicknessMm = numbers[8]!!
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar tipo") }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { viewModel.newOpeningStyle(style) }, modifier = Modifier.weight(1f)
            ) { Text("Duplicar") }
            OutlinedButton(
                onClick = { viewModel.deleteOpeningStyle(style.id) }, modifier = Modifier.weight(1f)
            ) { Text("Borrar tipo", color = MaterialTheme.colorScheme.error) }
        }
    }
}
