package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.geometry.Point2D

/**
 * Posición en píxeles de pantalla de una etiqueta flotante dentro del canvas.
 */
data class FloatingLabelBox(
    val leftPx: Float,
    val topPx: Float,
    val widthPx: Float,
    val heightPx: Float
)

/**
 * Calcula la posición estable del cuadro informativo del borrador de pared.
 *
 * La etiqueta se ancla al punto de inicio de la pared (estable durante todo el
 * arrastre) en lugar de seguir el punto medio del segmento, que cambia con cada
 * movimiento o salto de snapping. La caja se recorta siempre a los límites del
 * canvas con un margen, de modo que no sale de pantalla en bordes, rotaciones o
 * cambios de tamaño. No modifica el estado ni la geometría.
 */
object DraftInfoLabelPlacement {

    fun placeForWallDraft(
        wallStartWorld: Point2D?,
        viewport: Viewport,
        labelWidthPx: Float,
        labelHeightPx: Float,
        marginPx: Float,
        gapXPx: Float,
        gapYPx: Float
    ): FloatingLabelBox? {
        if (wallStartWorld == null) return null
        if (!labelWidthPx.isFinite() || !labelHeightPx.isFinite()) return null
        if (labelWidthPx < 0f || labelHeightPx < 0f) return null

        val anchor = viewport.worldToScreen(wallStartWorld)
        val canvasWidth = viewport.widthPx.toFloat().coerceAtLeast(0f)
        val canvasHeight = viewport.heightPx.toFloat().coerceAtLeast(0f)
        val margin = marginPx.coerceAtLeast(0f)
        val maxLeft = (canvasWidth - margin - labelWidthPx).coerceAtLeast(margin)
        val maxTop = (canvasHeight - margin - labelHeightPx).coerceAtLeast(margin)

        val preferredLeft = anchor.x.toFloat() + gapXPx
        val preferredTop = anchor.y.toFloat() - gapYPx - labelHeightPx
        val left = preferredLeft.coerceIn(margin, maxLeft)
        val top = preferredTop.coerceIn(margin, maxTop)
        return FloatingLabelBox(
            leftPx = left,
            topPx = top,
            widthPx = labelWidthPx,
            heightPx = labelHeightPx
        )
    }
}
