package com.personal.laserplan.bim.ui

import com.personal.laserplan.bim.presentation.deleteDimension
import com.personal.laserplan.bim.presentation.selectDimension
import com.personal.laserplan.bim.presentation.setCotaOrientation
import com.personal.laserplan.bim.presentation.setCotaReference
import com.personal.laserplan.bim.presentation.setCotaWholeWall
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

/** Cotas permanentes de la planta. Las que han perdido su elemento van en rojo. */
@Composable
internal fun BimDimensionLayer(state: BimEditorUiState, size: IntSize) {
    val lines = state.document.draftingItems().filterIsInstance<BimDimensionLine>()
        .filter { it.levelId == state.activeLevelId && it.id.value !in state.ownedDrafting }
    if (size.width <= 0 || size.height <= 0 || (lines.isEmpty() && state.cotaStart == null)) return
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val ink = Color(0xFF344054)
    val selected = MaterialTheme.colorScheme.primary
    val error = MaterialTheme.colorScheme.error
    Canvas(Modifier.fillMaxSize().clipToBounds()) {
        fun screen(point: BimPoint2) = state.viewport.modelToScreen(point, width, height)
            .let { Offset(it.xPx.toFloat(), it.yPx.toFloat()) }
        lines.forEach { line ->
            val layout = BimDimensions.layout(state.document, line)
            val chosen = line.id == state.selectedDimensionId
            val color = if (layout.broken) error else if (chosen) selected else ink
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
            // La seleccionada muestra su valor en la etiqueta tocable.
            if (!chosen || layout.broken) {
                val text = (if (layout.broken) "? " else "") + (if (line.locked) "🔒 " else "") +
                    Math.round(layout.valueMm)
                val measured = measurer.measure(text, style)
                val middle = (a + b) / 2f
                drawText(
                    measured, color,
                    Offset(middle.x - measured.size.width / 2f, middle.y - measured.size.height - 2f)
                )
            }
        }
        state.cotaStart?.takeIf { state.activeTool == BimEditorTool.DIMENSION }?.let {
            drawCircle(selected, 10f, screen(it.point))
        }
    }
}

/** Variantes de la herramienta Cota; se recuerdan. */
@Composable
internal fun BimDimensionOptions(state: BimEditorUiState, viewModel: BimEditorViewModel) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(
            "Cara int." to BimDimensionReference.INTERIOR, "Cara ext." to BimDimensionReference.EXTERIOR,
            "Eje" to BimDimensionReference.AXIS, "Puntos" to null
        ).forEach { (label, reference) ->
            FilterChip(
                selected = state.cotaReference == reference,
                onClick = { viewModel.setCotaReference(reference) },
                label = { Text(label) }
            )
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (state.cotaReference == null) {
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
                selected = !state.cotaWholeWall, onClick = { viewModel.setCotaWholeWall(false) },
                label = { Text("Una a una") }
            )
            FilterChip(
                selected = state.cotaWholeWall, onClick = { viewModel.setCotaWholeWall(true) },
                label = { Text("Muro entero") }
            )
            if (state.cotaWholeWall) {
                FilterChip(
                    selected = state.cotaCenters, onClick = viewModel::toggleCotaCenters,
                    label = { Text("Huecos a ejes") }
                )
            }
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
