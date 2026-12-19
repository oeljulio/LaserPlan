package com.personal.laserplan.geometry

/**
 * Elemento circular independiente y no topológico (p. ej. pilar o elemento
 * decorativo). No participa en paredes, huecos ni habitaciones.
 */
data class CircleElement(
    override val id: GeometryId,
    val center: Point2D,
    val radiusMm: Double,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    /** Relleno opcional; null (por defecto) significa sin relleno. */
    val fill: FillStyle? = null,
    override val levelId: LevelId = LevelId.DEFAULT
) : GeometryElement(id, layerId, visible, levelId), NonTopologicalElement {

    init {
        require(radiusMm > 0 && radiusMm.isFinite()) {
            "El radio debe ser positivo y finito: $radiusMm mm"
        }
    }

    override fun bounds(): BoundingBox = BoundingBox(
        Point2D(center.x - radiusMm, center.y - radiusMm),
        Point2D(center.x + radiusMm, center.y + radiusMm)
    )
}
