package com.personal.laserplan.bim.ui

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.personal.laserplan.bim.presentation.deleteDimension
import com.personal.laserplan.bim.presentation.selectDimension
import com.personal.laserplan.bim.presentation.setCotaOrientation
import com.personal.laserplan.bim.presentation.setCotaReference
import com.personal.laserplan.bim.presentation.finishDimension
import com.personal.laserplan.bim.presentation.setCotaByPoints
import com.personal.laserplan.bim.presentation.startMovingDimension
import com.personal.laserplan.bim.presentation.toggleCotaCenters
import com.personal.laserplan.bim.presentation.toggleDimensionLock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.ui.platform.testTag
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.geometry.bim.BimDimensionLine
import com.personal.laserplan.geometry.bim.BimDimensionOrientation
import com.personal.laserplan.geometry.bim.BimDimensionReference
import com.personal.laserplan.geometry.bim.BimDimensions
import com.personal.laserplan.geometry.bim.BimPoint2
import kotlin.math.hypot

/** Cotas que se están colocando: las que siguen al dedo o las que esperan su línea. */
internal fun BimEditorUiState.dimensionPreviews(): List<BimDimensionLine> = when {
    activeTool != BimEditorTool.DIMENSION -> emptyList()
    cotaElement.isNotEmpty() -> previewCotas.takeIf { previewPoint != null && it.isNotEmpty() } ?: cotaElement
    else -> listOfNotNull(dimensionPreview())
}

/** Cota por puntos que se está colocando. */
internal fun BimEditorUiState.dimensionPreview(): BimDimensionLine? =
    if (activeTool != BimEditorTool.DIMENSION) null
    else previewCota.takeIf { previewPoint != null } ?: cotaPending

/** Una cota con sus líneas de referencia, marcas y medida. */
internal fun DrawScope.drawDimensionLine(
    state: BimEditorUiState,
    line: BimDimensionLine,
    color: Color,
    measurer: TextMeasurer,
    style: TextStyle,
    chosen: Boolean = false,
    showValue: Boolean = true
) {
    fun screen(point: BimPoint2) =
        state.viewport.modelToScreen(point, size.width.toDouble(), size.height.toDouble())
            .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
    val layout = BimDimensions.layout(state.document, line)
    val a = screen(layout.lineFrom)
    val b = screen(layout.lineTo)
    val length = hypot(b.x - a.x, b.y - a.y).coerceAtLeast(1f)
    val along = (b - a) / length
    val tick = Offset(along.x - along.y, along.y + along.x) * 7f
    drawLine(color, a, b, if (chosen) 3f else 1.5f)
    drawLine(color, screen(layout.from), a, 1f)
    drawLine(color, screen(layout.to), b, 1f)
    drawLine(color, a - tick, a + tick, 2.5f)
    drawLine(color, b - tick, b + tick, 2.5f)
    if (!showValue) return
    val text = (if (layout.broken) "? " else "") + (if (line.locked) "🔒 " else "") + Math.round(layout.valueMm)
    val measured = measurer.measure(text, style)
    val middle = (a + b) / 2f
    val corner = Offset(middle.x - measured.size.width / 2f, middle.y - measured.size.height - 3f)
    // Fondo claro: el número se lee encima de muros y tramas.
    drawRect(
        Color.White.copy(alpha = 0.85f), corner - Offset(3f, 0f),
        androidx.compose.ui.geometry.Size(measured.size.width + 6f, measured.size.height.toFloat())
    )
    drawText(measured, color, corner)
}

/** Cotas permanentes de la planta. Las que han perdido su elemento van en rojo. */
@Composable
internal fun BimDimensionLayer(state: BimEditorUiState, size: IntSize) {
    val lines = state.document.draftingItems().filterIsInstance<BimDimensionLine>()
        .filter { it.levelId == state.activeLevelId && it.id.value !in state.ownedDrafting }
    val previews = state.dimensionPreviews()
    if (size.width <= 0 || size.height <= 0 || (lines.isEmpty() && state.cotaStart == null && previews.isEmpty())) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelLarge
    val ink = Color(0xFF344054)
    val selected = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
            .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
        lines.forEach { line ->
            val broken = BimDimensions.layout(state.document, line).broken
            val chosen = line.id == state.selectedDimensionId
            // La seleccionada muestra su valor en la etiqueta tocable.
            drawDimensionLine(
                state, line, if (broken) error else if (chosen) selected else ink,
                measurer, style, chosen, !chosen || broken
            )
        }
        previews.forEach { drawDimensionLine(state, it, selected, measurer, style) }
        state.cotaStart?.takeIf { state.activeTool == BimEditorTool.DIMENSION }?.let {
            drawCircle(selected, 10f, screen(it.point))
        }
    }
}

/** Ajustes de la herramienta Cota; se recuerdan. */
@Composable
internal fun BimDimensionOptions(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        FilterChip(
            selected = !state.cotaByPoints, onClick = { viewModel.setCotaByPoints(false) },
            label = { Text("Elemento") }, modifier = Modifier.testTag("cota-element")
        )
        FilterChip(
            selected = state.cotaByPoints, onClick = { viewModel.setCotaByPoints(true) },
            label = { Text("Puntos") }, modifier = Modifier.testTag("cota-points")
        )
        if (state.cotaStart != null || state.cotaPending != null || state.cotaElement.isNotEmpty()) {
            FilledTonalButton(onClick = viewModel::finishDimension, modifier = Modifier.testTag("cota-done")) {
                Text("Listo")
            }
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            "Cara int." to BimDimensionReference.INTERIOR, "Cara ext." to BimDimensionReference.EXTERIOR,
            "Eje" to BimDimensionReference.AXIS
        ).forEach { (label, reference) ->
            FilterChip(
                selected = state.cotaReference == reference,
                onClick = { viewModel.setCotaReference(reference) },
                label = { Text(label) }
            )
        }
        if (state.cotaByPoints) {
            listOf(
                "Alineada" to BimDimensionOrientation.ALIGNED,
                "Horizontal" to BimDimensionOrientation.HORIZONTAL,
                "Vertical" to BimDimensionOrientation.VERTICAL
            ).forEach { (label, orientation) ->
                FilterChip(
                    selected = state.cotaOrientation == orientation,
                    onClick = { viewModel.setCotaOrientation(orientation) },
                    label = { Text(label) }
                )
            }
        } else {
            FilterChip(
                selected = state.cotaCenters, onClick = viewModel::toggleCotaCenters,
                label = { Text("Huecos a ejes") }
            )
        }
    }
}

@Composable
internal fun BimDimensionProperties(state: BimEditorUiState, line: BimDimensionLine, viewModel: BimEditorViewModel) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        FilterChip(selected = line.locked, onClick = viewModel::toggleDimensionLock, label = { Text("Candado") })
        FilterChip(selected = state.movingDimension, onClick = viewModel::startMovingDimension, label = { Text("Mover") })
        TextButton(onClick = viewModel::deleteDimension) { Text("Borrar", color = MaterialTheme.colorScheme.error) }
        TextButton(onClick = { viewModel.selectDimension(null) }) { Text("Cerrar") }
    }
    Text(state.message, Modifier.padding(4.dp), style = MaterialTheme.typography.labelSmall, maxLines = 2)
}
