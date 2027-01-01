package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.cancelDrag
import com.personal.laserplan.bim.presentation.dragBy
import com.personal.laserplan.bim.presentation.dropDrag
import com.personal.laserplan.bim.presentation.grabAt
import com.personal.laserplan.bim.presentation.grabSelected
import com.personal.laserplan.bim.presentation.turnTo
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.cancelWallHandle
import com.personal.laserplan.bim.presentation.dropWallHandle
import com.personal.laserplan.bim.presentation.dragWallHandle
import com.personal.laserplan.bim.presentation.selectedWallAxis
import com.personal.laserplan.bim.presentation.BimWallHandle
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimLineAnchors
import com.personal.laserplan.geometry.bim.BimColumn
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimRoof
import kotlin.math.atan2
import kotlin.math.hypot

/** Centro y tirador de giro del objeto seleccionado, en píxeles. */
private fun Density.turnHandle(state: BimEditorUiState, width: Double, height: Double): Pair<Offset, Offset>? {
    val element = state.elementPreview
        ?: state.selectedElementId?.let(state.document::element) ?: return null
    if (element is BimRoof || element is BimColumn && element.circular) return null
    if (element.levelId != state.activeLevelId) return null
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val centre = screen(BimElementPlacement.centre(element))
    val top = BimElementPlacement.rings(element).flatten().minOf { screen(it).y }
    return centre to Offset(centre.x, top - 36.dp.toPx())
}

/**
 * Un dedo sobre un hueco, pilar, escalera o hueco de forjado lo arrastra; sobre
 * el tirador lo gira. Un toque sigue seleccionando y dos dedos mueven el plano.
 */
internal fun Modifier.bimDrag(
    viewModel: BimEditorViewModel,
    state: State<BimEditorUiState>,
    tolerancePx: Double,
    /** Dónde está el dedo mientras arrastra, para la lupa; nulo al acabar. */
    onFinger: (Offset?) -> Unit = {}
): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val width = size.width.toDouble()
        val height = size.height.toDouble()
        val current = state.value
        val viewport = current.viewport
        val scale = viewport.scaleFor(width, height)
        val toleranceMm = tolerancePx / scale
        fun model(at: Offset) = viewport.screenToModel(at.x.toDouble(), at.y.toDouble(), width, height)

        // Los tiradores del recuadro de una vista tienen su propio gesto.
        if (viewHandleAt(viewModel, current, down.position, width, height, 28.dp.toPx()) != null) {
            return@awaitEachGesture
        }

        val wallHandle = if (current.activeTool != BimEditorTool.SELECT) null else
            wallHandles(current, width, height)
                .map { it to hypot(down.position.x - it.second.x, down.position.y - it.second.y) }
                .filter { it.second <= 28.dp.toPx() }.minByOrNull { it.second }?.first?.first
        if (wallHandle != null) {
            var dragging = false
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    if (event.changes.count { it.pressed } >= 2) break
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    val moved = change.position - down.position
                    if (!dragging && moved.getDistance() > viewConfiguration.touchSlop) dragging = true
                    if (dragging) {
                        change.consume()
                        if (change.pressed) {
                            onFinger(change.position)
                            viewModel.dragWallHandle(wallHandle, moved.x / scale, -moved.y / scale)
                        }
                    }
                    if (!change.pressed) {
                        if (dragging) viewModel.dropWallHandle()
                        break
                    }
                }
            } finally {
                onFinger(null)
                viewModel.cancelWallHandle()
            }
            return@awaitEachGesture
        }

        val handle = turnHandle(current, width, height)?.takeIf {
            hypot(down.position.x - it.second.x, down.position.y - it.second.y) <= 28.dp.toPx()
        }
        val grabbed = if (handle != null) viewModel.grabSelected()
        else viewModel.grabAt(model(down.position), toleranceMm)
        if (!grabbed) return@awaitEachGesture

        fun heading(at: Offset, centre: Offset) =
            // La pantalla crece hacia abajo y el modelo hacia arriba.
            Math.toDegrees(atan2((centre.y - at.y).toDouble(), (at.x - centre.x).toDouble()))
        val startAngle = current.selectedElementId?.let(current.document::element)
            ?.let(BimElementPlacement::angle) ?: 0.0
        var dragging = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.count { it.pressed } >= 2) break
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                val moved = change.position - down.position
                if (!dragging && moved.getDistance() > viewConfiguration.touchSlop) dragging = true
                if (dragging) {
                    change.consume()
                    if (change.pressed) {
                        onFinger(change.position)
                        if (handle != null) {
                            val centre = handle.first
                            viewModel.turnTo(
                                startAngle + heading(change.position, centre) - heading(down.position, centre)
                            )
                        } else {
                            viewModel.dragBy(
                                moved.x / scale, -moved.y / scale, model(change.position), toleranceMm
                            )
                        }
                    }
                }
                if (!change.pressed) {
                    if (dragging) viewModel.dropDrag()
                    break
                }
            }
        } finally {
            onFinger(null)
            // Sin soltar no se guarda nada; tras soltar no queda nada que cancelar.
            viewModel.cancelDrag()
        }
    }
}

/** Lo que creará la herramienta al soltar: silueta, zona o línea desde el primer punto. */
internal fun DrawScope.drawToolPreview(state: BimEditorUiState, ink: Color) {
    if (state.activeTool == BimEditorTool.WALL) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    fun ring(points: List<BimPoint2>, fill: Float) {
        val path = Path()
        points.forEachIndexed { index, point ->
            val at = screen(point)
            if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
        }
        path.close()
        drawPath(path, ink.copy(alpha = fill))
        drawPath(path, ink, style = Stroke(width = 2.dp.toPx()))
    }
    state.previewRing?.let { ring(it, 0.12f) }
    state.previewGhost?.let { ghost -> BimElementPlacement.rings(ghost).forEach { ring(it, 0.18f) } }
    if (state.activeTool == BimEditorTool.DIMENSION) {
        // Las líneas elegidas se resaltan y la cota a escuadra marca el ángulo recto.
        listOfNotNull(state.cotaStart, state.previewReference).forEach { anchor ->
            BimLineAnchors.lineOf(state.document, anchor)?.let { (a, b) ->
                drawLine(ink.copy(alpha = 0.55f), screen(a), screen(b), 4.dp.toPx())
            }
        }
        state.previewCota?.let { line ->
            val layout = BimDimensions.layout(state.document, line)
            val a = screen(layout.from)
            val b = screen(layout.to)
            val length = (b - a).getDistance()
            val side = 10.dp.toPx()
            val perpendicular = line.from.kind.isLine || line.to.kind.isLine
            if (perpendicular && length > side) {
                val atEnd = line.to.kind.isLine
                val foot = if (atEnd) b else a
                val back = (if (atEnd) a - b else b - a) / length * side
                val across = Offset(-back.y, back.x)
                drawLine(ink, foot + back, foot + back + across, 1.5.dp.toPx())
                drawLine(ink, foot + across, foot + back + across, 1.5.dp.toPx())
            }
            return
        }
    }
    val start = state.beamStart ?: state.cotaStart?.point ?: state.separatorStart
    val end = state.previewPoint
    if (start != null && end != null) {
        drawLine(
            ink, screen(start), screen(end), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )
    }
}

/** Tiradores del muro seleccionado en píxeles: los dos extremos y el centro. */
private fun wallHandles(
    state: BimEditorUiState, width: Double, height: Double
): List<Pair<BimWallHandle, Offset>> {
    val (a, b) = state.selectedWallAxis() ?: return emptyList()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val from = screen(a)
    val to = screen(b)
    return listOf(
        BimWallHandle.START to from, BimWallHandle.MIDDLE to (from + to) / 2f, BimWallHandle.END to to
    )
}

/** Dibuja los tiradores y, al arrastrarlos, dónde quedará el muro y su medida. */
internal fun DrawScope.drawWallHandles(state: BimEditorUiState, ink: Color) {
    if (state.activeTool != BimEditorTool.SELECT) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    state.wallDrag?.let {
        drawLine(
            ink, screen(it.start), screen(it.end), 3.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )
        drawCircle(ink, 6.dp.toPx(), screen(it.start))
        drawCircle(ink, 6.dp.toPx(), screen(it.end))
    }
    wallHandles(state, width, height).forEach { (_, at) ->
        drawCircle(Color.White, 9.dp.toPx(), at)
        drawCircle(ink, 9.dp.toPx(), at, style = Stroke(width = 3.dp.toPx()))
    }
}

/** Guías, silueta del objeto en movimiento y tirador de giro. */
internal fun DrawScope.drawElementDrag(state: BimEditorUiState, ink: Color) {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
        .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    state.elementGuides.forEach { (a, b) ->
        drawLine(
            Color(0xFF12B76A), screen(a), screen(b), 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
        )
    }
    state.group.orEmpty().mapNotNull(state.document::element).filter { it.levelId == state.activeLevelId }
        .forEach { element ->
            BimElementPlacement.rings(element).forEach { ring ->
                val path = Path()
                ring.forEachIndexed { index, point ->
                    val at = screen(point)
                    if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
                }
                path.close()
                drawPath(path, ink.copy(alpha = 0.3f))
                drawPath(path, ink, style = Stroke(width = 4.dp.toPx()))
            }
        }
    state.elementPreview?.let { element ->
        BimElementPlacement.rings(element).forEach { ring ->
            val path = Path()
            ring.forEachIndexed { index, point ->
                val at = screen(point)
                if (index == 0) path.moveTo(at.x, at.y) else path.lineTo(at.x, at.y)
            }
            path.close()
            drawPath(path, ink.copy(alpha = 0.18f))
            drawPath(path, ink, style = Stroke(width = 2.dp.toPx()))
        }
    }
    turnHandle(state, width, height)?.let { (centre, handle) ->
        drawLine(ink, centre, handle, 1.dp.toPx())
        drawCircle(Color.White, 11.dp.toPx(), handle)
        drawCircle(ink, 11.dp.toPx(), handle, style = Stroke(width = 2.dp.toPx()))
        drawCircle(ink, 3.dp.toPx(), handle)
    }
}
