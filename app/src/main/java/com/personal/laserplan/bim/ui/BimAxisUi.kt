package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.addAxis
import com.personal.laserplan.bim.presentation.closeAxes
import com.personal.laserplan.bim.presentation.moveAxis
import com.personal.laserplan.bim.presentation.removeAxis
import com.personal.laserplan.bim.presentation.updateAxis
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimGridLine
import com.personal.laserplan.geometry.bim.BimPoint2
import kotlin.math.abs
import kotlin.math.hypot

private const val AXIS_GRAB_DP = 24
private const val AXIS_STEP_MM = 50.0

/** Distancia con signo de [point] al eje, medida en su dirección de movimiento. */
private fun offsetFrom(line: BimGridLine, point: BimPoint2): Double {
    val (nx, ny) = BimGridCommands.normal(line)
    return (point.xMm - line.start.xMm) * nx + (point.yMm - line.start.yMm) * ny
}

/** El eje cuyo trazo o globo está bajo [at]; nulo si no hay ninguno cerca. */
internal fun axisAt(state: BimEditorUiState, at: Offset, width: Double, height: Double, tolerance: Float): BimGridLine? {
    fun screen(p: BimPoint2) = state.viewport.modelToScreen(p, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    fun gap(line: BimGridLine): Float {
        val a = screen(line.start)
        val b = screen(line.end)
        val dx = b.x - a.x
        val dy = b.y - a.y
        val square = dx * dx + dy * dy
        val t = if (square == 0f) 0f else (((at.x - a.x) * dx + (at.y - a.y) * dy) / square).coerceIn(0f, 1f)
        return hypot(at.x - a.x - dx * t, at.y - a.y - dy * t)
    }
    return BimGridCommands.lines(state.document).map { it to gap(it) }
        .filter { it.second <= tolerance }.minByOrNull { it.second }?.first
}

/** El eje cuyo globo está bajo [at]. */
internal fun axisBubbleAt(
    state: BimEditorUiState, at: Offset, width: Double, height: Double, tolerance: Float
): BimGridLine? = BimGridCommands.lines(state.document).firstOrNull { line ->
    listOf(line.start, line.end).any {
        val p = state.viewport.modelToScreen(it, width, height)
        hypot(at.x - p.xPx.toFloat(), at.y - p.yPx.toFloat()) <= tolerance
    }
}

/** Tocar elige un eje, arrastrarlo lo mueve y, al añadir, el toque sitúa el nuevo. */
internal fun Modifier.bimAxis(viewModel: BimEditorViewModel, state: State<BimEditorUiState>): Modifier =
    pointerInput(viewModel) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val current = state.value
            val edit = current.axis ?: return@awaitEachGesture
            val width = size.width.toDouble()
            val height = size.height.toDouble()
            fun model(at: Offset) = current.viewport.screenToModel(at.x.toDouble(), at.y.toDouble(), width, height)
            val reference = BimGridCommands.lines(current.document).firstOrNull { it.id == edit.selected }
            val hit = if (edit.adding) null
            else axisAt(current, down.position, width, height, AXIS_GRAB_DP.dp.toPx())
            var dragging = false
            var cancelled = false
            var delta = 0.0
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) {
                    cancelled = true
                    break
                }
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    dragging = true
                }
                if (dragging && hit != null) {
                    change.consume()
                    val raw = offsetFrom(hit, model(change.position)) - offsetFrom(hit, model(down.position))
                    delta = Math.round(raw / AXIS_STEP_MM) * AXIS_STEP_MM
                    viewModel.updateAxis(edit.copy(selected = hit.id, delta = delta))
                }
                if (!change.pressed) break
            }
            when {
                cancelled -> if (dragging) viewModel.updateAxis(edit.copy(delta = null))
                dragging && hit != null -> viewModel.moveAxis(delta)
                !dragging && edit.adding && reference != null -> viewModel.addAxis(
                    Math.round(offsetFrom(reference, model(down.position)) / AXIS_STEP_MM) * AXIS_STEP_MM
                )
                !dragging && hit != null -> viewModel.updateAxis(edit.copy(selected = hit.id, delta = null))
            }
        }
    }

/** Botones del modo de ejes. */
@Composable
internal fun BimAxisBar(state: BimEditorUiState, viewModel: BimEditorViewModel, onTable: () -> Unit) {
    val edit = state.axis ?: return
    val lines = BimGridCommands.lines(state.document)
    val selected = lines.firstOrNull { it.id == edit.selected }
    var asking by remember(edit.selected) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            when {
                selected == null -> "Toca un eje para elegirlo."
                edit.adding -> "Toca donde va el eje nuevo, paralelo al " + selected.label + "."
                edit.delta != null -> "Eje " + selected.label + ": " + millimeters(edit.delta) + " mm"
                else -> "Eje " + selected.label + ": arrástralo o usa los botones."
            },
            style = MaterialTheme.typography.bodyMedium
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = edit.withElements,
                onCheckedChange = { viewModel.updateAxis(edit.copy(withElements = it)) },
                modifier = Modifier.testTag("axis-with-elements")
            )
            Text("  Mover también muros y pilares", style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { viewModel.updateAxis(edit.copy(adding = !edit.adding)) },
                enabled = selected != null, modifier = Modifier.heightIn(min = 48.dp)
            ) { Text(if (edit.adding) "No añadir" else "+ Eje") }
            OutlinedButton(
                onClick = { asking = true }, enabled = selected != null, modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Mover mm") }
            OutlinedButton(
                onClick = viewModel::removeAxis, enabled = selected != null, modifier = Modifier.heightIn(min = 48.dp)
            ) { Text("Borrar") }
            TextButton(onClick = onTable) { Text("Tabla") }
        }
        Button(onClick = viewModel::closeAxes, modifier = Modifier.heightIn(min = 48.dp)) { Text("Terminar") }
    }
    if (asking && selected != null) {
        var text by remember { mutableStateOf("") }
        val value = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { abs(it) >= 1.0 }
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text("Mover el eje " + selected.label) },
            text = {
                OutlinedTextField(
                    text, { text = it }, label = { Text("mm (negativo: al otro lado)") }, singleLine = true,
                    supportingText = { Text("Positivo: a la derecha en los números, arriba en las letras.") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text)
                )
            },
            confirmButton = {
                TextButton(enabled = value != null, onClick = { asking = false; viewModel.moveAxis(value!!) }) {
                    Text("Mover")
                }
            },
            dismissButton = { TextButton(onClick = { asking = false }) { Text("Cancelar") } }
        )
    }
}
