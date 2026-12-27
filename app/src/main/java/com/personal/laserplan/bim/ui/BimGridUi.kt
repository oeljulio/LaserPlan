package com.personal.laserplan.bim.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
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
        val a = screen(line.start)
        val b = screen(line.end)
        drawLine(AXIS_INK, a, b, 1.dp.toPx(), pathEffect = dashes)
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

/** Separaciones entre ejes, origen y giro; al guardar se rehace la rejilla entera. */
@Composable
internal fun BimGridDialog(state: BimEditorUiState, viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val current = remember(state.document.id) { BimGridCommands.spec(state.document) }
    fun list(values: List<Double>?) = values.orEmpty().joinToString(" ") { millimeters(it) }
    // Sin ejes previos arrancan en la esquina inferior izquierda de lo dibujado.
    val corner = remember(state.document.id) {
        val nodes = state.document.nodes().map { it.position }
        BimPoint2(nodes.minOfOrNull { it.xMm } ?: 0.0, nodes.minOfOrNull { it.yMm } ?: 0.0)
    }
    var numbered by remember { mutableStateOf(list(current?.numbered)) }
    var lettered by remember { mutableStateOf(list(current?.lettered)) }
    var x by remember { mutableStateOf(millimeters(Math.round((current?.origin ?: corner).xMm).toDouble())) }
    var y by remember { mutableStateOf(millimeters(Math.round((current?.origin ?: corner).yMm).toDouble())) }
    var angle by remember { mutableStateOf(millimeters(Math.round((current?.angleDeg ?: 0.0) * 100) / 100.0)) }
    var error by remember { mutableStateOf("") }

    fun spacings(text: String): List<Double>? = text.split(' ', ';', '+').filter { it.isNotBlank() }
        .map { it.replace(',', '.').toDoubleOrNull() }.let { values ->
            if (values.any { it == null }) null else values.filterNotNull()
        }

    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("Ejes de replanteo") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    "Escribe las distancias entre ejes en mm, separadas por espacios.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    numbered, { numbered = it }, label = { Text("Entre ejes 1, 2, 3…") },
                    placeholder = { Text("4000 3500") }, modifier = Modifier.testTag("grid-numbered")
                )
                OutlinedTextField(
                    lettered, { lettered = it }, label = { Text("Entre ejes A, B, C…") },
                    placeholder = { Text("5000") }, modifier = Modifier.testTag("grid-lettered")
                )
                OutlinedTextField(x, { x = it }, label = { Text("Cruce 1-A: X mm") }, singleLine = true)
                OutlinedTextField(y, { y = it }, label = { Text("Cruce 1-A: Y mm") }, singleLine = true)
                OutlinedTextField(angle, { angle = it }, label = { Text("Giro °") }, singleLine = true)
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
                if (current != null) {
                    TextButton(onClick = { viewModel.setGrid(null); onClose() }) { Text("Borrar ejes") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val across = spacings(numbered)
                val up = spacings(lettered)
                val values = listOf(x, y, angle).map { it.trim().replace(',', '.').toDoubleOrNull() }
                if (across == null || up == null || values.any { it == null } || (across + up).isEmpty() ||
                    (across + up).any { it < 100.0 }
                ) {
                    error = "Revisa los números: cada distancia debe ser de 100 mm o más."
                } else {
                    viewModel.setGrid(BimGridSpec(across, up, BimPoint2(values[0]!!, values[1]!!), values[2]!!))
                    onClose()
                }
            }) { Text("Guardar") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancelar") } }
    )
}
