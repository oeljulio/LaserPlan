package com.personal.laserplan.bim.ui

import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimOpeningPlacement
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.bim.presentation.previewOpeningOn
import com.personal.laserplan.bim.presentation.placeOpening
import com.personal.laserplan.bim.presentation.moveOpeningTo
import com.personal.laserplan.bim.presentation.BimEditorTool
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.max
import com.personal.laserplan.geometry.bim.BimWallRuns
import com.personal.laserplan.geometry.bim.BimScene
import com.personal.laserplan.geometry.bim.BimSceneBuilder
import com.personal.laserplan.geometry.bim.BimElevationBuilder
import com.personal.laserplan.bim.presentation.showAll
import com.personal.laserplan.bim.presentation.closeVertical
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Path
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.gestures.detectTapGestures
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
/** Margen de un toque que no cae justo sobre un elemento. */
private const val FINGER_PX = 24.0
private val SECTION_INK = Color(0xFF7A2E0E)

@Composable
private fun FullScreen(onClose: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) { content() }
    }
}

/**
 * Alzado o sección en la pantalla principal. Un toque elige el elemento; dos dedos amplían
 * y mueven. [bottomPx] es lo que tapa la ficha al encuadrar y [fitRequest] vuelve a encuadrar.
 */
@Composable
internal fun BimVerticalPane(
    viewModel: BimEditorViewModel, viewId: String, fitRequest: Int, bottomPx: Int,
    onPick: (String?) -> Unit, onSheet: (String) -> Unit, modifier: Modifier = Modifier
) {
    val state = viewModel.state
    val set = viewModel.sheets
    val view = set.view(viewId) ?: return
    var editing by remember { mutableStateOf(false) }
    var drawn by remember(viewId) { mutableStateOf<Pair<BimViewContent, BimScene>?>(null) }
    LaunchedEffect(view, state.document.revision) {
        drawn = withContext(Dispatchers.Default) {
            viewModel.contentOf(state.document, state.generalCutHeightMm, view, set.ownedIds) to
                BimSceneBuilder.build(state.document)
        }
    }
    val selected = selectedInView(state)
    var outline by remember(viewId) { mutableStateOf<List<List<BimPoint2>>>(emptyList()) }
    LaunchedEffect(selected, drawn) {
        val scene = drawn?.second
        outline = if (scene == null) emptyList() else withContext(Dispatchers.Default) {
            BimElevationBuilder.outline(scene, view, selected, view.hidden(state.document))
        }
    }
    var size by remember { mutableStateOf(IntSize.Zero) }
    // Píxeles por mm de modelo y punto del dibujo en el centro: al editar no salta el encuadre.
    var camera by remember(viewId, fitRequest) { mutableStateOf<Pair<Double, BimPoint2>?>(null) }
    val content = drawn?.first
    if (camera == null && content != null && size.width > 0 && size.height > 0) {
        val height = max(size.height - bottomPx, size.height / 2)
        val unit = min(size.width / content.widthMm, height / content.heightMm)
        val below = (size.height - height) / 2.0 / unit
        camera = unit / view.scale to BimPoint2(
            content.origin.xMm + content.widthMm * view.scale / 2,
            content.origin.yMm - (content.heightMm / 2 + below) * view.scale
        )
    }
    // Hueco que se está arrastrando: cómo quedaría y cuánto se ha movido el dedo.
    var moving by remember(viewId) { mutableStateOf<BimOpening?>(null) }
    var shift by remember(viewId) { mutableStateOf(Offset.Zero) }
    /** Punto del dibujo, en mm, que hay bajo el punto de pantalla. */
    fun drawingAt(at: Offset): BimPoint2? = camera?.let { (scale, centre) ->
        BimPoint2(centre.xMm + (at.x - size.width / 2.0) / scale, centre.yMm - (at.y - size.height / 2.0) / scale)
    }
    val grab by rememberUpdatedState { at: Offset ->
        val opening = viewModel.state.selectedOpeningId
        val point = drawingAt(at)
        val scale = camera?.first
        val points = outline.flatten()
        if (opening == null || point == null || scale == null || points.isEmpty() ||
            viewModel.state.activeTool != BimEditorTool.SELECT
        ) null
        else opening.takeIf {
            val margin = FINGER_PX / scale
            point.xMm in points.minOf { p -> p.xMm } - margin..points.maxOf { p -> p.xMm } + margin &&
                point.yMm in points.minOf { p -> p.yMm } - margin..points.maxOf { p -> p.yMm } + margin
        }
    }
    val drag by rememberUpdatedState { opening: BimOpeningId, by: Offset ->
        val scale = camera?.first
        val scene = drawn?.second
        if (scale != null && scene != null) {
            shift = by
            moving = BimElevationBuilder.dragged(
                viewModel.state.document, scene, view, opening,
                by.x / scale, -by.y / scale, view.hidden(viewModel.state.document)
            )
        }
    }
    val tap by rememberUpdatedState { at: Offset ->
        val current = camera
        val scene = drawn?.second
        if (current != null && scene != null) {
            val (scale, centre) = current
            val s = centre.xMm + (at.x - size.width / 2.0) / scale
            val z = centre.yMm - (at.y - size.height / 2.0) / scale
            val hidden = view.hidden(state.document)
            if (viewModel.state.activeTool == BimEditorTool.OPENING) {
                val wall = BimElevationBuilder.pick(scene, view, s, z, hidden)
                    ?.let { id -> viewModel.state.document.walls().firstOrNull { it.id.value == id }?.id }
                val point = wall?.let {
                    BimElevationBuilder.onWall(viewModel.state.document, scene, view, it, s, hidden)
                }
                if (wall == null || point == null) {
                    viewModel.showMessage("Toca un muro que se vea de frente.")
                } else {
                    viewModel.previewOpeningOn(wall, point)
                    viewModel.placeOpening()
                }
                return@rememberUpdatedState
            }
            // Con el dedo no se atina a lo estrecho: si no hay nada justo ahí, se busca alrededor.
            val near = listOf(0.0 to 0.0) + (1..8).map {
                val angle = Math.PI * it / 4.0
                FINGER_PX * cos(angle) to FINGER_PX * sin(angle)
            }
            onPick(
                near.firstNotNullOfOrNull { (dx, dy) ->
                    BimElevationBuilder.pick(scene, view, s + dx / scale, z + dy / scale, hidden)
                }
            )
        }
    }
    val accent = MaterialTheme.colorScheme.primary
    Box(modifier.fillMaxSize().background(Color.White)) {
        Canvas(
            Modifier.fillMaxSize().clipToBounds()
                .testTag("vertical-canvas")
                .onSizeChanged { size = it }
                .pointerInput(viewId) { detectTapGestures { tap(it) } }
                .pointerInput(viewId) {
                    detectTransformGestures { centroid, drag, factor, _ ->
                        val (scale, centre) = camera ?: return@detectTransformGestures
                        val next = (scale * factor).coerceIn(0.005, 5.0)
                        val dx = centroid.x - this.size.width / 2.0
                        val dy = centroid.y - this.size.height / 2.0
                        // El punto entre los dedos se queda en su sitio.
                        camera = next to BimPoint2(
                            centre.xMm + dx / scale - (dx + drag.x) / next,
                            centre.yMm - dy / scale + (dy + drag.y) / next
                        )
                    }
                }
                // El último recibe antes el gesto: sobre el hueco elegido se mueve el hueco, no la vista.
                .pointerInput(viewId) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val opening = grab(down.position) ?: return@awaitEachGesture
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent()
                            // Un segundo dedo deja el hueco donde estaba.
                            if (event.changes.count { it.pressed } > 1) {
                                moving = null
                                return@awaitEachGesture
                            }
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val by = change.position - down.position
                            if (!dragging && by.getDistance() > viewConfiguration.touchSlop) dragging = true
                            if (dragging) {
                                change.consume()
                                drag(opening, by)
                            }
                            if (!change.pressed) break
                        }
                        moving?.let { viewModel.moveOpeningTo(it) }
                        moving = null
                    }
                }
        ) {
            val (scale, centre) = camera ?: return@Canvas
            val shown = content ?: return@Canvas
            val unit = (scale * view.scale).toFloat()
            val page = BimPlanSheet(
                shown.widthMm, shown.heightMm,
                BimPoint2(0.0, 0.0) to BimPoint2(shown.widthMm, shown.heightMm),
                shown.items, emptyList(), true, emptyList()
            )
            fun screen(p: BimPoint2) = Offset(
                (this.size.width / 2f + (p.xMm - centre.xMm) * scale).toFloat(),
                (this.size.height / 2f - (p.yMm - centre.yMm) * scale).toFloat()
            )
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                val corner = screen(shown.origin)
                canvas.save()
                canvas.translate(corner.x, corner.y)
                BimSheetRenderer.draw(canvas, page, unit, 1f)
                canvas.restore()
            }
            outline.forEach { ring ->
                val path = Path()
                ring.forEachIndexed { index, point ->
                    val at = screen(point) + if (moving != null) shift else Offset.Zero
                    if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
                }
                path.close()
                drawPath(path, accent.copy(alpha = 0.18f))
                drawPath(path, accent, style = Stroke(width = 2.dp.toPx()))
            }
        }
        Column(Modifier.align(Alignment.TopStart).padding(6.dp)) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically
            ) {
                viewModel.vertical?.sheetId?.let { sheet ->
                    TextButton(onClick = { viewModel.closeVertical(); onSheet(sheet) }) { Text("‹ Lámina") }
                }
                if (view.kind == BimViewKind.SECTION) FilledTonalButton(onClick = { editing = true }) { Text("Línea") }
                BimPlanSettings.SCALES.forEach { scale ->
                    FilterChip(
                        selected = view.scale == scale,
                        onClick = { viewModel.updateSheets(viewModel.sheets.withView(view.copy(scale = scale))) },
                        label = { Text("1:$scale") }
                    )
                }
                if (view.hidesSomething) TextButton(onClick = viewModel::showAll) { Text("Mostrar todo") }
            }
            if (content == null) Text("Dibujando…", color = Color.Black)
            moving?.let { opening ->
                val gaps = BimOpeningPlacement.distances(state.document, opening)
                val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0
                Text(
                    "Alféizar ${sill.roundToInt()} · a los lados ${gaps.first.roundToInt()} y " +
                        "${gaps.second.roundToInt()} mm",
                    color = Color.Black, style = MaterialTheme.typography.titleSmall
                )
            }
            content?.warnings?.forEach {
                Text(it, color = Color.Black, style = MaterialTheme.typography.labelMedium)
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

/** Identidades que se resaltan; un muro son todos sus tramos. */
private fun selectedInView(state: BimEditorUiState): Set<String> {
    val wall = state.selectedWallId?.takeIf { state.document.wall(it) != null }
    if (wall != null) return BimWallRuns.of(state.document, wall).wallIds.map { it.value }.toSet()
    return setOfNotNull(
        state.selectedOpeningId?.value ?: state.selectedElementId?.value
            ?: state.selectedSlabId?.value ?: state.selectedFoundation
    )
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
