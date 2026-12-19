package com.personal.laserplan.geometry

/**
 * Elemento vértice: punto de anclaje de una pared, en milímetros.
 *
 * Los vértices son elementos topológicos: forman parte de la estructura
 * de paredes y habitaciones. No se pueden modificar sus propiedades geométricas
 * mediante updateMetadata(); deben usarse operaciones de dominio (FloorPlan).
 */
data class VertexElement(
    override val id: GeometryId,
    val position: Point2D,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    override val levelId: LevelId = LevelId.DEFAULT
) : GeometryElement(id, layerId, visible, levelId) {

    override fun bounds(): BoundingBox = BoundingBox(position, position)
}