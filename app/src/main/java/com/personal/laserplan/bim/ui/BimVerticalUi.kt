package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPlanSheet
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSectionLine
import com.personal.laserplan.geometry.bim.BimViewContent
import com.personal.laserplan.geometry.bim.BimViewKind
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun FullScreen(onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { content() }
    }
}

/** Sección o alzado a pantalla completa: se mueve y amplía con los dedos. */
@Composable
internal fun BimVerticalViewDialog(viewModel: BimEditorViewModel, viewId: String, onClose: () -> Unit) {
    val state = viewModel.state
    val set = viewModel.sheets
    val view = set.view(viewId) ?: return
    var editing by remember { mutableStateOf(false) }
    var content by remember { mutableStateOf<BimViewContent?>(null) }
    LaunchedEffect(view, state.document.revision) {
        content = withContext(Dispatchers.Default) {
            viewModel.contentOf(state.document, state.cutHeightMm, view, set.ownedIds)
        }
    }
    var zoom by remember { mutableStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    FullScreen(onClose) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("← Volver") }
                Text(view.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (view.kind == BimViewKind.SECTION) TextButton(onClick = { editing = true }) { Text("Línea") }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BimPlanSettings.SCALES.forEach { scale ->
                    FilterChip(
                        selected = view.scale == scale,
                        onClick = { viewModel.updateSheets(viewModel.sheets.withView(view.copy(scale = scale))) },
                        label = { Text("1:$scale") }
                    )
                }
            }
            val drawn = content
            if (drawn == null) Text("Dibujando…")
            drawn?.warnings?.forEach { Text(it, style = MaterialTheme.typography.labelMedium) }
            Canvas(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.White)
                    .testTag("vertical-canvas")
                    .pointerInput(Unit) {
                        detectTransformGestures { centroid, drag, factor, _ ->
                            val next = (zoom * factor).coerceIn(0.5f, 20f)
                            val centre = Offset(size.width / 2f, size.height / 2f)
                            // El punto entre los dedos se queda en su sitio.
                            pan = centroid - centre - (centroid - centre - pan) * (next / zoom) + drag
                            zoom = next
                        }
                    }
            ) {
                if (drawn == null || size.width <= 0f || size.height <= 0f) return@Canvas
                val unit = (min(size.width / drawn.widthMm, size.height / drawn.heightMm) * zoom).toFloat()
                val page = BimPlanSheet(
                    drawn.widthMm, drawn.heightMm,
                    BimPoint2(0.0, 0.0) to BimPoint2(drawn.widthMm, drawn.heightMm),
                    drawn.items, emptyList(), true, emptyList()
                )
                drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    canvas.save()
                    canvas.translate(
                        (size.width - drawn.widthMm.toFloat() * unit) / 2f + pan.x,
                        (size.height - drawn.heightMm.toFloat() * unit) / 2f + pan.y
                    )
                    BimSheetRenderer.draw(canvas, page, unit, 1f)
                    canvas.restore()
                }
            }
        }
    }
    if (editing) {
        BimSectionLineDialog(state.document, state.activeLevelId, view.section, { editing = false }) { line ->
            editing = false
            viewModel.updateSheets(viewModel.sheets.withView(view.copy(section = line)))
        }
    }
}

/** Traza la línea de una sección sobre los muros de una planta. */
@Composable
internal fun BimSectionLineDialog(
    document: BimDocument,
    levelId: BimLevelId,
    initial: BimSectionLine?,
    onClose: () -> Unit,
    onSave: (BimSectionLine) -> Unit
) {
    val walls = remember(document, levelId) {
        document.walls().filter { it.levelId == levelId }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position
            val b = document.node(wall.endNodeId)?.position
            if (a == null || b == null) null else Triple(a, b, wall.thicknessMm)
        }
    }
    var from by remember { mutableStateOf(initial?.from) }
    var to by remember { mutableStateOf(initial?.to) }
    var flipped by remember { mutableStateOf(initial?.flipped ?: false) }
    var depth by remember { mutableStateOf((initial?.depthMm ?: 8000.0).toFloat() / 1000f) }
    val line = from?.let { a ->
        to?.let { b -> if (a.distanceTo(b) < 100.0) null else BimSectionLine(a, b, depth * 1000.0, flipped) }
    }
    FullScreen(onClose) {
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onClose) { Text("Cancelar") }
                Text("Sección", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                Button(onClick = { line?.let(onSave) }, enabled = line != null) { Text("Guardar") }
            }
            Text("Arrastra el dedo sobre la planta para trazar el corte.")
            if (walls.isEmpty()) Text("Esta planta no tiene muros.")
            val points = walls.flatMap { listOf(it.first, it.second) }
                .ifEmpty { listOf(BimPoint2(0.0, 0.0), BimPoint2(10000.0, 10000.0)) }
            val minX = points.minOf { it.xMm } - 2000.0
            val maxX = points.maxOf { it.xMm } + 2000.0
            val minY = points.minOf { it.yMm } - 2000.0
            val maxY = points.maxOf { it.yMm } + 2000.0
            fun scale(width: Float, height: Float) = min(width / (maxX - minX), height / (maxY - minY))
            fun screen(p: BimPoint2, width: Float, height: Float): Offset {
                val s = scale(width, height)
                return Offset(
                    (width / 2 + (p.xMm - (minX + maxX) / 2) * s).toFloat(),
                    (height / 2 - (p.yMm - (minY + maxY) / 2) * s).toFloat()
                )
            }
            fun model(o: Offset, width: Float, height: Float): BimPoint2 {
                val s = scale(width, height)
                // A décimas de metro, para que la línea quede limpia.
                fun round(value: Double) = (value / 100.0).roundToInt() * 100.0
                return BimPoint2(
                    round((minX + maxX) / 2 + (o.x - width / 2) / s),
                    round((minY + maxY) / 2 - (o.y - height / 2) / s)
                )
            }
            Canvas(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.White)
                    .testTag("section-line-canvas")
                    .pointerInput(walls) {
                        detectDragGestures(
                            onDragStart = {
                                from = model(it, size.width.toFloat(), size.height.toFloat())
                                to = from
                            }
                        ) { change, _ ->
                            change.consume()
                            val a = from ?: return@detectDragGestures
                            val b = model(change.position, size.width.toFloat(), size.height.toFloat())
                            val dx = abs(b.xMm - a.xMm)
                            val dy = abs(b.yMm - a.yMm)
                            // Casi horizontal o casi vertical se endereza.
                            to = when {
                                dy < dx * 0.14 -> BimPoint2(b.xMm, a.yMm)
                                dx < dy * 0.14 -> BimPoint2(a.xMm, b.yMm)
                                else -> b
                            }
                        }
                    }
            ) {
                walls.forEach { (a, b, thickness) ->
                    drawLine(
                        Color(0xFF666666), screen(a, size.width, size.height), screen(b, size.width, size.height),
                        (thickness * scale(size.width, size.height)).toFloat().coerceAtLeast(2f)
                    )
                }
                line?.let { section ->
                    val look = section.look()
                    fun far(p: BimPoint2) = BimPoint2(
                        p.xMm + look.xMm * section.depthMm, p.yMm + look.yMm * section.depthMm
                    )
                    val a = screen(section.from, size.width, size.height)
                    val b = screen(section.to, size.width, size.height)
                    val c = screen(far(section.from), size.width, size.height)
                    val d = screen(far(section.to), size.width, size.height)
                    val blue = Color(0xFF1570EF)
                    drawLine(blue, a, b, 6f)
                    listOf(a to c, b to d, c to d).forEach { (p, q) -> drawLine(blue, p, q, 2f) }
                    // Flecha desde el centro hacia donde se mira.
                    val middle = (a + b) / 2f
                    val toward = (c + d) / 2f - middle
                    val unit = toward / toward.getDistance()
                    val tip = middle + unit * 60f
                    val side = Offset(-unit.y, unit.x) * 14f
                    drawLine(blue, middle, tip, 6f)
                    drawLine(blue, tip, tip - unit * 22f + side, 6f)
                    drawLine(blue, tip, tip - unit * 22f - side, 6f)
                }
            }
            TextButton(onClick = { flipped = !flipped }, enabled = line != null) { Text("Mirar al otro lado") }
            Text("Se ve hasta " + String.format(java.util.Locale.US, "%.1f", depth).replace('.', ',') + " m")
            Slider(value = depth, onValueChange = { depth = it }, valueRange = 0.5f..40f)
        }
    }
}
