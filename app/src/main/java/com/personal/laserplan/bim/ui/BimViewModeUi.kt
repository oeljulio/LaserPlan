package com.personal.laserplan.bim.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.cancelViewChange
import com.personal.laserplan.bim.presentation.cancelViewHandle
import com.personal.laserplan.bim.presentation.changeView
import com.personal.laserplan.bim.presentation.closeView
import com.personal.laserplan.bim.presentation.dragViewHandle
import com.personal.laserplan.bim.presentation.dropViewHandle
import com.personal.laserplan.bim.presentation.openDrawingView
import com.personal.laserplan.bim.presentation.resolveViewChange
import com.personal.laserplan.bim.presentation.viewArea
import com.personal.laserplan.geometry.bim.BimPlanSettings
import com.personal.laserplan.geometry.bim.BimPrintCategory
import com.personal.laserplan.geometry.bim.BimViewDetail
import com.personal.laserplan.geometry.bim.BimWallDrawing
import com.personal.laserplan.geometry.bim.BimViewKind
import kotlin.math.hypot

/** Vista abierta: cuál es, cómo saldrá en papel y cómo salir de ella. */
@Composable
internal fun BimViewBar(
    viewModel: BimEditorViewModel, onSheet: (String) -> Unit, modifier: Modifier = Modifier
) {
    val open = viewModel.state.openView ?: return
    val view = viewModel.openDrawingView() ?: return
    var settings by remember { mutableStateOf(false) }
    if (settings) BimViewSettingsDialog(viewModel) { settings = false }
    Surface(modifier.testTag("view-bar"), tonalElevation = 4.dp, shape = MaterialTheme.shapes.medium) {
        Row(Modifier.padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("1:${view.scale}", style = MaterialTheme.typography.labelLarge)
            TextButton(onClick = { settings = true }) { Text("En papel") }
            val sheet = open.sheetId
                ?: viewModel.sheets.sheets.firstOrNull { it.placements.any { p -> p.viewId == view.id } }?.id
            if (sheet != null) TextButton(onClick = { viewModel.closeView(); onSheet(sheet) }) { Text("Lámina") }
            TextButton(onClick = viewModel::closeView) { Text("Cerrar") }
        }
    }
}

/** Escala, detalle y lo que se imprime de la vista abierta. */
@Composable
private fun BimViewSettingsDialog(viewModel: BimEditorViewModel, onClose: () -> Unit) {
    val view = viewModel.openDrawingView() ?: return
    @Composable
    fun line(content: @Composable () -> Unit) = Row(
        Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) { content() }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("En el papel") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Escala", style = MaterialTheme.typography.labelLarge)
                line {
                    BimPlanSettings.SCALES.forEach { scale ->
                        FilterChip(
                            selected = view.scale == scale,
                            onClick = { if (view.scale != scale) viewModel.changeView { it.copy(scale = scale) } },
                            label = { Text("1:$scale") }
                        )
                    }
                }
                if (view.kind == BimViewKind.ARCHITECTURE) {
                    Text("Nivel de detalle", style = MaterialTheme.typography.labelLarge)
                    line {
                        BimViewDetail.values().forEach { detail ->
                            FilterChip(
                                selected = view.detail == detail,
                                onClick = {
                                    if (view.detail != detail) viewModel.changeView { it.copy(detail = detail) }
                                },
                                label = { Text(detail.label) }
                            )
                        }
                    }
                    Text(
                        "Bajo: plano con símbolos. Medio y Alto: el modelo (por ahora se ven igual).",
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (view.detail == BimViewDetail.LOW) {
                        Text("Muros", style = MaterialTheme.typography.labelLarge)
                        line {
                            BimWallDrawing.values().forEach { walls ->
                                FilterChip(
                                    selected = view.walls == walls,
                                    onClick = {
                                        if (view.walls != walls) viewModel.changeView { it.copy(walls = walls) }
                                    },
                                    label = { Text(walls.label) }
                                )
                            }
                        }
                    }
                }
                Text("Se imprime", style = MaterialTheme.typography.labelLarge)
                line {
                    FilterChip(
                        selected = view.tags,
                        onClick = { viewModel.changeView { it.copy(tags = !it.tags) } },
                        label = { Text("Etiquetas") }
                    )
                    listOf(
                        "Recintos" to BimPrintCategory.ROOMS, "Cotas" to BimPrintCategory.DIMENSIONS,
                        "Textos" to BimPrintCategory.TEXTS
                    ).forEach { (label, category) ->
                        FilterChip(
                            selected = category !in view.hiddenCategories,
                            onClick = {
                                viewModel.changeView {
                                    it.copy(hiddenCategories = if (category in it.hiddenCategories)
                                        it.hiddenCategories - category else it.hiddenCategories + category)
                                }
                            },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cerrar") } }
    )
}

/** Antes de cambiar una vista que está en más sitios, se decide dónde. */
@Composable
internal fun BimSharedViewDialog(viewModel: BimEditorViewModel) {
    val open = viewModel.state.openView ?: return
    if (!open.asking) return
    AlertDialog(
        onDismissRequest = viewModel::cancelViewChange,
        title = { Text("Esta vista está en más sitios") },
        text = { Text("¿Cambiarla solo aquí, en una copia, o en todos los sitios donde está?") },
        confirmButton = {
            TextButton(onClick = { viewModel.resolveViewChange(copy = true) }) {
                Text(if (open.sheetId != null) "Duplicar para esta lámina" else "Hacer una copia")
            }
        },
        dismissButton = {
            TextButton(onClick = { viewModel.resolveViewChange(copy = false) }) { Text("Cambiar en todas") }
        }
    )
}

/** Esquinas y centros de los lados del recuadro en pantalla, en el orden de los tiradores. */
private fun handlePoints(
    viewModel: BimEditorViewModel, state: BimEditorUiState, width: Double, height: Double
): List<Offset> {
    val corners = viewModel.viewArea(state)?.corners().orEmpty().map {
        val at = state.viewport.modelToScreen(it, width, height)
        Offset(at.xPx.toFloat(), at.yPx.toFloat())
    }
    if (corners.isEmpty()) return emptyList()
    return corners + corners.indices.map { (corners[it] + corners[(it + 1) % corners.size]) / 2f }
}

/** Tirador que hay bajo [at], si se están viendo. */
internal fun viewHandleAt(
    viewModel: BimEditorViewModel, state: BimEditorUiState, at: Offset, width: Double, height: Double,
    reachPx: Float
): Int? {
    if (state.openView?.handles != true || state.activeTool != BimEditorTool.SELECT) return null
    return handlePoints(viewModel, state, width, height)
        .mapIndexed { index, point -> index to hypot(at.x - point.x, at.y - point.y) }
        .filter { it.second <= reachPx }.minByOrNull { it.second }?.first
}

/** Arrastrar un tirador agranda o encoge el recuadro; el plano no se mueve. */
internal fun Modifier.bimViewHandles(
    viewModel: BimEditorViewModel, state: State<BimEditorUiState>
): Modifier = pointerInput(viewModel) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        val width = size.width.toDouble()
        val height = size.height.toDouble()
        val current = state.value
        val handle = viewHandleAt(viewModel, current, down.position, width, height, 28.dp.toPx())
            ?: return@awaitEachGesture
        down.consume()
        var dragging = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (event.changes.count { it.pressed } >= 2) break
                if (!dragging && (change.position - down.position).getDistance() > viewConfiguration.touchSlop) {
                    dragging = true
                }
                change.consume()
                if (!change.pressed) {
                    if (dragging) viewModel.dropViewHandle()
                    break
                }
                if (dragging) viewModel.dragViewHandle(
                    handle,
                    current.viewport.screenToModel(
                        change.position.x.toDouble(), change.position.y.toDouble(), width, height
                    )
                )
            }
        } finally {
            // Sin soltar no se guarda nada; con la pregunta en pantalla ya no queda arrastre.
            viewModel.cancelViewHandle()
        }
    }
}

/** Recuadro de la vista sobre la planta: lo de fuera queda atenuado. */
@Composable
internal fun BimViewFrame(
    viewModel: BimEditorViewModel, state: BimEditorUiState, size: IntSize, surface: Color, accent: Color
) {
    if (size.width <= 0 || size.height <= 0 || viewModel.viewArea(state) == null) return
    Canvas(Modifier.fillMaxSize().clipToBounds().testTag("view-frame")) {
        val points = handlePoints(viewModel, state, size.width.toDouble(), size.height.toDouble())
        if (points.isEmpty()) return@Canvas
        val box = Path().apply {
            moveTo(points[0].x, points[0].y)
            (1..3).forEach { lineTo(points[it].x, points[it].y) }
            close()
        }
        val outside = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, this@Canvas.size.width, this@Canvas.size.height))
            addPath(box)
        }
        drawPath(outside, surface.copy(alpha = 0.85f))
        val editing = state.openView?.handles == true
        drawPath(box, accent, style = Stroke(if (editing) 2.dp.toPx() else 1.dp.toPx()))
        if (editing) points.forEach {
            drawCircle(surface, 9.dp.toPx(), it)
            drawCircle(accent, 7.dp.toPx(), it)
        }
    }
}
