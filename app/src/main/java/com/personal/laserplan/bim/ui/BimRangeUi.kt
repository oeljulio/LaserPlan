package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.laserplan.bim.presentation.BimRangeTarget
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimRangeHeights
import com.personal.laserplan.geometry.bim.BimRangeKind
import com.personal.laserplan.geometry.bim.BimSceneBuilder
import com.personal.laserplan.geometry.bim.BimViewRange
import com.personal.laserplan.geometry.bim.BimViewRanges
import java.util.Locale
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Silueta de una pieza vista de lado. */
internal data class BimSideBox(val left: Double, val right: Double, val bottom: Double, val top: Double)

/** Lo que el rango necesita saber del modelo: la altura de cada elemento y su silueta. */
internal class BimRangeInfo(val extents: Map<String, Pair<Double, Double>>, val boxes: List<BimSideBox>)

/** Se calcula fuera de la pantalla y solo cuando hace falta. */
@Composable
internal fun rememberRangeInfo(document: BimDocument, needed: Boolean): BimRangeInfo? {
    val info by produceState<BimRangeInfo?>(null, document, needed) {
        if (needed) value = withContext(Dispatchers.Default) {
            runCatching {
                val scene = BimSceneBuilder.build(document)
                BimRangeInfo(
                    BimViewRanges.extents(scene),
                    scene.meshes.filter { it.triangles.isNotEmpty() }.map { mesh ->
                        BimSideBox(
                            mesh.triangles.minOf { it.xMm }, mesh.triangles.maxOf { it.xMm },
                            mesh.triangles.minOf { it.zMm }, mesh.triangles.maxOf { it.zMm }
                        )
                    }
                )
            }.getOrNull()
        }
    }
    return info
}

private enum class BimRangeLine(val title: String, val color: Color) {
    TOP("Desde", Color(0xFF1456B8)), CUT("Corte", Color(0xFFB54708)), BOTTOM("Hasta", Color(0xFF067647))
}

private fun metres(mm: Double) = String.format(Locale("es"), "%.2f", mm / 1000.0)

/** Paso al que se redondea lo que se arrastra con el dedo. */
private const val STEP_MM = 10.0
/** Corte más bajo de una planta normal. */
private const val MIN_PLAN_CUT_MM = 100.0

/** Las tres alturas que enseña el panel, sin que se crucen. */
private fun shownHeights(kind: BimRangeKind, automatic: BimRangeHeights, range: BimViewRange): BimRangeHeights {
    if (kind != BimRangeKind.ROOFS) return BimViewRanges.resolved(automatic, range)
    // En cubiertas no se corta: solo cuentan «Desde» y «Hasta».
    val bottom = range.bottomMm ?: automatic.bottomMm
    val top = maxOf(range.topMm ?: automatic.topMm, bottom)
    return BimRangeHeights(top, top, bottom)
}

/**
 * El edificio visto de lado con las tres alturas, que se arrastran con el dedo. El plano se
 * actualiza al soltar.
 */
@Composable
internal fun BimRangePanel(
    title: String,
    target: BimRangeTarget,
    automatic: BimRangeHeights,
    /** Cota del nivel desde el que se mide y niveles del edificio con su nombre. */
    floorMm: Double,
    levels: List<Pair<String, Double>>,
    boxes: List<BimSideBox>,
    onChange: (BimViewRange) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val opening = remember(target.key) { target.range }
    // Mientras se arrastra, la línea se mueve aquí; el plano cambia al soltar.
    var dragged by remember(target.range) { mutableStateOf(target.range) }
    var chosen by remember(target.key) { mutableStateOf<BimRangeLine?>(null) }
    val lines = if (target.kind == BimRangeKind.ROOFS) listOf(BimRangeLine.TOP, BimRangeLine.BOTTOM)
    else BimRangeLine.values().toList()
    val heights = shownHeights(target.kind, automatic, dragged)
    fun value(line: BimRangeLine, of: BimRangeHeights) = when (line) {
        BimRangeLine.TOP -> of.topMm
        BimRangeLine.CUT -> of.cutMm
        BimRangeLine.BOTTOM -> of.bottomMm
    }
    /** Cambia una línea sin dejar que pase por encima o por debajo de las demás. */
    fun moved(line: BimRangeLine, mm: Double): BimViewRange {
        val now = shownHeights(target.kind, automatic, dragged)
        val floorCut = if (target.kind == BimRangeKind.PLAN) MIN_PLAN_CUT_MM else -Double.MAX_VALUE
        return when (line) {
            BimRangeLine.TOP -> dragged.copy(
                topMm = maxOf(mm, if (target.kind == BimRangeKind.ROOFS) now.bottomMm else now.cutMm)
            )
            BimRangeLine.CUT -> dragged.copy(
                cutMm = maxOf(mm, now.bottomMm, floorCut).coerceAtMost(now.topMm)
            )
            BimRangeLine.BOTTOM -> dragged.copy(
                bottomMm = minOf(mm, if (target.kind == BimRangeKind.ROOFS) now.topMm else now.cutMm)
            )
        }
    }
    // El encuadre vertical no cambia mientras se arrastra.
    val low = minOf(automatic.bottomMm, boxes.minOfOrNull { it.bottom - floorMm } ?: 0.0) - 500.0
    val high = maxOf(automatic.topMm, boxes.maxOfOrNull { it.top - floorMm } ?: 3000.0) + 500.0
    val left = boxes.minOfOrNull { it.left } ?: 0.0
    val right = maxOf(boxes.maxOfOrNull { it.right } ?: 1000.0, left + 1000.0)
    val measurer = rememberTextMeasurer()
    val move = rememberUpdatedState(::moved)
    val latest = rememberUpdatedState(heights)
    val commit = rememberUpdatedState(onChange)
    val latestDragged = rememberUpdatedState(dragged)
    Surface(modifier.testTag("range-panel"), shadowElevation = 8.dp, shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Canvas(
                Modifier.fillMaxWidth().height(190.dp).testTag("range-drawing")
                    .pointerInput(target.key, low, high) {
                        detectTapGestures { at ->
                            chosen = lines.minByOrNull {
                                abs((high - value(it, latest.value)) / (high - low) * size.height - at.y)
                            }
                        }
                    }
                    .pointerInput(target.key, low, high) {
                        var line: BimRangeLine? = null
                        var mm = 0.0
                        detectDragGestures(
                            onDragStart = { at ->
                                line = lines.minByOrNull {
                                    abs((high - value(it, latest.value)) / (high - low) * size.height - at.y)
                                }
                                mm = line?.let { value(it, latest.value) } ?: 0.0
                                chosen = line
                            },
                            onDragEnd = { if (line != null) commit.value(latestDragged.value) }
                        ) { change, amount ->
                            change.consume()
                            mm -= amount.y / size.height * (high - low)
                            line?.let { dragged = move.value(it, Math.round(mm / STEP_MM) * STEP_MM) }
                        }
                    }
            ) {
                fun y(mm: Double) = ((high - mm) / (high - low) * size.height).toFloat()
                val start = 56.dp.toPx()
                val span = size.width - start - 8.dp.toPx()
                fun x(mm: Double) = start + ((mm - left) / (right - left) * span).toFloat()
                drawRect(
                    Color(0x141456B8), Offset(start, y(heights.topMm)),
                    Size(span, maxOf(0f, y(heights.bottomMm) - y(heights.topMm)))
                )
                boxes.forEach {
                    drawRect(
                        Color(0x33475467), Offset(x(it.left), y(it.top - floorMm)),
                        Size(maxOf(1f, x(it.right) - x(it.left)), maxOf(1f, y(it.bottom - floorMm) - y(it.top - floorMm)))
                    )
                }
                levels.forEach { (name, elevation) ->
                    val at = y(elevation - floorMm)
                    drawLine(Color(0xFF98A2B3), Offset(start, at), Offset(size.width, at), 1f)
                    drawText(
                        measurer, name.take(10), Offset(0f, (at - 12.sp.toPx()).coerceAtLeast(0f)),
                        TextStyle(color = Color(0xFF667085), fontSize = 10.sp)
                    )
                }
                lines.forEach { line ->
                    val at = y(value(line, heights))
                    drawLine(
                        line.color, Offset(start, at), Offset(size.width, at),
                        if (line == chosen) 4.dp.toPx() else 2.dp.toPx(),
                        pathEffect = if (line == BimRangeLine.CUT) null
                        else PathEffect.dashPathEffect(floatArrayOf(14f, 8f))
                    )
                    drawCircle(line.color, 7.dp.toPx(), Offset(size.width - (12 + 22 * line.ordinal).dp.toPx(), at))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                lines.forEach { line ->
                    FilterChip(
                        selected = chosen == line, onClick = { chosen = if (chosen == line) null else line },
                        label = { Text(line.title + " " + metres(value(line, heights)), color = line.color) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("range-" + line.name.lowercase())
                    )
                }
            }
            chosen?.let { line ->
                var text by remember(line, target.range) {
                    mutableStateOf(Math.round(value(line, heights)).toString())
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BimNumberField(
                        value = text, onValueChange = { text = it },
                        label = { Text(line.title + " sobre el suelo (mm)") },
                        modifier = Modifier.weight(1f).testTag("cut-height")
                    )
                    TextButton(
                        onClick = {
                            text.trim().replace(',', '.').toDoubleOrNull()?.takeIf(Double::isFinite)
                                ?.let { onChange(moved(line, it)) }
                        },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("range-set")
                    ) { Text("Poner") }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(
                    onClick = { chosen = null; onChange(BimViewRange()) },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("range-reset")
                ) { Text("Restablecer") }
                TextButton(
                    onClick = { onChange(opening); onClose() }, modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Cancelar") }
                TextButton(
                    onClick = onClose, modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("range-done")
                ) { Text("Listo") }
            }
        }
    }
}

/** Texto del aviso de lo que un rango cambiado a mano deja fuera. */
internal fun missingLabel(document: BimDocument, missing: Set<String>): String {
    val walls = document.walls().count { it.id.value in missing }
    val what = if (walls == missing.size) (if (walls == 1) "1 muro" else "$walls muros")
    else if (missing.size == 1) "1 elemento" else "${missing.size} elementos"
    return "$what fuera del rango · Mostrar"
}
