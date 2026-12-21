package com.personal.laserplan.editor.graphics

import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialPattern
import com.personal.laserplan.geometry.WallCutGeometry

/**
 * Métricas de pantalla para convertir tokens semánticos dp/sp a píxeles.
 * Densidad o fontScale no finitos o <= 0 se sanean a 1.0 de forma determinista.
 * No es estado de modelo ni se persiste.
 */
data class ScreenMetrics(
    val densityPxPerDp: Double = 1.0,
    val fontScale: Double = 1.0
) {
    val safeDensityPxPerDp: Double =
        if (densityPxPerDp.isFinite() && densityPxPerDp > 0.0) densityPxPerDp else 1.0

    val safeFontScale: Double =
        if (fontScale.isFinite() && fontScale > 0.0) fontScale else 1.0

    fun dpToPx(dp: Double): Double = dp * safeDensityPxPerDp

    fun spToPx(sp: Double): Double = sp * safeDensityPxPerDp * safeFontScale

    companion object {
        val DEFAULT = ScreenMetrics(1.0, 1.0)
    }
}

/**
 * Roles gráficos con tokens cuantitativos aprobados (T1/D-L1).
 * [LAYER_DEFAULT] representa geometría genérica/fallback con la fórmula
 * `clamp((lineWidthMm / 0.25) * 1.0, 0.75, 4.0)`.
 */
enum class GraphicsRole {
    CUT_HEAVY,
    OBJECT_MEDIUM,
    ANNOTATION_FINE,
    AUX_FINE,
    GRID,
    HIDDEN_ABOVE,
    PREVIEW,
    FALLBACK_DIAG,
    SELECTION,
    GRIP,
    TEXT_ROOM_LABEL,
    TEXT_LABEL,
    TEXT_DIMENSION,
    HATCH_SCREEN,
    MATERIAL_NONE_TINT,
    ROOM_FILL,
    WALL_POCHE,
    LAYER_DEFAULT
}

enum class LinePattern {
    CONTINUOUS,
    DASHED,
    CHAIN,
    PATTERN
}

enum class GraphicState {
    NORMAL,
    SELECTED,
    PREVIEW,
    FALLBACK,
    LOCKED
}

object GraphicsPalette {
    const val PAPER: Long = 0xFFFFFFFFL
    const val INK: Long = 0xFF263238L
    const val INK_SECONDARY: Long = 0xFF546E7AL
    const val CUT_FILL_NEUTRAL: Long = 0xFFDDE3E6L
    const val ROOM_FILL: Long = 0x148AB4F5L
    const val GRID: Long = 0xFFE0E0E0L
    const val SELECTION: Long = 0xFF1565C0L
    const val DIMENSION: Long = 0xFF37474FL
    const val WARNING_TEXT: Long = 0xFFBF360CL
    const val FALLBACK: Long = 0xFFD32F2FL
    const val ROOM_LABEL: Long = 0xFF1A237EL
    const val MATERIAL_NONE_TINT_ALPHA: Int = 0x40
}

data class GraphicToken(
    val strokeDp: Double,
    val paperStrokeMm: Double,
    val linePattern: LinePattern,
    val dashDp: List<Double> = emptyList(),
    val paperDashMm: List<Double> = emptyList(),
    val defaultColorArgb: Long,
    val printEnabled: Boolean = true,
    val textSp: Double? = null,
    val textPaperMm: Double? = null,
    val textBold: Boolean = false,
    val gripRadiusDp: Double? = null,
    val hatchStepDp: Double? = null,
    val hatchStrokeDp: Double? = null,
    val hatchStepPaperMm: Double? = null,
    val hatchStrokePaperMm: Double? = null
)

object GraphicsTokens {
    const val GENERIC_LAYER_BASE_WIDTH_MM: Double = 0.25
    const val GENERIC_MIN_STROKE_DP: Double = 0.75
    const val GENERIC_MAX_STROKE_DP: Double = 4.0
    const val GENERIC_DEFAULT_STROKE_DP: Double = 1.0

    private val tokens: Map<GraphicsRole, GraphicToken> = mapOf(
        GraphicsRole.CUT_HEAVY to GraphicToken(
            strokeDp = 2.0,
            paperStrokeMm = 0.50,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK
        ),
        GraphicsRole.OBJECT_MEDIUM to GraphicToken(
            strokeDp = 1.5,
            paperStrokeMm = 0.35,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK
        ),
        GraphicsRole.ANNOTATION_FINE to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK_SECONDARY
        ),
        GraphicsRole.AUX_FINE to GraphicToken(
            strokeDp = 0.75,
            paperStrokeMm = 0.13,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK_SECONDARY
        ),
        GraphicsRole.GRID to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.0,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.GRID,
            printEnabled = false
        ),
        GraphicsRole.HIDDEN_ABOVE to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.25,
            linePattern = LinePattern.DASHED,
            dashDp = listOf(4.0, 3.0),
            paperDashMm = listOf(1.0, 0.75),
            defaultColorArgb = GraphicsPalette.INK_SECONDARY
        ),
        GraphicsRole.PREVIEW to GraphicToken(
            strokeDp = 1.5,
            paperStrokeMm = 0.25,
            linePattern = LinePattern.DASHED,
            dashDp = listOf(6.0, 4.0),
            paperDashMm = listOf(1.5, 1.0),
            defaultColorArgb = GraphicsPalette.SELECTION,
            printEnabled = false
        ),
        GraphicsRole.FALLBACK_DIAG to GraphicToken(
            strokeDp = 2.0,
            paperStrokeMm = 0.35,
            linePattern = LinePattern.DASHED,
            dashDp = listOf(6.0, 4.0),
            paperDashMm = listOf(1.5, 1.0),
            defaultColorArgb = GraphicsPalette.FALLBACK,
            printEnabled = false
        ),
        GraphicsRole.SELECTION to GraphicToken(
            strokeDp = 2.5,
            paperStrokeMm = 0.0,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.SELECTION,
            printEnabled = false
        ),
        GraphicsRole.GRIP to GraphicToken(
            strokeDp = 1.5,
            paperStrokeMm = 0.0,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.SELECTION,
            printEnabled = false,
            gripRadiusDp = 6.0
        ),
        GraphicsRole.TEXT_ROOM_LABEL to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.ROOM_LABEL,
            textSp = 14.0,
            textPaperMm = 5.0,
            textBold = true
        ),
        GraphicsRole.TEXT_LABEL to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK,
            textSp = 11.0,
            textPaperMm = 3.0
        ),
        GraphicsRole.TEXT_DIMENSION to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.DIMENSION,
            textSp = 11.0,
            textPaperMm = 2.5
        ),
        GraphicsRole.HATCH_SCREEN to GraphicToken(
            strokeDp = 0.75,
            paperStrokeMm = 0.13,
            linePattern = LinePattern.PATTERN,
            defaultColorArgb = GraphicsPalette.INK_SECONDARY,
            hatchStepDp = 8.0,
            hatchStrokeDp = 0.75,
            hatchStepPaperMm = 2.0,
            hatchStrokePaperMm = 0.13
        ),
        GraphicsRole.MATERIAL_NONE_TINT to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK_SECONDARY
        ),
        GraphicsRole.ROOM_FILL to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.ROOM_FILL
        ),
        GraphicsRole.WALL_POCHE to GraphicToken(
            strokeDp = 1.0,
            paperStrokeMm = 0.18,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.CUT_FILL_NEUTRAL
        ),
        GraphicsRole.LAYER_DEFAULT to GraphicToken(
            strokeDp = GENERIC_DEFAULT_STROKE_DP,
            paperStrokeMm = GENERIC_LAYER_BASE_WIDTH_MM,
            linePattern = LinePattern.CONTINUOUS,
            defaultColorArgb = GraphicsPalette.INK
        )
    )

    fun tokenFor(role: GraphicsRole): GraphicToken =
        tokens.getValue(role)

    /**
     * Contrato D-L1/T5 para geometría genérica o fallback sin rol
     * arquitectónico. Sin capa devuelve 1.0 dp; con capa aplica
     * `clamp((lineWidthMm / 0.25) * 1.0, 0.75, 4.0)`.
     */
    fun genericStrokeDp(layer: LayerElement?): Double {
        if (layer == null) return GENERIC_DEFAULT_STROKE_DP
        val width = layer.lineWidthMm
        if (!width.isFinite() || width <= 0.0) return GENERIC_DEFAULT_STROKE_DP
        val raw = (width / GENERIC_LAYER_BASE_WIDTH_MM) * 1.0
        return raw.coerceIn(GENERIC_MIN_STROKE_DP, GENERIC_MAX_STROKE_DP)
    }

    /**
     * Relación de documento `paperMm = modelMm / S`. [scaleDenominator] debe
     * ser finito y positivo.
     */
    fun paperLengthMm(modelMm: Double, scaleDenominator: Double): Double {
        require(modelMm.isFinite()) { "La longitud de modelo debe ser finita" }
        require(scaleDenominator.isFinite() && scaleDenominator > 0.0) {
            "El denominador de escala debe ser positivo y finito"
        }
        return modelMm / scaleDenominator
    }

    /**
     * Valida y devuelve un trazo en dp positivo y finito. Los valores nulos,
     * no finitos o <= 0 se rechazan.
     */
    fun requirePositiveStrokeDp(strokeDp: Double): Double {
        require(strokeDp.isFinite() && strokeDp > 0.0) {
            "El ancho de trazo debe ser positivo y finito en dp: $strokeDp"
        }
        return strokeDp
    }
}

/**
 * Estilo gráfico semántico resuelto, con valores de pantalla (dp/sp y px
 * derivados de [ScreenMetrics]) y de papel (mm). Los estados de interacción
 * (selección/preview/fallback) se resuelven como overlay no imprimible.
 */
data class GraphicStyle(
    val role: GraphicsRole,
    val colorArgb: Long,
    val strokeDp: Double,
    val strokePx: Double,
    val paperStrokeMm: Double,
    val linePattern: LinePattern,
    val dashDp: List<Double>,
    val dashPx: List<Double>,
    val paperDashMm: List<Double>,
    val fillArgb: Long? = null,
    val fillTintArgb: Long? = null,
    val materialColorArgb: Long? = null,
    val materialPattern: MaterialPattern? = null,
    val hatchStepDp: Double? = null,
    val hatchStrokeDp: Double? = null,
    val hatchStepPx: Double? = null,
    val hatchStrokePx: Double? = null,
    val hatchStepPaperMm: Double? = null,
    val hatchStrokePaperMm: Double? = null,
    val textSp: Double? = null,
    val textPx: Double? = null,
    val textPaperMm: Double? = null,
    val textBold: Boolean = false,
    val gripRadiusDp: Double? = null,
    val gripRadiusPx: Double? = null,
    val printEnabled: Boolean = true,
    val overlay: Boolean = false,
    val locked: Boolean = false
)

/**
 * Resolutor puro de estilos (T1/T5), sin estado y sin dependencias Android.
 *
 * Precedencia: visibilidad/bloqueo (ElementStylePolicy) -> rol arquitectónico
 * frente a genérico (D-L1) -> material en relleno/hoja/marco -> capa
 * (color/printEnabled/lineWidthMm genérico) -> tema.
 */
object GraphicStyleResolver {

    fun resolve(
        role: GraphicsRole,
        layer: LayerElement? = null,
        material: MaterialElement? = null,
        state: GraphicState = GraphicState.NORMAL,
        metrics: ScreenMetrics = ScreenMetrics.DEFAULT
    ): GraphicStyle {
        val token = GraphicsTokens.tokenFor(role)
        val base = buildBase(role, token, layer, material, metrics)
        return when (state) {
            GraphicState.NORMAL -> base
            GraphicState.LOCKED -> base.copy(locked = true)
            GraphicState.SELECTED -> applyOverlay(
                base = base,
                overlayRole = GraphicsRole.SELECTION,
                metrics = metrics
            )
            GraphicState.PREVIEW -> applyOverlay(
                base = base,
                overlayRole = GraphicsRole.PREVIEW,
                metrics = metrics
            )
            GraphicState.FALLBACK -> applyOverlay(
                base = base,
                overlayRole = GraphicsRole.FALLBACK_DIAG,
                metrics = metrics
            )
        }
    }

    private fun buildBase(
        role: GraphicsRole,
        token: GraphicToken,
        layer: LayerElement?,
        material: MaterialElement?,
        metrics: ScreenMetrics
    ): GraphicStyle {
        val layerColorRoles = setOf(
            GraphicsRole.CUT_HEAVY,
            GraphicsRole.ANNOTATION_FINE,
            GraphicsRole.AUX_FINE,
            GraphicsRole.HIDDEN_ABOVE,
            GraphicsRole.TEXT_LABEL
        )
        val color = when (role) {
            GraphicsRole.LAYER_DEFAULT -> layer?.colorArgb ?: token.defaultColorArgb
            GraphicsRole.WALL_POCHE -> GraphicsPalette.CUT_FILL_NEUTRAL
            GraphicsRole.ROOM_FILL -> GraphicsPalette.ROOM_FILL
            GraphicsRole.MATERIAL_NONE_TINT ->
                material?.let { alphaTint(it.colorArgb) } ?: token.defaultColorArgb
            GraphicsRole.HATCH_SCREEN -> material?.colorArgb ?: token.defaultColorArgb
            GraphicsRole.OBJECT_MEDIUM ->
                material?.colorArgb ?: layer?.colorArgb ?: token.defaultColorArgb
            else -> if (role in layerColorRoles) {
                layer?.colorArgb ?: token.defaultColorArgb
            } else {
                token.defaultColorArgb
            }
        }
        val strokeDp = if (role == GraphicsRole.LAYER_DEFAULT) {
            GraphicsTokens.genericStrokeDp(layer)
        } else {
            GraphicsTokens.requirePositiveStrokeDp(token.strokeDp)
        }
        val paperStroke = if (role == GraphicsRole.LAYER_DEFAULT) {
            layer?.lineWidthMm?.takeIf { it.isFinite() && it > 0.0 }
                ?: GraphicsTokens.GENERIC_LAYER_BASE_WIDTH_MM
        } else {
            token.paperStrokeMm
        }
        val printEnabled = token.printEnabled && (layer?.printEnabled ?: true)

        var fillArgb: Long? = null
        var fillTintArgb: Long? = null
        var materialColorArgb: Long? = null
        var materialPattern: MaterialPattern? = null
        var hatchStepDp: Double? = null
        var hatchStrokeDp: Double? = null
        var hatchStepPaper: Double? = null
        var hatchStrokePaper: Double? = null

        when (role) {
            GraphicsRole.WALL_POCHE -> {
                fillArgb = GraphicsPalette.CUT_FILL_NEUTRAL
                if (material != null) {
                    materialColorArgb = material.colorArgb
                    materialPattern = material.pattern
                    when (material.pattern) {
                        MaterialPattern.NONE -> {
                            fillTintArgb = alphaTint(material.colorArgb)
                        }
                        MaterialPattern.SOLID -> {
                            fillArgb = material.colorArgb
                        }
                        MaterialPattern.DIAGONAL_HATCH,
                        MaterialPattern.CROSS_HATCH,
                        MaterialPattern.DOTS -> {
                            val hatch = GraphicsTokens.tokenFor(GraphicsRole.HATCH_SCREEN)
                            hatchStepDp = hatch.hatchStepDp
                            hatchStrokeDp = hatch.hatchStrokeDp
                            hatchStepPaper = hatch.hatchStepPaperMm
                            hatchStrokePaper = hatch.hatchStrokePaperMm
                        }
                    }
                }
            }

            GraphicsRole.MATERIAL_NONE_TINT -> {
                fillArgb = GraphicsPalette.CUT_FILL_NEUTRAL
                if (material != null) {
                    materialColorArgb = material.colorArgb
                    materialPattern = MaterialPattern.NONE
                    fillTintArgb = alphaTint(material.colorArgb)
                }
            }

            GraphicsRole.ROOM_FILL -> {
                fillArgb = GraphicsPalette.ROOM_FILL
            }

            GraphicsRole.HATCH_SCREEN -> {
                materialColorArgb = material?.colorArgb
                materialPattern = material?.pattern
                hatchStepDp = token.hatchStepDp
                hatchStrokeDp = token.hatchStrokeDp
                hatchStepPaper = token.hatchStepPaperMm
                hatchStrokePaper = token.hatchStrokePaperMm
            }

            else -> {
                if (material != null) {
                    materialColorArgb = material.colorArgb
                    materialPattern = material.pattern
                }
            }
        }

        val textSp = token.textSp
        return GraphicStyle(
            role = role,
            colorArgb = color,
            strokeDp = strokeDp,
            strokePx = metrics.dpToPx(strokeDp),
            paperStrokeMm = paperStroke,
            linePattern = token.linePattern,
            dashDp = token.dashDp,
            dashPx = token.dashDp.map { metrics.dpToPx(it) },
            paperDashMm = token.paperDashMm,
            fillArgb = fillArgb,
            fillTintArgb = fillTintArgb,
            materialColorArgb = materialColorArgb,
            materialPattern = materialPattern,
            hatchStepDp = hatchStepDp,
            hatchStrokeDp = hatchStrokeDp,
            hatchStepPx = hatchStepDp?.let { metrics.dpToPx(it) },
            hatchStrokePx = hatchStrokeDp?.let { metrics.dpToPx(it) },
            hatchStepPaperMm = hatchStepPaper,
            hatchStrokePaperMm = hatchStrokePaper,
            textSp = textSp,
            textPx = textSp?.let { metrics.spToPx(it) },
            textPaperMm = token.textPaperMm,
            textBold = token.textBold,
            gripRadiusDp = token.gripRadiusDp,
            gripRadiusPx = token.gripRadiusDp?.let { metrics.dpToPx(it) },
            printEnabled = printEnabled,
            overlay = false,
            locked = false
        )
    }

    private fun applyOverlay(
        base: GraphicStyle,
        overlayRole: GraphicsRole,
        metrics: ScreenMetrics
    ): GraphicStyle {
        val token = GraphicsTokens.tokenFor(overlayRole)
        val strokeDp = GraphicsTokens.requirePositiveStrokeDp(token.strokeDp)
        return base.copy(
            colorArgb = token.defaultColorArgb,
            strokeDp = strokeDp,
            strokePx = metrics.dpToPx(strokeDp),
            paperStrokeMm = token.paperStrokeMm,
            linePattern = token.linePattern,
            dashDp = token.dashDp,
            dashPx = token.dashDp.map { metrics.dpToPx(it) },
            paperDashMm = token.paperDashMm,
            printEnabled = false,
            overlay = true,
            locked = false
        )
    }

    private fun alphaTint(colorArgb: Long): Long =
        (colorArgb and 0x00FFFFFFL) or
            (GraphicsPalette.MATERIAL_NONE_TINT_ALPHA.toLong() shl 24)
}

/**
 * Orden visual contractual de composición (de atrás hacia delante) para el
 * render derivado. La máscara y la rejilla no se exportan ni persisten.
 */
enum class ArchitecturalRenderLayer {
    PAPER_BACKGROUND,
    ROOM_FILLS,
    OPENING_VOID_MASKS,
    GRID,
    WALL_FILL_AND_CUT_CONTOUR,
    OPENING_SYMBOLS,
    GENERIC_PRIMITIVES,
    DIMENSIONS_AND_LABELS,
    INTERACTION_OVERLAYS
}

object ArchitecturalDrawOrder {
    val layers: List<ArchitecturalRenderLayer> = listOf(
        ArchitecturalRenderLayer.PAPER_BACKGROUND,
        ArchitecturalRenderLayer.ROOM_FILLS,
        ArchitecturalRenderLayer.OPENING_VOID_MASKS,
        ArchitecturalRenderLayer.GRID,
        ArchitecturalRenderLayer.WALL_FILL_AND_CUT_CONTOUR,
        ArchitecturalRenderLayer.OPENING_SYMBOLS,
        ArchitecturalRenderLayer.GENERIC_PRIMITIVES,
        ArchitecturalRenderLayer.DIMENSIONS_AND_LABELS,
        ArchitecturalRenderLayer.INTERACTION_OVERLAYS
    )

    fun orderOf(layer: ArchitecturalRenderLayer): Int = layers.indexOf(layer)
}

/**
 * Regla de relleno (winding) de los perfiles de pared.
 *
 * En fallback los perfiles crudos de paredes adyacentes se solapan en las
 * uniones (p. ej. L/T); con `EVEN_ODD` la zona de solape tendría paridad par y
 * quedaría sin rellenar, creando huecos en el diagnóstico. El fallback usa
 * `NON_ZERO` para rellenar la unión de perfiles sin huecos. La vista recortada
 * normal conserva `EVEN_ODD` para multipolígonos propietarios con agujeros.
 */
enum class WallFillRule {
    EVEN_ODD,
    NON_ZERO
}

object WallFillPolicy {
    fun ruleFor(cutGeometry: WallCutGeometry): WallFillRule =
        if (cutGeometry.isFallback) WallFillRule.NON_ZERO else WallFillRule.EVEN_ODD

    fun ruleFor(isFallback: Boolean): WallFillRule =
        if (isFallback) WallFillRule.NON_ZERO else WallFillRule.EVEN_ODD
}
