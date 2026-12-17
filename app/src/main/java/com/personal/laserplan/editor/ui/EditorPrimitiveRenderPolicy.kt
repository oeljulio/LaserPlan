package com.personal.laserplan.editor.ui

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.RectangleElement

/**
 * Estilo de presentación derivado para primitivas geométricas independientes.
 *
 * El contorno siempre está presente; el relleno solo se dibuja cuando el
 * elemento tiene `fill != null`. Las primitivas en borrador usan relleno nulo.
 */
internal data class PrimitiveRenderStyle(
    val strokeColorArgb: Long,
    val strokeWidthPx: Float,
    val fillColorArgb: Long?
)

internal fun rectangleRenderStyle(element: RectangleElement): PrimitiveRenderStyle =
    PrimitiveRenderStyle(
        strokeColorArgb = 0xFF5D4037L,
        strokeWidthPx = 2.5f,
        fillColorArgb = element.fill?.colorArgb
    )

internal fun circleRenderStyle(element: CircleElement): PrimitiveRenderStyle =
    PrimitiveRenderStyle(
        strokeColorArgb = 0xFF607D8BL,
        strokeWidthPx = 2f,
        fillColorArgb = element.fill?.colorArgb
    )

internal fun draftPrimitiveRenderStyle(): PrimitiveRenderStyle =
    PrimitiveRenderStyle(
        strokeColorArgb = 0xFF00838FL,
        strokeWidthPx = 2f,
        fillColorArgb = null
    )
