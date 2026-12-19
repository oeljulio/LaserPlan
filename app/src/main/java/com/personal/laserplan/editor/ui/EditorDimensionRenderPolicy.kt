package com.personal.laserplan.editor.ui

import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionResolution
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.DimensionResolver
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import java.util.Locale
import kotlin.math.atan2

/**
 * Estilo visual puro de una cota arquitectónica (sin dependencias Compose).
 */
data class DimensionRenderStyle(
    val lineColorArgb: Long,
    val lineWidthPx: Float,
    val extensionColorArgb: Long,
    val extensionWidthPx: Float,
    val textColorArgb: Long,
    val tickLengthPx: Float,
    val textHeightPx: Float,
    val dashed: Boolean
)

/**
 * Política de presentación de cotas: línea fina, texto encima, valor paralelo
 * a la línea, coma decimal y estado visual diferenciado para selección,
 * previsualización y anclas perdidas. No almacena ni recalcula medidas.
 */
object EditorDimensionRenderPolicy {

    /**
     * Cotas del snapshot en el orden estable de dibujo (ID ascendente).
     * Se calcula una vez por snapshot/revisión, fuera del bucle de render.
     */
    fun dimensionsInDrawOrder(
        elements: Map<GeometryId, GeometryElement>
    ): List<DimensionElement> = elements.values
        .filterIsInstance<DimensionElement>()
        .sortedBy { it.id.value }

    /**
     * Resoluciones de cota indexadas por ID para reutilizarlas entre frames
     * mientras el snapshot no cambie. Una cota en arrastre se resuelve aparte
     * porque su offset efectivo es el de previsualización.
     */
    fun resolveDimensions(
        elements: Map<GeometryId, GeometryElement>,
        dimensions: List<DimensionElement>
    ): Map<GeometryId, DimensionResolution> = dimensions.associate { dimension ->
        dimension.id to DimensionResolver.resolveDimension(dimension, elements)
    }

    private const val COLOR_NORMAL_LINE = 0xFF37474FL
    private const val COLOR_NORMAL_EXTENSION = 0xFF607D8BL
    private const val COLOR_NORMAL_TEXT = 0xFF263238L
    private const val COLOR_SELECTED = 0xFF1565C0L
    private const val COLOR_PREVIEW = 0xFF1565C0L
    private const val COLOR_UNRESOLVED = 0xFFD84315L
    private const val COLOR_ORPHAN_TEXT = 0xFFBF360CL

    fun style(
        selected: Boolean,
        unresolved: Boolean,
        preview: Boolean = false
    ): DimensionRenderStyle = when {
        unresolved -> DimensionRenderStyle(
            lineColorArgb = COLOR_UNRESOLVED,
            lineWidthPx = 1.4f,
            extensionColorArgb = COLOR_UNRESOLVED,
            extensionWidthPx = 1.0f,
            textColorArgb = COLOR_ORPHAN_TEXT,
            tickLengthPx = 7f,
            textHeightPx = 12f,
            dashed = true
        )
        preview -> DimensionRenderStyle(
            lineColorArgb = COLOR_PREVIEW,
            lineWidthPx = 1.2f,
            extensionColorArgb = COLOR_PREVIEW,
            extensionWidthPx = 1.0f,
            textColorArgb = COLOR_PREVIEW,
            tickLengthPx = 8f,
            textHeightPx = 12f,
            dashed = true
        )
        selected -> DimensionRenderStyle(
            lineColorArgb = COLOR_SELECTED,
            lineWidthPx = 2.0f,
            extensionColorArgb = COLOR_SELECTED,
            extensionWidthPx = 1.2f,
            textColorArgb = COLOR_SELECTED,
            tickLengthPx = 8f,
            textHeightPx = 12f,
            dashed = false
        )
        else -> DimensionRenderStyle(
            lineColorArgb = COLOR_NORMAL_LINE,
            lineWidthPx = 1.2f,
            extensionColorArgb = COLOR_NORMAL_EXTENSION,
            extensionWidthPx = 1.0f,
            textColorArgb = COLOR_NORMAL_TEXT,
            tickLengthPx = 8f,
            textHeightPx = 12f,
            dashed = false
        )
    }

    /**
     * Formatea un valor en mm con una cifra decimal usando el separador
     * decimal del locale recibido (por defecto el del sistema).
     */
    fun formatValueMm(
        valueMm: Double,
        locale: Locale = Locale.getDefault()
    ): String = String.format(locale, "%.1f", valueMm)

    /**
     * Etiqueta visible de la cota. Una cota huérfana/inválida nunca inventa
     * un valor numérico. Las etiquetas de estado se reciben localizadas desde
     * la capa de UI para no duplicar textos en el código puro.
     */
    fun label(
        resolution: DimensionResolution,
        orphanLabel: String,
        degenerateLabel: String,
        locale: Locale = Locale.getDefault()
    ): String {
        if (resolution.status != DimensionResolutionStatus.OK) {
            val reason = resolution.reason.orEmpty().lowercase()
            return if (reason.contains("degenerad")) {
                degenerateLabel
            } else {
                orphanLabel
            }
        }
        val value = resolution.valueMm ?: return orphanLabel
        return formatValueMm(value, locale)
    }

    /**
     * Ángulo legible del texto paralelo a la línea de cota a partir del vector
     * de pantalla (dx, dy). Normaliza a (-90, 90] para leerse desde abajo.
     */
    fun readableTextAngleDegrees(dx: Double, dy: Double): Float {
        if (!dx.isFinite() || !dy.isFinite() || (dx == 0.0 && dy == 0.0)) return 0f
        var angle = Math.toDegrees(atan2(dy, dx))
        while (angle > 90.0) angle -= 180.0
        while (angle <= -90.0) angle += 180.0
        return angle.toFloat()
    }
}
