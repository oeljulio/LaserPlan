package com.personal.laserplan.bim.ui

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
            drawPath(path, Color(0xFF8A6D3B), style = Stroke(1.dp.toPx(), pathEffect = dashes))
        }
    }
}

/** Medidas de la cimentación de la planta más baja. */
@Composable
internal fun BimFoundationDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val level = state.document.levels().minByOrNull { it.elevationMm } ?: return
    val start = level.foundation ?: BimFoundation()
    val labels = listOf(
        "Zapata: lado mm", "Zapata: canto mm", "Riostra: ancho mm", "Riostra: canto mm",
        "Solera mm", "Encachado de grava mm"
    )
    var texts by remember(level.id) {
        mutableStateOf(listOf(
            start.footingSideMm, start.footingDepthMm, start.beamWidthMm, start.beamHeightMm,
            start.slabMm, start.gravelMm
        ).map { millimeters(it) })
    }
    val result = runCatching {
        val v = texts.map { it.trim().replace(',', '.').toDouble() }
        BimFoundation(v[0], v[1], v[2], v[3], v[4], v[5])
    }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Cimentación de «" + level.name + "»") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Zapata bajo cada pilar, riostras, encachado y solera. Son medidas de partida: " +
                        "las definitivas salen del estudio del terreno y del cálculo. " +
                        "La solera aparece cuando muros o riostras cierran una zona.",
                    style = MaterialTheme.typography.bodySmall
                )
                labels.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = texts[index],
                        onValueChange = { new -> texts = texts.toMutableList().also { it[index] = new } },
                        label = { Text(label) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                    )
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
                onClick = { viewModel.setFoundation(result.getOrThrow()); onClose() }
            ) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}
