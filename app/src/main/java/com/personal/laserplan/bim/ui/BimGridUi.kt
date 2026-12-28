package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.setGrid
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimGridCommands
import com.personal.laserplan.geometry.bim.BimGridSpec
import com.personal.laserplan.geometry.bim.BimPoint2

private val AXIS_INK = Color(0xFFB42318)

/** Ejes con sus globos y la separación entre ejes consecutivos. */
internal fun DrawScope.drawGrid(state: BimEditorUiState, measurer: TextMeasurer) {
    val lines = BimGridCommands.lines(state.document)
    if (lines.isEmpty()) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    fun label(text: String, at: Offset, style: TextStyle) {
        val layout = measurer.measure(text, style)
        // Fuera del lienzo no se mide el texto restante.
        val topLeft = Offset(at.x - layout.size.width / 2f, at.y - layout.size.height / 2f)
        if (topLeft.x >= 0f && topLeft.y >= 0f && topLeft.x < size.width && topLeft.y < size.height) {
            drawText(layout, topLeft = topLeft)
        }
    }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(24f, 6f, 4f, 6f))
    val radius = 11.dp.toPx()
    lines.forEach { line ->
        val edit = state.axis
        val chosen = edit != null && edit.selected == line.id
        val delta = if (chosen) edit?.delta ?: 0.0 else 0.0
        val (nx, ny) = BimGridCommands.normal(line)
        fun moved(p: BimPoint2) = screen(BimPoint2(p.xMm + nx * delta, p.yMm + ny * delta))
        val a = moved(line.start)
        val b = moved(line.end)
        drawLine(AXIS_INK, a, b, if (chosen) 3.dp.toPx() else 1.dp.toPx(), pathEffect = dashes)
        listOf(a, b).forEach { end ->
            drawCircle(Color.White, radius, end)
            drawCircle(AXIS_INK, radius, end, style = Stroke(1.dp.toPx()))
            label(line.label, end, TextStyle(color = AXIS_INK, fontSize = 12.sp))
        }
    }
    // Cotas entre ejes, junto a los globos de arranque.
    lines.groupBy { it.label.toIntOrNull() != null }.values.forEach { family ->
        family.sortedWith(compareBy({ it.label.length }, { it.label })).let { sorted ->
            if (family.first().label.toIntOrNull() != null) family.sortedBy { it.label.toInt() } else sorted
        }.zipWithNext().forEach { (one, two) ->
            val dx = two.start.xMm - one.start.xMm
            val dy = two.start.yMm - one.start.yMm
            val middle = BimPoint2((one.start.xMm + two.start.xMm) / 2.0, (one.start.yMm + two.start.yMm) / 2.0)
            label(
                Math.round(kotlin.math.hypot(dx, dy)).toString(), screen(middle),
                TextStyle(color = AXIS_INK, fontSize = 11.sp, background = Color.White)
            )
        }
    }
}

/** Nombre del eje [index] de una familia: 1, 2, 3… o A, B, C… */
private fun axisName(index: Int, lettered: Boolean): String =
    if (!lettered) (index + 1).toString()
    else if (index < 26) ('A' + index).toString() else ('A' + index / 26 - 1).toString() + ('A' + index % 26)

private fun distance(text: String): Double? =
    text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 100.0 }

/** Dibujo de cómo quedarán los ejes, a escala, mientras se escriben las distancias. */
@Composable
private fun GridPreview(across: List<Double>, up: List<Double>) {
    val measurer = rememberTextMeasurer()
    val ink = MaterialTheme.colorScheme.onSurface
    val style = TextStyle(color = AXIS_INK, fontSize = 11.sp)
    Canvas(Modifier.fillMaxWidth().height(180.dp).testTag("grid-preview")) {
        val us = across.runningFold(0.0) { sum, step -> sum + step }
        val vs = up.runningFold(0.0) { sum, step -> sum + step }
        val margin = 28.dp.toPx()
        val scale = minOf(
            (size.width - 2 * margin) / maxOf(us.last(), 1.0), (size.height - 2 * margin) / maxOf(vs.last(), 1.0)
        )
        val left = (size.width - us.last() * scale).toFloat() / 2f
        val bottom = size.height - (size.height - vs.last() * scale).toFloat() / 2f
        val right = left + (us.last() * scale).toFloat()
        val top = bottom - (vs.last() * scale).toFloat()
        fun label(text: String, x: Float, y: Float, look: TextStyle = style) {
            val layout = measurer.measure(text, look)
            val at = Offset(x - layout.size.width / 2f, y - layout.size.height / 2f)
            if (at.x >= 0f && at.y >= 0f && at.x < size.width && at.y < size.height) drawText(layout, topLeft = at)
        }
        val out = 14.dp.toPx()
        us.forEachIndexed { i, u ->
            val x = left + (u * scale).toFloat()
            drawLine(AXIS_INK, Offset(x, top - out / 2), Offset(x, bottom + out / 2), 1.dp.toPx())
            label(axisName(i, false), x, bottom + out + 2.dp.toPx())
        }
        vs.forEachIndexed { i, v ->
            val y = bottom - (v * scale).toFloat()
            drawLine(AXIS_INK, Offset(left - out / 2, y), Offset(right + out / 2, y), 1.dp.toPx())
            label(axisName(i, true), left - out - 2.dp.toPx(), y)
        }
        val measure = TextStyle(color = ink, fontSize = 10.sp)
        across.forEachIndexed { i, step ->
            label(millimeters(step), left + ((us[i] + step / 2) * scale).toFloat(), top - out, measure)
        }
        up.forEachIndexed { i, step ->
            label(millimeters(step), right + margin * 0.8f, bottom - ((vs[i] + step / 2) * scale).toFloat(), measure)
        }
    }
}

/** Una familia de ejes: una fila por cada distancia, con añadir y quitar. */
@Composable
private fun AxisFamily(title: String, help: String, lettered: Boolean, gaps: MutableList<String>) {
    Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 12.dp))
    Text(help, style = MaterialTheme.typography.bodySmall)
    gaps.forEachIndexed { i, text ->
        val name = "Del eje ${axisName(i, lettered)} al ${axisName(i + 1, lettered)}"
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                text, { gaps[i] = it }, label = { Text(name) }, suffix = { Text("mm") }, singleLine = true,
                isError = distance(text) == null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.weight(1f).testTag((if (lettered) "grid-lettered-" else "grid-numbered-") + i)
            )
            if (gaps.size > 1) TextButton(onClick = { gaps.removeAt(i) }) { Text("Quitar") }
        }
    }
    TextButton(onClick = { gaps.add(gaps.lastOrNull() ?: "4000") }) {
        Text("+ Añadir eje ${axisName(gaps.size + 1, lettered)}")
    }
}

/** Asistente de ejes: dibujo en vivo y una distancia por tramo; al guardar se rehace la rejilla. */
@Composable
internal fun BimGridDialog(
    state: BimEditorUiState,
    viewModel: BimEditorViewModel,
    onSaved: () -> Unit,
    onClose: () -> Unit
) {
    val current = remember(state.document.id) { BimGridCommands.spec(state.document) }
    // Sin ejes previos arrancan en la esquina inferior izquierda de lo dibujado.
    val corner = remember(state.document.id) {
        val nodes = state.document.nodes().map { it.position }
        BimPoint2(nodes.minOfOrNull { it.xMm } ?: 0.0, nodes.minOfOrNull { it.yMm } ?: 0.0)
    }
    val across = remember { (current?.numbered?.map { millimeters(it) } ?: listOf("4000")).toMutableStateList() }
    val up = remember { (current?.lettered?.map { millimeters(it) } ?: listOf("4000")).toMutableStateList() }
    var x by remember { mutableStateOf(millimeters(Math.round((current?.origin ?: corner).xMm).toDouble())) }
    var y by remember { mutableStateOf(millimeters(Math.round((current?.origin ?: corner).yMm).toDouble())) }
    var angle by remember { mutableStateOf(millimeters(Math.round((current?.angleDeg ?: 0.0) * 100) / 100.0)) }
    var more by remember { mutableStateOf(false) }

    val widths = across.mapNotNull(::distance)
    val depths = up.mapNotNull(::distance)
    val placement = listOf(x, y, angle).map { it.trim().replace(',', '.').toDoubleOrNull() }
    val valid = widths.size == across.size && depths.size == up.size && placement.none { it == null }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(if (current == null) "Crear los ejes de la obra" else "Cambiar los ejes") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Los ejes son las líneas de replanteo donde van muros y pilares. " +
                        "Escribe la distancia entre uno y el siguiente.",
                    style = MaterialTheme.typography.bodySmall
                )
                GridPreview(widths, depths)
                Text(
                    "Total: ${millimeters(widths.sum())} de ancho × ${millimeters(depths.sum())} de fondo (mm)",
                    style = MaterialTheme.typography.labelMedium
                )
                AxisFamily("A lo ancho", "Líneas verticales 1, 2, 3… de izquierda a derecha.", false, across)
                AxisFamily("A fondo", "Líneas horizontales A, B, C… de abajo arriba.", true, up)
                TextButton(onClick = { more = !more }) { Text(if (more) "Menos opciones" else "Posición y giro") }
                if (more) {
                    OutlinedTextField(x, { x = it }, label = { Text("Cruce 1-A: X mm") }, singleLine = true)
                    OutlinedTextField(y, { y = it }, label = { Text("Cruce 1-A: Y mm") }, singleLine = true)
                    OutlinedTextField(angle, { angle = it }, label = { Text("Giro °") }, singleLine = true)
                }
                if (current != null) {
                    TextButton(onClick = { viewModel.setGrid(null); onClose() }) { Text("Borrar ejes") }
                }
                if (!valid) {
                    Text("Cada distancia debe ser de 100 mm o más.", color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = {
                    viewModel.setGrid(
                        BimGridSpec(widths, depths, BimPoint2(placement[0]!!, placement[1]!!), placement[2]!!)
                    )
                    onSaved()
                    onClose()
                }
            ) { Text(if (current == null) "Crear ejes" else "Guardar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}
