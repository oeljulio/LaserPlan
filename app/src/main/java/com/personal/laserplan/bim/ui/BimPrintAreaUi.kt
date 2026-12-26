package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPrintView
import kotlin.math.atan2

/** Área que el dedo está dibujando o cambiando; [index] -1 es una nueva. */
internal data class BimAreaDraft(val index: Int, val view: BimPrintView)

private const val HANDLE_REACH_DP = 28
private const val TURN_HANDLE_DP = 40

private class AreaScreen(val state: BimEditorUiState, val width: Double, val height: Double) {
    fun screen(point: BimPoint2): Offset = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }

    fun model(point: Offset): BimPoint2 =
        state.viewport.screenToModel(point.x.toDouble(), point.y.toDouble(), width, height)

    /** Tirador de giro, fuera del lado superior del área. */
    fun turnHandle(view: BimPrintView, density: Density): Offset {
        val corners = view.corners().map(::screen)
        val top = (corners[2] + corners[3]) / 2f
        val out = top - (corners[0] + corners[1]) / 2f
        val length = out.getDistance().coerceAtLeast(1f)
        return top + out / length * with(density) { TURN_HANDLE_DP.dp.toPx() }
    }
}

private enum class AreaGrab { TURN, CORNER, MOVE, NEW }

/**
 * Un dedo dibuja un área, la mueve, la estira por una esquina o la gira; dos
 * dedos desplazan y acercan el plano.
 */
internal fun Modifier.bimArea(
    viewModel: BimEditorViewModel,
    state: State<BimEditorUiState>,
    tolerancePx: Double,
    aligning: State<Boolean>,
    onAligned: () -> Unit,
    onDraft: (BimAreaDraft?) -> Unit
): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown()
        val start = state.value
        val map = AreaScreen(start, size.width.toDouble(), size.height.toDouble())
        val views = start.printViews
        val index = start.printViewIndex.takeIf { it in views.indices } ?: -1
        val selected = views.getOrNull(index)?.takeIf { it.zone != null }
        val reach = HANDLE_REACH_DP.dp.toPx()
        fun near(point: Offset) = (point - down.position).getDistance() <= reach
        val corner = selected?.corners()?.indexOfFirst { near(map.screen(it)) } ?: -1
        val grab = when {
            aligning.value -> AreaGrab.NEW
            selected != null && near(map.turnHandle(selected, this)) -> AreaGrab.TURN
            corner >= 0 -> AreaGrab.CORNER
            selected != null && selected.contains(map.model(down.position)) -> AreaGrab.MOVE
            else -> AreaGrab.NEW
        }
        var draft: BimAreaDraft? = null
        var finger = down.position
        var dragged = false
        var navigating = false
        down.consume()
        while (true) {
            val event = awaitPointerEvent()
            val pressed = event.changes.filter { it.pressed }
            if (pressed.size >= 2) {
                navigating = true
                draft = null
                onDraft(null)
                val centroid = event.calculateCentroid()
                val pan = event.calculatePan()
                viewModel.transformViewport(
                    event.calculateZoom().toDouble(), pan.x.toDouble(), pan.y.toDouble(),
                    centroid.x - size.width / 2.0, centroid.y - size.height / 2.0
                )
            } else if (!navigating && pressed.isNotEmpty() && pressed.first().positionChanged()) {
                finger = pressed.first().position
                if ((finger - down.position).getDistance() > viewConfiguration.touchSlop) dragged = true
                if (dragged && !aligning.value) {
                    draft = areaDraft(start, map, grab, corner, index, down.position, finger)
                    onDraft(draft)
                }
            }
            event.changes.forEach { it.consume() }
            if (pressed.isEmpty()) break
        }
        onDraft(null)
        if (navigating) return@awaitEachGesture
        val done = draft
        if (done != null) {
            if (done.index == -1) viewModel.setPrintViews(views + done.view, views.size)
            else viewModel.setPrintViews(views.mapIndexed { i, v -> if (i == done.index) done.view else v }, done.index)
        } else if (!dragged) {
            val point = map.model(finger)
            if (aligning.value && selected != null) {
                val scale = start.viewport.scaleFor(map.width, map.height)
                BimPrintView.wallRotation(start.document, start.activeLevelId, point, tolerancePx / scale)?.let {
                    viewModel.setPrintViews(
                        views.mapIndexed { i, v -> if (i == index) v.rotatedTo(it) else v }, index
                    )
                    onAligned()
                }
            } else if (grab == AreaGrab.NEW) {
                // Tocar otra área la elige; tocar fuera suelta la elegida.
                viewModel.setPrintViews(views, views.indexOfLast { it.contains(point) })
            }
        }
    }
}

private fun PointerInputScope.areaDraft(
    state: BimEditorUiState,
    map: AreaScreen,
    grab: AreaGrab,
    corner: Int,
    index: Int,
    from: Offset,
    to: Offset
): BimAreaDraft? {
    val selected = state.printViews.getOrNull(index)
    return when (grab) {
        AreaGrab.NEW -> {
            // Nace derecha respecto a la pantalla; después se gira.
            val zone = BimPrintView.spanning(map.model(from), map.model(to)) ?: return null
            var number = state.printViews.size + 1
            while (state.printViews.any { it.name == "Área $number" }) number++
            BimAreaDraft(-1, BimPrintView("Área $number", state.planSettings, zone = zone))
        }
        AreaGrab.MOVE -> selected?.let {
            val a = map.model(from)
            val b = map.model(to)
            BimAreaDraft(index, it.moved(b.xMm - a.xMm, b.yMm - a.yMm))
        }
        AreaGrab.CORNER -> selected?.let { BimAreaDraft(index, it.resized(corner, map.model(to))) }
        AreaGrab.TURN -> selected?.let {
            val corners = it.corners()
            val centre = BimPoint2((corners[0].xMm + corners[2].xMm) / 2, (corners[0].yMm + corners[2].yMm) / 2)
            val point = map.model(to)
            val degrees = Math.toDegrees(atan2(point.yMm - centre.yMm, point.xMm - centre.xMm)) - 90.0
            BimAreaDraft(
                index, it.rotatedTo(BimPrintView.snappedRotation(state.document, state.activeLevelId, degrees))
            )
        }
    }
}

/** Áreas de impresión sobre el plano, con su nombre; la elegida muestra sus tiradores. */
@Composable
internal fun BimPrintAreaLayer(state: BimEditorUiState, draft: BimAreaDraft?, size: IntSize) {
    if (size.width <= 0 || size.height <= 0) return
    val map = AreaScreen(state, size.width.toDouble(), size.height.toDouble())
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val active = MaterialTheme.colorScheme.primary
    val views = state.printViews.mapIndexed { i, view -> if (draft?.index == i) draft.view else view } +
        listOfNotNull(draft?.takeIf { it.index == -1 }?.view)
    val chosen = draft?.let { if (it.index == -1) views.lastIndex else it.index } ?: state.printViewIndex
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        views.forEachIndexed { i, view ->
            if (view.zone == null) return@forEachIndexed
            val corners = view.corners().map(map::screen)
            val color = if (i == chosen) active else Color(0xFF667085)
            val outline = Path().apply {
                moveTo(corners[0].x, corners[0].y)
                corners.drop(1).forEach { lineTo(it.x, it.y) }
                close()
            }
            if (i == chosen) drawPath(outline, color.copy(alpha = 0.08f))
            drawPath(
                outline, color,
                style = Stroke(
                    if (i == chosen) 4f else 2f,
                    pathEffect = if (i == chosen) null else PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                )
            )
            val name = measurer.measure(view.name, style)
            drawText(name, color, Offset(corners[3].x + 6f, corners[3].y + 4f))
            if (i == chosen) {
                corners.forEach { drawCircle(color, 8.dp.toPx(), it) }
                val handle = map.turnHandle(view, this)
                drawLine(color, (corners[2] + corners[3]) / 2f, handle, 2f)
                drawCircle(Color.White, 11.dp.toPx(), handle)
                drawCircle(color, 11.dp.toPx(), handle, style = Stroke(4f))
                if (draft != null) {
                    val text = measurer.measure("%.1f°".format(view.rotationDegrees), style)
                    drawText(text, color, handle + Offset(14.dp.toPx(), -text.size.height / 2f))
                }
            }
        }
    }
}

/** Nombre, giro y acciones del área elegida. */
@Composable
internal fun BimPrintAreaOptions(
    state: BimEditorUiState,
    viewModel: BimEditorViewModel,
    aligning: Boolean,
    onAlign: (Boolean) -> Unit,
    onPrint: () -> Unit
) {
    val views = state.printViews
    val index = state.printViewIndex.takeIf { it in views.indices } ?: -1
    val view = views.getOrNull(index)
    fun change(next: BimPrintView) =
        viewModel.setPrintViews(views.mapIndexed { i, item -> if (i == index) next else item }, index)

    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(selected = index == -1, onClick = { viewModel.setPrintViews(views, -1) }, label = { Text("Nueva") })
        views.forEachIndexed { i, item ->
            FilterChip(selected = i == index, onClick = { viewModel.setPrintViews(views, i) }, label = { Text(item.name) })
        }
    }
    if (view == null) {
        Text("Arrastra sobre el plano para marcar un área.")
        return
    }
    var name by remember(index) { mutableStateOf(view.name) }
    OutlinedTextField(
        value = name,
        onValueChange = {
            name = it
            if (it.isNotBlank()) change(view.copy(name = it.trim()))
        },
        singleLine = true,
        label = { Text("Nombre del área") },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions.Default,
        modifier = Modifier.fillMaxWidth().testTag("print-area-name")
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Button(onClick = onPrint) { Text("Ver impresión") }
        if (view.zone != null) {
            FilterChip(selected = aligning, onClick = { onAlign(!aligning) }, label = { Text("Alinear a muro") })
        }
        TextButton(onClick = { viewModel.setPrintViews(views.filterIndexed { i, _ -> i != index }, -1) }) {
            Text("Borrar", color = MaterialTheme.colorScheme.error)
        }
    }
    if (aligning) Text("Toca el muro que debe quedar horizontal.")
}
