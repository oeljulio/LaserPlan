package com.personal.laserplan.geometry

/**
 * Primitiva geométrica independiente: rectángulo alineado a los ejes definido
 * por dos esquinas opuestas, en milímetros.
 *
 * No participa en topología, paredes, huecos ni habitaciones. Es la primitiva
 * de la categoría Dibujar; nunca crea `WallElement` automáticamente.
 */
data class RectangleElement(
    override val id: GeometryId,
    val cornerA: Point2D,
    val cornerB: Point2D,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    /** Relleno opcional; null (por defecto) significa sin relleno. */
    val fill: FillStyle? = null,
    override val levelId: LevelId = LevelId.DEFAULT
) : GeometryElement(id, layerId, visible, levelId), NonTopologicalElement {

    val minX: Double get() = kotlin.math.min(cornerA.x, cornerB.x)
    val maxX: Double get() = kotlin.math.max(cornerA.x, cornerB.x)
    val minY: Double get() = kotlin.math.min(cornerA.y, cornerB.y)
    val maxY: Double get() = kotlin.math.max(cornerA.y, cornerB.y)
    val widthMm: Double get() = maxX - minX
    val heightMm: Double get() = maxY - minY

    init {
        require(
            widthMm > GeometryTolerances.GEOMETRIC_EPSILON &&
                heightMm > GeometryTolerances.GEOMETRIC_EPSILON
        ) {
            "El rectángulo geométrico es degenerado: ancho=$widthMm mm, alto=$heightMm mm"
        }
    }

    /** Esquinas en orden antihorario: inferior izquierda, inferior derecha, superior derecha, superior izquierda. */
    fun corners(): List<Point2D> = listOf(
        Point2D(minX, minY),
        Point2D(maxX, minY),
        Point2D(maxX, maxY),
        Point2D(minX, maxY)
    )

    fun areaMm2(): Double = widthMm * heightMm

    fun perimeterMm(): Double = 2.0 * (widthMm + heightMm)

    override fun bounds(): BoundingBox = BoundingBox(
        Point2D(minX, minY),
        Point2D(maxX, maxY)
    )
}
