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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.personal.laserplan.bim.plan.BimSheetRenderer
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDrawingView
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

/** Escala a la que se genera la planta del cuadro de sección. */
private const val VIEW_SCALE = 100
private val SECTION_INK = Color(0xFF7A2E0E)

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
            viewModel.contentOf(state.document, state.generalCutHeightMm, view, set.ownedIds)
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
        BimSectionLineDialog(viewModel, view.section, { editing = false }) { line ->
            editing = false
            viewModel.updateSheets(viewModel.sheets.withView(view.copy(section = line)))
        }
    }
}

/** Traza la línea de una sección sobre la planta, tal como se imprime. */
@Composable
internal fun BimSectionLineDialog(
    viewModel: BimEditorViewModel,
    initial: BimSectionLine?,
    onClose: () -> Unit,
    onSave: (BimSectionLine) -> Unit
) {
    val state = viewModel.state
    val levelId = state.activeLevelId
    var plan by remember { mutableStateOf<BimViewContent?>(null) }
    LaunchedEffect(state.document.revision, levelId) {
        plan = withContext(Dispatchers.Default) {
            val view = BimDrawingView("section-line", "Planta", BimViewKind.ARCHITECTURE, levelId.value, levelNotes = false)
            viewModel.contentOf(state.document, state.generalCutHeightMm, view, viewModel.sheets.ownedIds)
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
            val drawn = plan
            if (drawn == null) Text("Dibujando…")
            // El plano se ajusta al lienzo; estas dos funciones pasan de pantalla a modelo y al revés.
            fun unit(width: Float, height: Float, content: BimViewContent) =
                min(width / content.widthMm, height / content.heightMm)
            fun screen(p: BimPoint2, width: Float, height: Float, content: BimViewContent): Offset {
                val u = unit(width, height, content)
                return Offset(
                    ((width - content.widthMm * u) / 2 + (p.xMm - content.origin.xMm) / VIEW_SCALE * u).toFloat(),
                    ((height - content.heightMm * u) / 2 + (content.origin.yMm - p.yMm) / VIEW_SCALE * u).toFloat()
                )
            }
            fun model(o: Offset, width: Float, height: Float, content: BimViewContent): BimPoint2 {
                val u = unit(width, height, content)
                // A décimas de metro, para que la línea quede limpia.
                fun round(value: Double) = (value / 100.0).roundToInt() * 100.0
                return BimPoint2(
                    round(content.origin.xMm + (o.x - (width - content.widthMm * u) / 2) / u * VIEW_SCALE),
                    round(content.origin.yMm - (o.y - (height - content.heightMm * u) / 2) / u * VIEW_SCALE)
                )
            }
            Canvas(
                Modifier.weight(1f).fillMaxWidth().clipToBounds().background(Color.White)
                    .testTag("section-line-canvas")
                    .pointerInput(drawn) {
                        val content = drawn ?: return@pointerInput
                        detectDragGestures(
                            onDragStart = {
                                from = model(it, size.width.toFloat(), size.height.toFloat(), content)
                                to = from
                            }
                        ) { change, _ ->
                            change.consume()
                            val a = from ?: return@detectDragGestures
                            val b = model(change.position, size.width.toFloat(), size.height.toFloat(), content)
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
                if (drawn == null || size.width <= 0f || size.height <= 0f) return@Canvas
                val u = unit(size.width, size.height, drawn).toFloat()
                val page = BimPlanSheet(
                    drawn.widthMm, drawn.heightMm,
                    BimPoint2(0.0, 0.0) to BimPoint2(drawn.widthMm, drawn.heightMm),
                    drawn.items + drawn.loose, emptyList(), true, emptyList()
                )
                drawIntoCanvas {
                    val canvas = it.nativeCanvas
                    canvas.save()
                    canvas.translate(
                        (size.width - drawn.widthMm.toFloat() * u) / 2f,
                        (size.height - drawn.heightMm.toFloat() * u) / 2f
                    )
                    BimSheetRenderer.draw(canvas, page, u, 1f)
                    canvas.restore()
                }
                line?.let { section ->
                    val look = section.look()
                    fun far(p: BimPoint2) = BimPoint2(
                        p.xMm + look.xMm * section.depthMm, p.yMm + look.yMm * section.depthMm
                    )
                    val a = screen(section.from, size.width, size.height, drawn)
                    val b = screen(section.to, size.width, size.height, drawn)
                    val c = screen(far(section.from), size.width, size.height, drawn)
                    val d = screen(far(section.to), size.width, size.height, drawn)
                    val blue = Color(0xFF1570EF)
                    drawLine(blue, a, b, 6f)
                    listOf(a to c, b to d, c to d).forEach { (p, q) -> drawLine(blue, p, q, 2f) }
                    // Flecha desde el centro hacia donde se mira.
                    val middle = (a + b) / 2f
                    val toward = (c + d) / 2f - middle
                    val direction = toward / toward.getDistance()
                    val tip = middle + direction * 60f
                    val side = Offset(-direction.y, direction.x) * 14f
                    drawLine(blue, middle, tip, 6f)
                    drawLine(blue, tip, tip - direction * 22f + side, 6f)
                    drawLine(blue, tip, tip - direction * 22f - side, 6f)
                }
            }
            TextButton(onClick = { flipped = !flipped }, enabled = line != null) { Text("Mirar al otro lado") }
            Text("Se ve hasta " + String.format(java.util.Locale.US, "%.1f", depth).replace('.', ',') + " m")
            Slider(value = depth, onValueChange = { depth = it }, valueRange = 0.5f..40f)
        }
    }
}

/** Las líneas de las secciones sobre la planta del editor, con su letra y hacia dónde miran. */
internal fun DrawScope.drawSectionMarks(
    state: BimEditorUiState, views: List<BimDrawingView>, measurer: TextMeasurer
) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    views.filter { it.kind == BimViewKind.SECTION }.forEach { view ->
        val section = view.section ?: return@forEach
        val a = screen(section.from)
        val b = screen(section.to)
        val look = section.look()
        // En pantalla la Y va hacia abajo.
        val direction = Offset(look.xMm.toFloat(), -look.yMm.toFloat())
        val side = Offset(-direction.y, direction.x)
        drawLine(SECTION_INK, a, b, 1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(24f, 8f, 4f, 8f)))
        val letter = measurer.measure(
            view.name.removePrefix("Sección "), TextStyle(color = SECTION_INK, fontSize = 13.sp)
        )
        listOf(a, b).forEach { end ->
            val tip = end + direction * 18.dp.toPx()
            drawLine(SECTION_INK, end, tip, 2.5.dp.toPx())
            val back = tip - direction * 7.dp.toPx()
            drawLine(SECTION_INK, tip, back + side * 5.dp.toPx(), 2.5.dp.toPx())
            drawLine(SECTION_INK, tip, back - side * 5.dp.toPx(), 2.5.dp.toPx())
            val at = tip + direction * 12.dp.toPx() - Offset(letter.size.width / 2f, letter.size.height / 2f)
            if (at.x >= 0f && at.y >= 0f && at.x + letter.size.width < size.width &&
                at.y + letter.size.height < size.height
            ) drawText(letter, topLeft = at)
        }
    }
}
