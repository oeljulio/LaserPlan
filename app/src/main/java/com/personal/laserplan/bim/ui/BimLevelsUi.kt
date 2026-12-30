package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Arrangement
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.addLevel
import com.personal.laserplan.bim.presentation.deleteLevel
import com.personal.laserplan.bim.presentation.setSite
import com.personal.laserplan.bim.presentation.setTitleBlock
import com.personal.laserplan.bim.presentation.setWallBase
import com.personal.laserplan.bim.presentation.updateLevel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimFloors
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimLevelCommands
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallRuns

private fun meters(mm: Double) = BimFloors.label(mm)

private fun length(mm: Double) = BimFloors.label(mm).drop(1) + " m"

/** Cota escrita en metros, con coma o punto y signo opcional. */
private fun typed(text: String): Double? =
    text.trim().replace(',', '.').replace('−', '-').removePrefix("±").toDoubleOrNull()?.takeIf(Double::isFinite)

/**
 * Cuadro de niveles de obra, de arriba abajo, con la edición de la planta elegida
 * y la altitud real del 0,00.
 */
@Composable
internal fun BimLevelDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    var editing by remember(state.activeLevelId) { mutableStateOf(state.activeLevelId) }
    val level = state.document.level(editing) ?: return
    val shown = meters(level.elevationMm)
    var name by remember(level.id) { mutableStateOf(level.name) }
    var elevation by remember(level.id) { mutableStateOf(shown) }
    val savedAltitude = state.document.site.zeroAltitudeM ?: state.titleBlock.zeroAltitudeM
    var altitude by remember { mutableStateOf(savedAltitude?.toString()?.replace('.', ',').orEmpty()) }
    var deleting by remember(level.id) { mutableStateOf(false) }
    // Sin tocar el texto se conserva la cota exacta, aunque se muestre redondeada.
    val value = if (elevation == shown) level.elevationMm else typed(elevation)?.let { it * 1000.0 }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (deleting) "Borrar " + level.name else "Niveles") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (deleting) {
                    Text(
                        "Se borran sus muros, huecos, recintos, forjados, elementos (" +
                            BimLevelCommands.contentCount(state.document, level.id) + " en total) y anotaciones. " +
                            "Puedes deshacerlo mientras no cierres la app."
                    )
                    return@Column
                }
                BimLevelTable(state.document, editing) { editing = it.id }
                OutlinedTextField(name, { name = it }, label = { Text("Nombre") }, singleLine = true)
                OutlinedTextField(
                    elevation, { elevation = it }, label = { Text("Piso terminado (m)") }, singleLine = true,
                    modifier = Modifier.testTag("level-elevation")
                )
                if (value != null && value != level.elevationMm) {
                    Text(
                        changeSummary(state.document, level, name.ifBlank { level.name }, value),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row {
                    TextButton(onClick = { viewModel.addLevel(false); onClose() }) { Text("+ Arriba") }
                    TextButton(onClick = { viewModel.addLevelBelow(); onClose() }) { Text("+ Abajo") }
                    TextButton(onClick = { viewModel.addLevel(true); onClose() }) { Text("Duplicar") }
                }
                if (state.document.levels().size > 1 && level.id == state.activeLevelId) {
                    TextButton(onClick = { deleting = true }) { Text("Borrar planta") }
                }
                OutlinedTextField(
                    altitude,
                    { altitude = it },
                    label = { Text("Altitud del 0,00 (m s.n.m.)") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = deleting || (value != null && name.isNotBlank()),
                onClick = {
                    if (deleting) viewModel.deleteLevel()
                    else {
                        viewModel.updateLevel(name, value!!, level.id)
                        val metres = typed(altitude)
                        if (metres != savedAltitude && (metres == null || metres in -500.0..9000.0)) {
                            val site = viewModel.state.document.site
                            viewModel.setSite(site.copy(zeroAltitudeM = metres), "Niveles guardados.")
                            // Borrada aquí, no debe volver a salir de la copia antigua del cajetín.
                            if (metres == null) {
                                viewModel.setTitleBlock(viewModel.state.titleBlock.copy(zeroAltitudeM = null))
                            }
                        }
                    }
                    onClose()
                }
            ) { Text(if (deleting) "Borrar" else "Guardar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}

@Composable
private fun BimLevelTable(document: BimDocument, editing: BimLevelId, onPick: (BimLevel) -> Unit) {
    val rows = remember(document) { BimFloors.table(document) }
    rows.forEach { row ->
        val picked = row.levelId == editing
        val structure = row.structureMm.joinToString(" / ", transform = ::meters)
        val detail = listOfNotNull(
            "Estructura " + structure + if (row.bare && row.levelId != null) " (sin acabados)" else "",
            row.storeyMm?.let { "Entre plantas " + length(it) },
            row.clearMm?.let { "Libre " + length(it) }
        ).joinToString(" · ")
        val content: @Composable () -> Unit = {
            Column(Modifier.fillMaxWidth()) {
                Text(
                    (if (row.levelId == null) "" else if (picked) "● " else "○ ") +
                        row.name + "  " + meters(row.finishedMm),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(detail, style = MaterialTheme.typography.bodySmall)
            }
        }
        val level = row.levelId?.let(document::level)
        if (level == null) content() else TextButton(onClick = { onPick(level) }) { content() }
    }
}

/** Qué cambia al mover la cota de [level], antes de guardarlo. */
private fun changeSummary(document: BimDocument, level: BimLevel, name: String, elevationMm: Double): String = try {
    val after = com.personal.laserplan.geometry.bim.BimCommandProcessor
        .execute(document, BimLevelCommands.update(document, level.id, name, elevationMm)).document
    val walls = document.walls().count { after.wall(it.id)?.heightMm != it.heightMm }
    val others = document.elements().count { after.element(it.id) != it }
    "Lo de esta planta se mueve " + meters(elevationMm - level.elevationMm) + " m. Cambian de altura " +
        walls + " tramos de muro y " + others + " pilares o escaleras."
} catch (error: Exception) {
    error.message ?: "Esa cota no se puede poner."
}

/** De dónde arranca el muro entero; también para todos los de su tipo. */
@Composable
internal fun BimWallBaseChoice(document: BimDocument, wall: BimWall, viewModel: BimEditorViewModel) {
    val run = remember(document, wall.id) { BimWallRuns.of(document, wall.id).wallIds }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("Forjado" to true, "Piso terminado" to false).forEach { (label, onStructure) ->
            FilterChip(
                selected = wall.onStructure == onStructure,
                onClick = { viewModel.setWallBase(run, onStructure) },
                label = { Text(label) }
            )
        }
    }
    val same = remember(document, wall.id) {
        document.walls().filter { it.typeId == wall.typeId && it.onStructure != wall.onStructure }.map { it.id }
    }
    if (same.isNotEmpty()) {
        TextButton(onClick = { viewModel.setWallBase(same, wall.onStructure) }) {
            Text("Poner igual todos los de este tipo")
        }
    }
    Text("Puertas y ventanas se miden desde el piso terminado.", style = MaterialTheme.typography.bodySmall)
}
