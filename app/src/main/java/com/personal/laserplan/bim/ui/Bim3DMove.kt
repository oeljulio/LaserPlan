package com.personal.laserplan.bim.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.personal.laserplan.bim.presentation.BimEditorTool
import com.personal.laserplan.bim.presentation.BimEditorUiState
import com.personal.laserplan.bim.presentation.BimEditorViewModel
import com.personal.laserplan.bim.presentation.BimWallHandle
import com.personal.laserplan.bim.presentation.cancelDrag
import com.personal.laserplan.bim.presentation.cancelWallHandle
import com.personal.laserplan.bim.presentation.dragBy
import com.personal.laserplan.bim.presentation.dragWallHandle
import com.personal.laserplan.bim.presentation.dropDrag
import com.personal.laserplan.bim.presentation.dropWallHandle
import com.personal.laserplan.bim.presentation.grabAt
import com.personal.laserplan.bim.presentation.grabSelected
import com.personal.laserplan.bim.presentation.selectedWallAxis
import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimOrbitCamera
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPoint3
import com.personal.laserplan.geometry.bim.BimWallRuns
import kotlin.math.abs

private const val PROBE_MM = 100.0
private const val REACH_MM = 200.0

/**
 * Desplazamiento sobre el suelo, a la cota de [anchor], que lleva su proyección ([sx], [sy])
 * píxeles más allá. Nulo si la vista mira el suelo de canto y no se puede saber.
 */
internal fun groundDelta(
    camera: BimOrbitCamera, anchor: BimPoint3, sx: Double, sy: Double, width: Double, height: Double
): BimPoint2? {
    fun at(dx: Double, dy: Double) =
        camera.project(BimPoint3(anchor.xMm + dx, anchor.yMm + dy, anchor.zMm), width, height)
    val origin = at(0.0, 0.0) ?: return null
    val targetX = origin.first + sx
    val targetY = origin.second + sy
    var dx = 0.0
    var dy = 0.0
    repeat(8) {
        val here = at(dx, dy) ?: return null
        val east = at(dx + PROBE_MM, dy) ?: return null
        val north = at(dx, dy + PROBE_MM) ?: return null
        val a = (east.first - here.first) / PROBE_MM
        val b = (north.first - here.first) / PROBE_MM
        val c = (east.second - here.second) / PROBE_MM
        val d = (north.second - here.second) / PROBE_MM
        val determinant = a * d - b * c
        if (abs(determinant) < 1e-6) return null
        val ex = targetX - here.first
        val ey = targetY - here.second
        dx += (ex * d - b * ey) / determinant
        dy += (a * ey - ex * c) / determinant
    }
    return BimPoint2(dx, dy)
}

/** Arrastre de lo seleccionado desde la vista 3D, con las mismas órdenes que en planta. */
internal class Bim3DMove private constructor(
    private val anchor: BimPoint3,
    private val wall: Boolean
) {
    fun drag(
        viewModel: BimEditorViewModel, camera: BimOrbitCamera, moved: Offset, width: Double, height: Double
    ) {
        val delta = groundDelta(camera, anchor, moved.x.toDouble(), moved.y.toDouble(), width, height) ?: return
        if (wall) viewModel.dragWallHandle(BimWallHandle.MIDDLE, delta.xMm, delta.yMm)
        else viewModel.dragBy(
            delta.xMm, delta.yMm, BimPoint2(anchor.xMm + delta.xMm, anchor.yMm + delta.yMm), REACH_MM
        )
    }

    fun drop(viewModel: BimEditorViewModel) {
        if (wall) viewModel.dropWallHandle() else viewModel.dropDrag()
    }

    fun cancel(viewModel: BimEditorViewModel) {
        if (wall) viewModel.cancelWallHandle() else viewModel.cancelDrag()
    }

    companion object {
        /**
         * Prepara el arrastre si [hit] es lo ya seleccionado y está en la planta activa; con
         * cualquier otra cosa devuelve nulo y el dedo gira la vista como siempre.
         */
        fun start(state: BimEditorUiState, viewModel: BimEditorViewModel, hit: String?): Bim3DMove? {
            if (hit == null || state.activeTool != BimEditorTool.SELECT) return null
            val elevation = state.document.level(state.activeLevelId)?.elevationMm ?: return null
            fun move(point: BimPoint2, wall: Boolean) =
                Bim3DMove(BimPoint3(point.xMm, point.yMm, elevation), wall)

            val element = state.selectedElementId?.let(state.document::element)
            if (element != null) {
                if (element.id.value != hit || element.levelId != state.activeLevelId) return null
                return if (viewModel.grabSelected()) move(BimElementPlacement.centre(element), false) else null
            }
            val opening = state.selectedOpeningId?.let(state.document::opening)
            if (opening != null) {
                val host = state.document.wall(opening.hostWallId) ?: return null
                if (opening.id.value != hit || host.levelId != state.activeLevelId) return null
                val a = state.document.node(host.startNodeId)?.position ?: return null
                val b = state.document.node(host.endNodeId)?.position ?: return null
                val t = (opening.offsetFromStartMm + opening.widthMm / 2.0) / a.distanceTo(b)
                val centre = BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
                return if (viewModel.grabAt(centre, REACH_MM)) move(centre, false) else null
            }
            val selected = state.selectedWallId?.let(state.document::wall) ?: return null
            if (selected.levelId != state.activeLevelId) return null
            if (BimWallRuns.of(state.document, selected.id).wallIds.none { it.value == hit }) return null
            val (a, b) = state.selectedWallAxis() ?: return null
            return move(BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0), true)
        }
    }
}

/** Silueta en el suelo de la planta de lo que se está arrastrando en 3D. */
internal fun DrawScope.draw3DMove(state: BimEditorUiState, camera: BimOrbitCamera, ink: Color) {
    val elevation = state.document.level(state.activeLevelId)?.elevationMm ?: return
    fun screen(point: BimPoint2) = camera
        .project(BimPoint3(point.xMm, point.yMm, elevation), size.width.toDouble(), size.height.toDouble())
        ?.let { Offset(it.first.toFloat(), it.second.toFloat()) }
    fun line(a: BimPoint2, b: BimPoint2) {
        val from = screen(a) ?: return
        val to = screen(b) ?: return
        drawLine(ink, from, to, 3.dp.toPx())
    }
    state.elementPreview?.let { element ->
        BimElementPlacement.rings(element).forEach { ring ->
            ring.indices.forEach { line(ring[it], ring[(it + 1) % ring.size]) }
        }
    }
    state.wallDrag?.let { line(it.start, it.end) }
    state.openingPreview?.let { opening ->
        val host = state.document.wall(opening.hostWallId) ?: return@let
        val a = state.document.node(host.startNodeId)?.position ?: return@let
        val b = state.document.node(host.endNodeId)?.position ?: return@let
        fun at(distance: Double) = (distance / a.distanceTo(b)).let { t ->
            BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
        }
        line(at(opening.offsetFromStartMm), at(opening.offsetFromStartMm + opening.widthMm))
    }
}
