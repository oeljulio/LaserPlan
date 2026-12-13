package com.personal.laserplan.geometry

/**
 * Elemento punto: una ubicación única en el plano, en milímetros.
 * No participa en topología; sus metadatos pueden modificarse con updateMetadata().
 */
data class PointElement(
    override val id: GeometryId,
    val position: Point2D,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true
) : GeometryElement(id, layerId, visible), NonTopologicalElement {

    override fun bounds(): BoundingBox = BoundingBox(position, position)
}
