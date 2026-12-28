package com.personal.laserplan.bim.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.geometry.bim.BimMeshKind
import com.personal.laserplan.geometry.bim.BimPlanPiece
import com.personal.laserplan.geometry.bim.BimPlanView
import com.personal.laserplan.geometry.bim.BimPlanViewBuilder
import com.personal.laserplan.geometry.bim.BimPoint2
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Planta calculada fuera del hilo de la interfaz; mientras, se conserva la anterior de la misma planta. */
@Composable
internal fun rememberPlanView(state: BimEditorUiState): BimPlanView? {
    val built by produceState<Pair<Any, BimPlanView>?>(
        null, state.document, state.activeLevelId, state.cutHeightMm
    ) {
        val level = state.activeLevelId
        value = withContext(Dispatchers.Default) {
            runCatching { BimPlanViewBuilder.of(state.document, level, state.cutHeightMm) }.getOrNull()
        }?.let { level to it }
    }
    return built?.takeIf { it.first == state.activeLevelId }?.second
}

private val INK = Color(0xFF344054)
private val SOFT = Color(0xFF667085)

private fun DrawScope.modelPath(state: BimEditorUiState, pieces: List<BimPlanPiece>): Path {
    val width = size.width.toDouble()
    val height = size.height.toDouble()
    val path = Path()
    path.fillType = PathFillType.EvenOdd
    pieces.forEach { piece -> piece.rings.forEach { path.ringTo(state, it, width, height) } }
    return path
}

private fun Path.ringTo(state: BimEditorUiState, ring: List<BimPoint2>, width: Double, height: Double) {
    ring.forEachIndexed { index, point ->
        val at = state.viewport.modelToScreen(point, width, height)
        if (index == 0) moveTo(at.xPx.toFloat(), at.yPx.toFloat()) else lineTo(at.xPx.toFloat(), at.yPx.toFloat())
    }
    close()
}

/** Lo que se ve bajo el corte, de abajo arriba, tapando lo que queda debajo. */
internal fun DrawScope.drawPlanBelow(state: BimEditorUiState, view: BimPlanView, surface: Color, primary: Color) {
    val floor = state.document.level(state.activeLevelId)?.elevationMm ?: 0.0
    view.below.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        val selected = piece.id != null &&
            (piece.id == state.selectedSlabId?.value || piece.id == state.selectedElementId?.value)
        // El suelo no tapa la rejilla; lo que sobresale de él sí oculta lo de abajo.
        if (piece.heightMm > floor + 1.0) drawPath(path, surface)
        if (selected) drawPath(path, primary.copy(alpha = 0.15f))
        drawPath(path, if (selected) primary else SOFT, style = Stroke(if (selected) 3f else 1.2f))
    }
}

/** Secciones y, a rayas, lo que queda por encima. [walls] dibuja las capas sobre los muros. */
internal fun DrawScope.drawPlanCut(
    state: BimEditorUiState, view: BimPlanView, surface: Color, primary: Color,
    selectedWalls: Set<String>, layers: DrawScope.(Path) -> Unit
) {
    // Cada muro es una región con sus huecos: se pintan juntos sin rayas entre ellos.
    val walls = modelPath(state, view.walls)
    drawPath(walls, Color(0xFFB8C6D9))
    layers(walls)
    drawPath(walls, INK, style = Stroke(2f))
    view.cut.forEach { piece ->
        val path = modelPath(state, listOf(piece))
        val selected = piece.id == state.selectedElementId?.value || piece.id == state.selectedOpeningId?.value
        when (piece.kind) {
            BimMeshKind.WALL, BimMeshKind.RING_BEAM, BimMeshKind.LINTEL ->
                if (piece.id in selectedWalls) drawPath(path, primary.copy(alpha = 0.4f))
            BimMeshKind.COLUMN -> {
                drawPath(path, if (selected) primary else INK)
            }
            BimMeshKind.DOOR, BimMeshKind.WINDOW -> {
                drawPath(path, surface)
                drawPath(path, if (selected) primary else INK, style = Stroke(2f))
            }
            else -> {
                drawPath(path, Color(0xFFB8C6D9))
                drawPath(path, if (selected) primary else INK, style = Stroke(2f))
            }
        }
    }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(14f, 9f))
    view.above.forEach { piece ->
        val selected = piece.id == state.selectedElementId?.value
        drawPath(modelPath(state, listOf(piece)), if (selected) primary else SOFT, style = Stroke(2f, pathEffect = dashes))
    }
}
