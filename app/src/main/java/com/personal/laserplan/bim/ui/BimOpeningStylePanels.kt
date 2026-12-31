package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimLibraryKind
import com.personal.laserplan.bim.presentation.openingsSharingStyle
import com.personal.laserplan.bim.presentation.saveOpeningStyleForSelection
import com.personal.laserplan.bim.presentation.chooseOpeningStyle
import com.personal.laserplan.bim.presentation.deleteOpeningStyle
import com.personal.laserplan.bim.presentation.editOpeningStyle
import com.personal.laserplan.bim.presentation.newOpeningStyle
import com.personal.laserplan.bim.presentation.saveOpeningStyle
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
import com.personal.laserplan.geometry.bim.BimFrameMaterial
import com.personal.laserplan.geometry.bim.BimGlazing
import com.personal.laserplan.geometry.bim.BimOpeningPhysics
import com.personal.laserplan.geometry.bim.BimOpeningCatalog
import com.personal.laserplan.geometry.bim.BimOpeningOperation
import com.personal.laserplan.geometry.bim.BimOpeningStyle
import com.personal.laserplan.geometry.bim.BimOpeningStyleId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimShutter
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
    var picking by remember { mutableStateOf(false) }
    val library = LocalBimLibrary.current
    if (picking && library != null) {
        BimLibraryPicker(
            library, viewModel,
            accepts = { source, item ->
                item.kind == BimLibraryKind.OPENING &&
                    source.openingStyle(BimOpeningStyleId(item.id))?.category == category
            },
            onAdded = { viewModel.chooseOpeningStyle(category, BimOpeningStyleId(it)) },
            onDismiss = { picking = false }
        )
    }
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
            if (library != null) {
                DropdownMenuItem(
                    text = { Text("Desde la biblioteca…") }, onClick = { open = false; picking = true }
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
    var frame by remember(style) { mutableStateOf(style.frameMaterial) }
    var glazing by remember(style) { mutableStateOf(style.glazing) }
    var declared by remember(style) { mutableStateOf(text(style.declaredUValue)) }
    var acoustic by remember(style) { mutableStateOf(text(style.acousticRaDba)) }
    var fire by remember(style) { mutableStateOf(style.fireResistance ?: "") }
    var scoped by remember(style) { mutableStateOf<BimOpeningStyle?>(null) }
    var louvred by remember(style) { mutableStateOf(style.louvred) }
    var shutterLeaves by remember(style) { mutableStateOf(style.shutter?.leaves ?: 0) }
    var shutterOpen by remember(style) { mutableStateOf(style.shutter?.open ?: true) }
    var shutterWidth by remember(style) { mutableStateOf(text(style.shutter?.leafWidthMm)) }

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
        if (!door) {
            Choice("Marco", frame?.label, BimFrameMaterial.values().map { it.label }) {
                frame = it?.let { index -> BimFrameMaterial.values()[index] }
            }
            Choice("Vidrio", glazing?.label, BimGlazing.values().map { it.label }) {
                glazing = it?.let { index -> BimGlazing.values()[index] }
            }
        }
        FilterChip(
            selected = louvred, onClick = { louvred = !louvred },
            label = { Text(if (door) "Hoja de lamas" else "Paño de lamas") },
            modifier = Modifier.testTag("style-louvred")
        )
        Text("Contraventana", style = MaterialTheme.typography.titleSmall)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0 to "Sin", 1 to "1 hoja", 2 to "2 hojas").forEach { (count, label) ->
                FilterChip(
                    selected = shutterLeaves == count, onClick = { shutterLeaves = count },
                    label = { Text(label) }, modifier = Modifier.testTag("style-shutter-$count")
                )
            }
        }
        if (shutterLeaves > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(selected = shutterOpen, onClick = { shutterOpen = true }, label = { Text("Abierta") })
                FilterChip(selected = !shutterOpen, onClick = { shutterOpen = false }, label = { Text("Cerrada") })
            }
            OutlinedTextField(
                value = shutterWidth, onValueChange = { shutterWidth = it },
                label = { Text("Ancho de cada hoja (vacío: el del hueco)") }, singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth()
            )
            if (shutterLeaves == 1) {
                Text("El lado lo cambia la bisagra de cada hueco.", style = MaterialTheme.typography.labelSmall)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedTextField(
                value = declared, onValueChange = { declared = it }, label = { Text("U fabricante") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = acoustic, onValueChange = { acoustic = it }, label = { Text("RA dBA") },
                singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = fire, onValueChange = { fire = it }, label = { Text("Fuego EI") },
                singleLine = true, modifier = Modifier.weight(1f)
            )
        }
        BimOpeningPhysics.analyze(style.copy(frameMaterial = frame, glazing = glazing))?.let {
            Text(
                "U calculada: " + two(it.uValue) + " W/m²K · vidrio " + two(it.glassAreaM2) +
                    " m² · marco " + two(it.frameAreaM2) + " m²",
                style = MaterialTheme.typography.bodySmall
            )
        }
        Button(
            onClick = {
                fun optional(value: String) = value.trim().replace(',', '.').let {
                    if (it.isEmpty()) null else it.toDoubleOrNull() ?: Double.NaN
                }
                val numbers = values.map { it.trim().replace(',', '.').toDoubleOrNull() }
                val required = listOf(0, 1, 2, 3, 5, 6, 7, 8)
                if (required.any { numbers[it] == null } || (values[4].isNotBlank() && numbers[4] == null)) {
                    viewModel.showMessage("Revisa las medidas del tipo.")
                } else {
                    val edited = style.copy(
                        name = name, operation = operation, leaves = leaves,
                        widthMm = numbers[0]!!, heightMm = numbers[1]!!, sillMm = numbers[2]!!,
                        frameWidthMm = numbers[3]!!, frameDepthMm = numbers[4], setbackMm = numbers[5]!!,
                        leafThicknessMm = numbers[6]!!, sashWidthMm = numbers[7]!!,
                        glassThicknessMm = numbers[8]!!,
                        frameMaterial = frame, glazing = glazing,
                        declaredUValue = optional(declared), acousticRaDba = optional(acoustic),
                        fireResistance = fire.trim().ifEmpty { null },
                        louvred = louvred,
                        shutter = if (shutterLeaves == 0) null
                            else BimShutter(shutterLeaves, shutterOpen, optional(shutterWidth))
                    )
                    if (edited != style && viewModel.openingsSharingStyle(style.id) > 0) scoped = edited
                    else viewModel.saveOpeningStyle(edited)
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Guardar tipo") }
        scoped?.let { edited ->
            BimTypeScopeDialog(
                viewModel.openingsSharingStyle(style.id), "huecos",
                onAll = { scoped = null; viewModel.saveOpeningStyle(edited) },
                onOne = { scoped = null; viewModel.saveOpeningStyleForSelection(edited) },
                onDismiss = { scoped = null }
            )
        }
        BimSaveToLibraryButton(viewModel.state.document, BimLibraryKind.OPENING, style.id.value)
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

private fun two(value: Double) = String.format(Locale.US, "%.2f", value)

/** Desplegable con la opción «Sin definir»; devuelve el índice elegido. */
@Composable
private fun Choice(title: String, current: String?, options: List<String>, onChoose: (Int?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(title + ": " + (current ?: "sin definir") + "  ▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text("Sin definir") }, onClick = { open = false; onChoose(null) })
            options.forEachIndexed { index, option ->
                DropdownMenuItem(text = { Text(option) }, onClick = { open = false; onChoose(index) })
            }
        }
    }
}

/** U, RA y fuego del tipo, con la zona climática del proyecto. */
@Composable
internal fun BimOpeningSummary(
    document: BimDocument,
    style: BimOpeningStyle?,
    zone: String?,
    onZone: (String?) -> Unit
) {
    if (style == null) return
    val u = BimOpeningPhysics.uValue(style)
    val parts = listOfNotNull(
        u?.let { "U " + two(it) + " W/m²K" + if (style.declaredUValue != null) " (fabricante)" else "" }
            ?: "U sin datos",
        style.acousticRaDba?.let { "RA " + text(it) + " dBA" },
        style.fireResistance
    )
    Column {
        Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall)
        Choice("Zona climática", zone, BimOpeningPhysics.openingLimits.keys.toList()) { index ->
            onZone(index?.let { BimOpeningPhysics.openingLimits.keys.toList()[it] })
        }
    }
}
