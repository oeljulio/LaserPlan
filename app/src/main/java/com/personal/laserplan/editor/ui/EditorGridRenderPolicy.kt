package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.Viewport
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Política pura de generación de líneas de rejilla para el render del Canvas.
 *
 * Mantiene el cálculo separado del dibujo para poder verificar en JVM que el
 * estado de rejilla llega efectivamente al renderer y que al desactivarla no
 * se generan líneas. Conserva la histeresis visual existente: si el paso en
 * pantalla es menor que 24 px se duplica el paso en milímetros hasta 1000 mm.
 */
internal object EditorGridRenderPolicy {
    const val MIN_STEP_PX: Double = 24.0
    private const val MAX_BASE_STEP_MM: Double = 1000.0

    data class GridWorldLines(
        val verticalX: List<Double>,
        val horizontalY: List<Double>
    )

    fun lines(
        viewport: Viewport,
        gridMm: Double,
        gridEnabled: Boolean
    ): GridWorldLines {
        if (!gridEnabled) return GridWorldLines(emptyList(), emptyList())
        if (!gridMm.isFinite() || gridMm <= 0.0) {
            return GridWorldLines(emptyList(), emptyList())
        }

        var stepMm = gridMm
        var stepPx = viewport.scalePxPerMm * stepMm
        while (stepPx < MIN_STEP_PX && stepMm < MAX_BASE_STEP_MM) {
            stepMm *= 2.0
            stepPx = viewport.scalePxPerMm * stepMm
        }

        val stepLong = stepMm.toLong()
        if (stepLong <= 0L) return GridWorldLines(emptyList(), emptyList())

        val bounds = viewport.visibleWorldBounds()
        val startX = (bounds.min.x / stepMm).roundToLong() * stepMm
        val startY = (bounds.min.y / stepMm).roundToLong() * stepMm
        val endX = max(startX, (bounds.max.x / stepMm).roundToLong() * stepMm)
        val endY = max(startY, (bounds.max.y / stepMm).roundToLong() * stepMm)

        val vertical = buildList {
            for (x in startX.toLong()..endX.toLong() step stepLong) {
                add(x.toDouble())
            }
        }
        val horizontal = buildList {
            for (y in startY.toLong()..endY.toLong() step stepLong) {
                add(y.toDouble())
            }
        }
        return GridWorldLines(verticalX = vertical, horizontalY = horizontal)
    }
}
