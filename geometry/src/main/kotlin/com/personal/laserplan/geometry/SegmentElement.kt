package com.personal.laserplan.geometry

/**
 * Elemento segmento: un tramo de línea entre dos puntos, en milímetros.
 *
 * Reutiliza [Segment] para no duplicar cálculos geométricos.
 * No participa en topología; sus metadatos pueden modificarse con updateMetadata().
 */
data class SegmentElement(
    override val id: GeometryId,
    val segment: Segment,
    override val layerId: LayerId? = null,
    override val visible: Boolean = true,
    override val levelId: LevelId = LevelId.DEFAULT
) : GeometryElement(id, layerId, visible, levelId), NonTopologicalElement {

    override fun bounds(): BoundingBox =
        BoundingBox(
            Point2D(
                kotlin.math.min(segment.start.x, segment.end.x),
                kotlin.math.min(segment.start.y, segment.end.y)
            ),
            Point2D(
                kotlin.math.max(segment.start.x, segment.end.x),
                kotlin.math.max(segment.start.y, segment.end.y)
            )
        )
}
