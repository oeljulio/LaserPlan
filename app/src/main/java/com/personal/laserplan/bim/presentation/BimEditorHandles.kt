package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimElementPlacement
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallRuns
import kotlin.math.hypot
import kotlin.math.roundToInt

private const val HANDLE_STEP_MM = 10.0

/** Tirador de un muro: un extremo lo alarga o acorta; el central lo desplaza de lado. */
enum class BimWallHandle { START, MIDDLE, END }

/** Eje del muro mientras se arrastra un tirador; [valueMm] es la longitud o el desplazamiento. */
data class BimWallDrag(
    val handle: BimWallHandle,
    val start: BimPoint2,
    val end: BimPoint2,
    val valueMm: Double,
    val moveX: Double,
    val moveY: Double
)

/** Extremos del eje del muro seleccionado. */
internal fun BimEditorUiState.selectedWallAxis(): Pair<BimPoint2, BimPoint2>? {
    val id = selectedWallId?.takeIf { document.wall(it) != null } ?: return null
    val run = runCatching { BimWallRuns.of(document, id) }.getOrNull() ?: return null
    val a = document.node(run.startNodeId)?.position ?: return null
    val b = document.node(run.endNodeId)?.position ?: return null
    return a to b
}

/**
 * Previsualiza el arrastre de un tirador: el dedo se ha movido ([dxMm], [dyMm]) en el modelo.
 * El muro solo crece a lo largo de su eje o se desplaza perpendicular a él, en pasos de 10 mm.
 */
fun BimEditorViewModel.dragWallHandle(handle: BimWallHandle, dxMm: Double, dyMm: Double) {
    val (a, b) = state.selectedWallAxis() ?: return
    val length = a.distanceTo(b)
    if (length < 1.0) return
    val ux = (b.xMm - a.xMm) / length
    val uy = (b.yMm - a.yMm) / length
    fun stepped(value: Double) = (value / HANDLE_STEP_MM).roundToInt() * HANDLE_STEP_MM
    state = state.copy(
        wallDrag = if (handle == BimWallHandle.MIDDLE) {
            val offset = stepped(-uy * dxMm + ux * dyMm)
            val x = -uy * offset
            val y = ux * offset
            BimWallDrag(
                handle, BimPoint2(a.xMm + x, a.yMm + y), BimPoint2(b.xMm + x, b.yMm + y), offset, x, y
            )
        } else {
            val sign = if (handle == BimWallHandle.END) 1.0 else -1.0
            val growth = stepped((ux * dxMm + uy * dyMm) * sign).coerceAtLeast(HANDLE_STEP_MM - length)
            val start = if (handle == BimWallHandle.START) {
                BimPoint2(a.xMm - ux * growth, a.yMm - uy * growth)
            } else a
            val end = if (handle == BimWallHandle.END) BimPoint2(b.xMm + ux * growth, b.yMm + uy * growth) else b
            BimWallDrag(handle, start, end, length + growth, 0.0, 0.0)
        }
    )
}

/** Aplica lo arrastrado con la orden validada de siempre; se puede deshacer. */
fun BimEditorViewModel.dropWallHandle() {
    val drag = state.wallDrag ?: return
    state = state.copy(wallDrag = null)
    val (a, b) = state.selectedWallAxis() ?: return
    if (drag.handle == BimWallHandle.MIDDLE) {
        if (hypot(drag.moveX, drag.moveY) > 0.0) {
            val revision = state.document.revision
            moveSelectedWall(drag.moveX, drag.moveY)
            if (state.document.revision != revision) rememberWallMove(drag.moveX, drag.moveY)
        }
    } else if (drag.valueMm != a.distanceTo(b)) {
        setWallFaceLength(drag.valueMm, a.distanceTo(b), drag.handle == BimWallHandle.START)
    }
}

/** Abandona el arrastre sin cambiar nada. */
fun BimEditorViewModel.cancelWallHandle() {
    if (state.wallDrag != null) state = state.copy(wallDrag = null)
}

/** Desplaza el elemento seleccionado, desde una cota escrita a mano. */
fun BimEditorViewModel.moveSelectedElement(dxMm: Double, dyMm: Double) {
    val element = state.selectedElementId?.let(state.document::element) ?: return
    commitElement(element, BimElementPlacement.moved(element, dxMm, dyMm))
}
