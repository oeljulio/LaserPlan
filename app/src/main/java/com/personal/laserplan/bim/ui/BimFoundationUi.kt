package com.personal.laserplan.bim.ui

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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimFoundation
import com.personal.laserplan.geometry.bim.BimFoundationPart
import com.personal.laserplan.geometry.bim.BimFoundationSolid

/** Zapatas y riostras en planta, con trazo discontinuo porque quedan bajo la solera. */
internal fun DrawScope.drawFoundation(state: BimEditorUiState, solids: List<BimFoundationSolid>) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
    solids.filter { it.part == BimFoundationPart.FOOTING || it.part == BimFoundationPart.BEAM }.forEach { part ->
        part.rings.forEach { ring ->
            val path = Path()
            ring.forEachIndexed { i, point ->
                val at = state.viewport.modelToScreen(point, width, height)
                if (i == 0) path.moveTo(at.xPx.toFloat(), at.yPx.toFloat())
                else path.lineTo(at.xPx.toFloat(), at.yPx.toFloat())
            }
            path.close()
            val id = part.columnId?.value
            val selected = id != null && state.selectedFoundation?.endsWith("|$id") == true
            drawPath(
                path, if (selected) Color(0xFF1F5FBF) else Color(0xFF8A6D3B),
                style = Stroke((if (selected) 3 else 1).dp.toPx(), pathEffect = dashes)
            )
        }
    }
}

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
    var chosen by remember(column?.id) { mutableStateOf(column?.footing) }
    fun number(text: String) = text.trim().replace(',', '.').toDouble()
    val result = runCatching {
        val v = texts.map(::number)
        BimFoundation(
            v[0], v[1], v[2], v[3], v[4], v[5],
            types.map { (name, side, depth) -> BimFootingType(name, number(side), number(depth)) }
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
