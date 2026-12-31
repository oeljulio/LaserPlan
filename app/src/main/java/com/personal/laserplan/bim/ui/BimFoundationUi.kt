package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.setFoundation
import com.personal.laserplan.geometry.bim.GENERAL_FOOTING
import com.personal.laserplan.geometry.bim.BimFoundationIds
import com.personal.laserplan.geometry.bim.BimFootingType
import com.personal.laserplan.geometry.bim.BimColumn
import androidx.compose.ui.Alignment
import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimFoundation
import com.personal.laserplan.geometry.bim.BimSanitaryFloor
import com.personal.laserplan.geometry.bim.BimSanitaryGeometry
import com.personal.laserplan.geometry.bim.BimVent

/** Medidas de la cimentación de la planta más baja y tipos de zapata. */
@Composable
internal fun BimFoundationDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val level = state.document.levels().minByOrNull { it.elevationMm } ?: return
    val start = level.foundation ?: BimFoundation()
    val column = state.selectedFoundation?.let(BimFoundationIds::column)
        ?.let(state.document::element) as? BimColumn
    val labels = listOf(
        "Zapata Z1: lado mm", "Zapata Z1: canto mm", "Riostra: ancho mm", "Riostra: canto mm",
        "Solera mm", "Encachado de grava mm"
    )
    var texts by remember(level.id) {
        mutableStateOf(listOf(
            start.footingSideMm, start.footingDepthMm, start.beamWidthMm, start.beamHeightMm,
            start.slabMm, start.gravelMm
        ).map { millimeters(it) })
    }
    var types by remember(level.id) {
        mutableStateOf(start.types.map { Triple(it.name, millimeters(it.sideMm), millimeters(it.depthMm)) })
    }
    var footingTop by remember(level.id) { mutableStateOf(start.footingTopMm?.let(::millimeters) ?: "") }
    var automatic by remember(level.id) { mutableStateOf(start.automaticBeams) }
    var blinding by remember(level.id) { mutableStateOf(millimeters(start.blindingMm)) }
    var strips by remember(level.id) { mutableStateOf(start.strips) }
    var suspended by remember(level.id) { mutableStateOf(start.sanitary != null) }
    var chamber by remember(level.id) { mutableStateOf(BimSanitaryText.of(start.sanitary ?: BimSanitaryFloor())) }
    var pads by remember(level.id) { mutableStateOf(start.pads.map(BimPadText::of)) }
    var ties by remember(level.id) { mutableStateOf(start.ties.map(BimTieText::of)) }
    val columns = state.document.elements().filterIsInstance<BimColumn>()
        .filter { it.levelId == level.id }.sortedBy { it.name }
    var chosen by remember(column?.id) { mutableStateOf(column?.footing) }
    fun number(text: String) = text.trim().replace(',', '.').toDouble()
    val result = runCatching {
        val v = texts.map(::number)
        BimFoundation(
            v[0], v[1], v[2], v[3], v[4], v[5],
            types.map { (name, side, depth) -> BimFootingType(name, number(side), number(depth)) },
            footingTopMm = footingTop.takeIf { it.isNotBlank() }?.let(::number),
            automaticBeams = automatic,
            pads = pads.map { it.toPad() },
            ties = ties.map { it.toTie() },
            blindingMm = number(blinding),
            strips = strips,
            sanitary = if (suspended) chamber.toFloor() else null
        )
    }
    @Composable
    fun input(value: String, label: String, onChange: (String) -> Unit) = OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
    )
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cimentación de «" + level.name + "»") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                if (column != null) {
                    Text("Zapata de «" + column.name + "»", style = MaterialTheme.typography.titleSmall)
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        (listOf<String?>(null) + types.map { it.first }).forEach { name ->
                            FilterChip(
                                selected = chosen == name, onClick = { chosen = name },
                                label = { Text(name ?: GENERAL_FOOTING) }
                            )
                        }
                    }
                }
                Text(
                    "Medidas de partida: las definitivas salen del estudio del terreno y del cálculo. " +
                        "La solera aparece cuando muros o riostras cierran una zona.",
                    style = MaterialTheme.typography.bodySmall
                )
                labels.forEachIndexed { index, label ->
                    input(texts[index], label) { new -> texts = texts.toMutableList().also { it[index] = new } }
                }
                FilterChip(
                    selected = suspended, onClick = { suspended = !suspended },
                    label = { Text("Forjado sanitario (cámara ventilada)") }
                )
                if (suspended) {
                    BimSanitaryEditor(chamber) { chamber = it }
                    val saved = result.getOrNull()
                    val notes = remember(saved, state.document) {
                        saved?.let { data ->
                            val preview = level.copy(foundation = data)
                            runCatching { BimSanitaryGeometry.summary(state.document, preview) }.getOrNull()
                        }.orEmpty()
                    }
                    notes.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
                }
                types.forEachIndexed { index, type ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Zapata " + type.first, Modifier.weight(1f))
                        TextButton(onClick = {
                            types = types.filterIndexed { i, _ -> i != index }
                            if (chosen == type.first) chosen = null
                        }) { Text("Quitar") }
                    }
                    input(type.second, type.first + ": lado mm") { new ->
                        types = types.toMutableList().also { it[index] = type.copy(second = new) }
                    }
                    input(type.third, type.first + ": canto mm") { new ->
                        types = types.toMutableList().also { it[index] = type.copy(third = new) }
                    }
                }
                TextButton(onClick = {
                    val name = generateSequence(2) { it + 1 }.map { "Z$it" }
                        .first { candidate -> types.none { it.first == candidate } }
                    types = types + Triple(name, texts[0], texts[1])
                }) { Text("+ Tipo de zapata") }
                input(footingTop, "Cara superior de zapatas bajo la planta mm (vacío: bajo solera)") { footingTop = it }
                FilterChip(
                    selected = automatic, onClick = { automatic = !automatic },
                    label = { Text("Riostras automáticas") }
                )
                input(blinding, "Hormigón de limpieza mm (0 sin él; el CTE pide 100)") { blinding = it }
                strips.forEach { strip ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Zapata corrida " + strip.name + " · " + millimeters(strip.widthMm) + " × " +
                                millimeters(strip.depthMm), Modifier.weight(1f)
                        )
                        TextButton(onClick = { strips = strips - strip }) { Text("Quitar") }
                    }
                }
                BimPadEditor(columns, pads) { pads = it }
                BimTieEditor(columns, ties) { ties = it }
                result.exceptionOrNull()?.takeIf { it !is NumberFormatException }?.message?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                }
                if (level.foundation != null) {
                    TextButton(onClick = { viewModel.setFoundation(null); onClose() }) {
                        Text("Quitar cimentación", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = result.isSuccess,
                onClick = {
                    viewModel.setFoundation(result.getOrThrow(), column?.copy(footing = chosen))
                    onClose()
                }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}

/** Campos de texto del forjado sanitario mientras se editan. */
internal data class BimSanitaryText(val values: List<String>, val angle: Double, val vents: List<BimVent>) {
    /** Medidas escritas; falla si alguna no es un número válido. */
    fun toFloor(): BimSanitaryFloor {
        val v = values.map { it.trim().replace(',', '.').toDouble() }
        return BimSanitaryFloor(v[0], v[1], v[2], v[3], v[4], v[5], v[6], v[7], angle, v[8], vents)
    }

    companion object {
        val LABELS = listOf(
            "Suelo sobre la losa mm", "Losa mm", "Rasillón mm", "Correa mm", "Altura de la cámara mm",
            "Tabique palomero: grueso mm", "Separación entre tabiques mm", "Hueco entre bloques mm",
            "Muro que cierra la cámara mm"
        )

        fun of(floor: BimSanitaryFloor) = BimSanitaryText(
            listOf(
                floor.finishMm, floor.slabMm, floor.boardMm, floor.strapMm, floor.chamberMm, floor.wallMm,
                floor.spacingMm, floor.gapMm, floor.perimeterMm
            ).map { millimeters(it) },
            floor.angleDeg, floor.vents
        )
    }
}

@Composable
private fun BimSanitaryEditor(data: BimSanitaryText, onChange: (BimSanitaryText) -> Unit) {
    Text(
        "La solera baja bajo la cámara. Las rejillas se ponen con el botón «Rejilla».",
        style = MaterialTheme.typography.bodySmall
    )
    Row {
        listOf("Tabiques en X" to 0.0, "Tabiques en Y" to 90.0).forEach { (label, angle) ->
            FilterChip(
                selected = data.angle == angle, onClick = { onChange(data.copy(angle = angle)) },
                label = { Text(label) }
            )
        }
    }
    BimSanitaryText.LABELS.forEachIndexed { index, label ->
        OutlinedTextField(
            value = data.values[index],
            onValueChange = { new -> onChange(data.copy(values = data.values.toMutableList().also { it[index] = new })) },
            label = { Text(label) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
        )
    }
    data.vents.forEach { vent ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Rejilla " + vent.name + " · " + millimeters(vent.sizeMm) + " × " + millimeters(vent.sizeMm),
                Modifier.weight(1f)
            )
            TextButton(onClick = { onChange(data.copy(vents = data.vents - vent)) }) { Text("Quitar") }
        }
    }
}
