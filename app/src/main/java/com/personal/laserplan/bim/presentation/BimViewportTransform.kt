package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimPoint2
import kotlin.math.min

/**
 * Cámara de planta desacoplada del documento BIM.
 * Pan se expresa en píxeles, zoom es adimensional y el modelo permanece en mm.
 */
data class BimViewportTransform(
    val zoom: Double = 1.0,
    val panXpx: Double = 0.0,
    val panYpx: Double = 0.0
) {
    init {
        require(zoom.isFinite() && zoom in MIN_ZOOM..MAX_ZOOM)
        require(panXpx.isFinite() && panYpx.isFinite())
    }

    /** Escala de pantalla por milímetro para el tamaño actual del viewport. */
    fun scaleFor(widthPx: Double, heightPx: Double): Double {
        require(widthPx > 0.0 && heightPx > 0.0)
        return min(widthPx / BASE_WIDTH_MM, heightPx / BASE_HEIGHT_MM)
            .coerceAtLeast(MIN_BASE_SCALE) * zoom
    }

    /** Convierte un punto BIM a coordenadas locales del Canvas. */
    fun modelToScreen(point: BimPoint2, widthPx: Double, heightPx: Double): BimScreenPoint {
        val scale = scaleFor(widthPx, heightPx)
        return BimScreenPoint(
            widthPx / 2.0 + panXpx + point.xMm * scale,
            heightPx / 2.0 + panYpx - point.yMm * scale
        )
    }

    /** Convierte un toque local del Canvas al marco XY del documento. */
    fun screenToModel(xPx: Double, yPx: Double, widthPx: Double, heightPx: Double): BimPoint2 {
        val scale = scaleFor(widthPx, heightPx)
        return BimPoint2(
            (xPx - widthPx / 2.0 - panXpx) / scale,
            (heightPx / 2.0 + panYpx - yPx) / scale
        )
    }

    /** Aplica pan y zoom alrededor del centroide del gesto sin saltos del punto anclado. */
    fun transformed(
        zoomChange: Double,
        panXpx: Double,
        panYpx: Double,
        centroidXpx: Double,
        centroidYpx: Double
    ): BimViewportTransform {
        if (!zoomChange.isFinite() || zoomChange <= 0.0 ||
            !panXpx.isFinite() || !panYpx.isFinite() ||
            !centroidXpx.isFinite() || !centroidYpx.isFinite()
        ) return this
        val nextZoom = (zoom * zoomChange).coerceIn(MIN_ZOOM, MAX_ZOOM)
        val ratio = nextZoom / zoom
        return copy(
            zoom = nextZoom,
            panXpx = (centroidXpx - (centroidXpx - this.panXpx) * ratio + panXpx)
                .coerceIn(-MAX_PAN_PX, MAX_PAN_PX),
            panYpx = (centroidYpx - (centroidYpx - this.panYpx) * ratio + panYpx)
                .coerceIn(-MAX_PAN_PX, MAX_PAN_PX)
        )
    }

    companion object {
        /** True only while a Canvas has measurable dimensions for camera transforms. */
        fun hasRenderableArea(widthPx: Double, heightPx: Double): Boolean =
            widthPx.isFinite() && heightPx.isFinite() && widthPx > 0.0 && heightPx > 0.0

        const val MIN_ZOOM = 0.2
        const val MAX_ZOOM = 12.0
        private const val BASE_WIDTH_MM = 10_000.0
        private const val BASE_HEIGHT_MM = 8_000.0
        private const val MIN_BASE_SCALE = 0.0001
        private const val MAX_PAN_PX = 50_000.0

        /** Calcula una cámara centrada y ajustada a límites XY conocidos. */
        fun fitToBounds(
            minXmm: Double,
            minYmm: Double,
            maxXmm: Double,
            maxYmm: Double,
            widthPx: Double,
            heightPx: Double,
            paddingPx: Double
        ): BimViewportTransform {
            val values = listOf(minXmm, minYmm, maxXmm, maxYmm, widthPx, heightPx, paddingPx)
            if (values.any { !it.isFinite() } || maxXmm < minXmm || maxYmm < minYmm ||
                widthPx <= 0.0 || heightPx <= 0.0 || paddingPx < 0.0
            ) return BimViewportTransform()
            val availableWidth = widthPx - 2.0 * paddingPx
            val availableHeight = heightPx - 2.0 * paddingPx
            if (availableWidth <= 0.0 || availableHeight <= 0.0) return BimViewportTransform()
            val baseScale = min(widthPx / BASE_WIDTH_MM, heightPx / BASE_HEIGHT_MM)
                .coerceAtLeast(MIN_BASE_SCALE)
            val boundsWidth = (maxXmm - minXmm).coerceAtLeast(1.0)
            val boundsHeight = (maxYmm - minYmm).coerceAtLeast(1.0)
            val fitZoom = min(
                availableWidth / (boundsWidth * baseScale),
                availableHeight / (boundsHeight * baseScale)
            ).coerceIn(MIN_ZOOM, MAX_ZOOM)
            val fittedScale = baseScale * fitZoom
            val centerX = minXmm + (maxXmm - minXmm) / 2.0
            val centerY = minYmm + (maxYmm - minYmm) / 2.0
            return BimViewportTransform(
                zoom = fitZoom,
                panXpx = (-centerX * fittedScale).coerceIn(-MAX_PAN_PX, MAX_PAN_PX),
                panYpx = (centerY * fittedScale).coerceIn(-MAX_PAN_PX, MAX_PAN_PX)
            )
        }
    }
}

/** Coordenada de pantalla en píxeles, independiente de Android y Compose. */
data class BimScreenPoint(val xPx: Double, val yPx: Double)
