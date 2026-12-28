package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.setStructure
import com.personal.laserplan.bim.presentation.showElement
import com.personal.laserplan.bim.presentation.showIssue
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimColumnSchedule
import com.personal.laserplan.geometry.bim.BimSiteReview
import com.personal.laserplan.geometry.bim.BimStructureData
import java.util.Locale

/** Cuadro de pilares; tocar una línea lleva al pilar de arranque. */
@Composable
internal fun BimColumnScheduleDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val rows = remember(state.document.revision) { BimColumnSchedule.rows(state.document) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cuadro de pilares") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (rows.isEmpty()) Text("Aún no hay pilares.")
                rows.forEach { row ->
                    TextButton(
                        onClick = { viewModel.showElement(row.first.levelId, row.first.id); onClose() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(Modifier.fillMaxWidth()) {
                            Text(row.names, style = MaterialTheme.typography.titleSmall)
                            Text(
                                row.section + " · " + row.fromLevel + " → " + row.toLevel + " · " + row.footing,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

/** Avisos constructivos; tocar uno lleva a lo que hay que cambiar. */
@Composable
internal fun BimReviewDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val issues = remember(state.document.revision) { BimSiteReview.issues(state.document) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Revisión de obra (" + issues.size + ")") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (issues.isEmpty()) Text("No hay avisos en lo que se comprueba.")
                issues.forEach { issue ->
                    TextButton(onClick = { viewModel.showIssue(issue); onClose() }, Modifier.fillMaxWidth()) {
                        Text(issue.message, Modifier.fillMaxWidth())
                    }
                }
                Text(
                    "Comprueba peto y barandilla, umbral de azotea, apoyo de pilares y vigas, y capas. " +
                        "No sustituye al proyecto.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

/** Datos para el futuro cálculo, por planta. */
@Composable
internal fun BimStructureDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val level = state.document.level(state.activeLevelId) ?: return
    val data = level.structure ?: BimStructureData()
    var concrete by remember(level.id) { mutableStateOf(data.concreteFck) }
    var steel by remember(level.id) { mutableStateOf(data.steelFyk) }
    var exposure by remember(level.id) { mutableStateOf(data.exposure) }
    var cover by remember(level.id) { mutableStateOf(data.coverMm?.let { millimeters(it) }.orEmpty()) }
    var load by remember(level.id) { mutableStateOf(data.liveLoadKnM2?.toString().orEmpty()) }
    var soil by remember(level.id) { mutableStateOf(data.soilPressureKpa?.let { millimeters(it) }.orEmpty()) }
    fun number(text: String) = if (text.isBlank()) null else text.trim().replace(',', '.').toDouble()
    val result = runCatching {
        BimStructureData(concrete, steel, number(cover), exposure, number(load), number(soil))
    }
    @Composable
    fun <T> choice(title: String, options: List<Pair<String, T>>, selected: T?, onPick: (T?) -> Unit) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.horizontalScroll(rememberScrollState())) {
            options.forEach { (label, value) ->
                FilterChip(
                    selected = selected == value, onClick = { onPick(if (selected == value) null else value) },
                    label = { Text(label) }, modifier = Modifier.padding(end = 4.dp)
                )
            }
        }
    }
    @Composable
    fun input(value: String, label: String, onChange: (String) -> Unit) = OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Datos de cálculo de «" + level.name + "»") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Solo se guardan; todavía no se calcula nada.", style = MaterialTheme.typography.bodySmall)
                choice("Hormigón", BimStructureData.CONCRETE.map { "HA-$it" to it }, concrete) { concrete = it }
                concrete?.let {
                    Text(
                        "Módulo de elasticidad orientativo: " +
                            String.format(Locale.ROOT, "%.0f", BimStructureData.ecmMpa(it)) + " MPa",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                choice("Acero", BimStructureData.STEEL.map { "B${it}S" to it }, steel) { steel = it }
                choice("Exposición (junto al mar: XS1)", BimStructureData.EXPOSURES.map { it to it }, exposure) {
                    exposure = it
                }
                input(cover, "Recubrimiento mm") { cover = it }
                Text("Sobrecarga de uso (DB SE-AE)", style = MaterialTheme.typography.titleSmall)
                Row(Modifier.horizontalScroll(rememberScrollState())) {
                    BimStructureData.LIVE_LOADS.forEach { (label, value) ->
                        TextButton(onClick = { load = value.toString() }) { Text(label) }
                    }
                }
                input(load, "Sobrecarga kN/m²") { load = it }
                input(soil, "Tensión admisible del terreno kPa") { soil = it }
                state.document.slabTypes().forEach { type ->
                    BimStructureData.selfWeightKnM2(state.document, type)?.let {
                        Text(
                            type.name + ": peso propio " + String.format(Locale.ROOT, "%.2f", it) + " kN/m²",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Row {
                TextButton(
                    enabled = result.isSuccess,
                    onClick = { viewModel.setStructure(result.getOrThrow(), true); onClose() }
                ) { Text("A todas las plantas") }
                TextButton(
                    enabled = result.isSuccess,
                    onClick = { viewModel.setStructure(result.getOrThrow(), false); onClose() }
                ) { Text("Guardar") }
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}
