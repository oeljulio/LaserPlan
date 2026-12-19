package com.personal.laserplan.geometry

/**
 * Elemento geométrico base: fuente de verdad para 2D y futuro 3D.
 *
 * Todo elemento tiene una identidad estable, una capa opcional y un estado
 * de visibilidad. La geometría concreta (punto, segmento, etc.) se modela
 * en subclases.
 */
sealed class GeometryElement(
    open val id: GeometryId,
    open val layerId: LayerId?,
    open val visible: Boolean,
    open val levelId: LevelId = LevelId.DEFAULT
) {

    /**
     * Caja delimitadora alineada a los ejes, en milímetros.
     */
    abstract fun bounds(): BoundingBox
}

/**
 * Interfaz de marcador para elementos que NO participan en topología
 * y por tanto pueden modificarse mediante updateMetadata() de forma segura.
 * Las entidades topológicas (Vertex, Wall, RoomElement, WallOpening, etc.)
 * NO deben implementar esta interfaz.
 */
interface NonTopologicalElement
