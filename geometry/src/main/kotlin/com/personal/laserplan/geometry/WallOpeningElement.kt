package com.personal.laserplan.geometry

/**
 * Tipo de hueco en una pared.
 */
enum class OpeningType { DOOR, WINDOW, PASSAGE }

/**
 * Elemento hueco: apertura en una pared (puerta, ventana, paso), en milímetros.
 *
 * Un hueco está anclado a una pared y atraviesa su espesor completo.
 * Su posición se define por:
 * - offsetFromStartMm: distancia desde el vértice inicial de la pared al borde inicial del hueco.
 * - widthMm: ancho del hueco a lo largo del eje de la pared.
 * - heightMm: altura del hueco (para cálculos futuros 3D).
 * - referenceFace: cara de referencia para el anclaje del símbolo o etiqueta.
 *
 * El placement es un segmento derivado que representa el tramo del eje ocupado
 * por el hueco: [offset, offset+width].
 *
 * Los huecos son elementos topológicos: sus propiedades geométricas solo
 * pueden modificarse mediante operaciones de dominio (FloorPlan).
 */
data class WallOpeningElement(
    override val id: GeometryId,
    val wallId: GeometryId,
    val type: OpeningType,
    val offsetFromStartMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val referenceFace: WallFace,
    val placement: Segment,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    override val levelId: LevelId = LevelId.DEFAULT,
    /** Material arquitectónico opcional; null significa sin material. */
    val materialId: MaterialId? = null,
    /**
     * Profundidad del marco de ventana en mm, medida desde cada cara de la
     * pared hacia el eje. Solo se admite en [OpeningType.WINDOW]; `null`
     * representa una ventana legacy sin marco (símbolo simplificado). Su
     * rango válido `0 < frameDepthMm < espesor/2` se valida contra la pared
     * en `FloorPlan.validatePlan`.
     */
    val frameDepthMm: Double? = null
) : GeometryElement(id, layerId, visible, levelId) {

    init {
        require(widthMm > 0 && widthMm.isFinite()) {
            "El ancho debe ser positivo y finito: $widthMm mm"
        }
        require(heightMm > 0 && heightMm.isFinite()) {
            "La altura debe ser positiva y finita: $heightMm mm"
        }
        require(offsetFromStartMm >= 0 && offsetFromStartMm.isFinite()) {
            "El offset debe ser no negativo y finito: $offsetFromStartMm mm"
        }
        require(placement.length == widthMm || kotlin.math.abs(placement.length - widthMm) < 1e-9) {
            "La longitud del placement (${placement.length}) debe coincidir con el ancho ($widthMm)"
        }
        require(frameDepthMm == null || (frameDepthMm.isFinite() && frameDepthMm > 0.0)) {
            "La profundidad de marco debe ser positiva y finita: $frameDepthMm mm"
        }
    }

    /**
     * Caja delimitadora alineada a los ejes, en milímetros.
     *
     * El bounds es el AABB del placement (sin espesor). El renderizado
     * futuro puede expandir este bounds según la cara de referencia.
     */
    override fun bounds(): BoundingBox = PlanGeometry.polygonBounds(listOf(placement.start, placement.end))
}