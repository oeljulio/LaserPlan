package com.personal.laserplan.geometry

/**
 * Elemento pared: tramo lineal con espesor, en milímetros.
 *
 * Una pared está definida por sus vértices de inicio y fin, un espesor
 * y un eje (segmento central). El eje es una representación derivada de
 * las posiciones de los vértices: su start coincide con la posición del
 * vértice inicial y su end con la posición del vértice final.
 *
 * Las caras LEFT y RIGHT se determinan por la normal izquierda del eje:
 * - LEFT está a la izquierda del vector start→end.
 * - RIGHT está a la derecha (opuesta a LEFT).
 *
 * Los huecos (WallOpeningElement) atraviesan el espesor completo de la pared
 * y están anclados a una cara mediante referenceFace.
 *
 * Las paredes son elementos topológicos: sus propiedades geométricas solo
 * pueden modificarse mediante operaciones de dominio (FloorPlan).
 */
data class WallElement(
    override val id: GeometryId,
    val startVertexId: GeometryId,
    val endVertexId: GeometryId,
    val thicknessMm: Double,
    val axis: Segment,
    /**
     * Altura libre de la pared en milímetros (propiedad de modelo, no derivada
     * de la geometría 2D). Se usa para futuros cálculos 3D y edición de
     * propiedades; por defecto 2600 mm.
     */
    val heightMm: Double = DEFAULT_WALL_HEIGHT_MM,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    override val levelId: LevelId = LevelId.DEFAULT,
    /** Material arquitectónico opcional; null significa sin material. */
    val materialId: MaterialId? = null
) : GeometryElement(id, layerId, visible, levelId) {

    init {
        require(startVertexId != endVertexId) {
            "Los vértices de inicio y fin no pueden ser el mismo (id=$startVertexId)"
        }
        require(thicknessMm > 0 && thicknessMm.isFinite()) {
            "El espesor debe ser positivo y finito: $thicknessMm mm"
        }
        require(heightMm > 0 && heightMm.isFinite()) {
            "La altura debe ser positiva y finita: $heightMm mm"
        }
        require(axis.length > 0) {
            "El eje debe tener longitud positiva: ${axis.length} mm"
        }
    }

    companion object {
        const val DEFAULT_WALL_HEIGHT_MM: Double = 2600.0
    }

    /**
     * Longitud del eje de la pared, en milímetros.
     */
    val lengthMm: Double get() = axis.length

    /**
     * Caja delimitadora alineada a los ejes, en milímetros.
     *
     * El bounds incluye el espesor de la pared: el AABB del eje expandido
     * por thicknessMm/2 en ambas direcciones (izquierda y derecha del eje).
     */
    override fun bounds(): BoundingBox {
        val cornerPoints = PlanGeometry.corners(this)
        val minX = cornerPoints.minOf { it.x }
        val maxX = cornerPoints.maxOf { it.x }
        val minY = cornerPoints.minOf { it.y }
        val maxY = cornerPoints.maxOf { it.y }
        
        return BoundingBox(Point2D(minX, minY), Point2D(maxX, maxY))
    }
}