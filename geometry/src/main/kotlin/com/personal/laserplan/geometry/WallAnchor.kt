package com.personal.laserplan.geometry

/**
 * Ancla de creación de una pared.
 *
 * Permite crear una pared sin volver a aplicar snapping sobre el punto:
 * las anclas de vértice existente reutilizan exactamente esa identidad y las
 * de punto nuevo se resuelven a un vértice existente dentro de la tolerancia
 * de identidad o crean uno nuevo en la misma transacción.
 */
sealed interface WallAnchor {
    data class ExistingVertex(val vertexId: GeometryId) : WallAnchor
    data class NewPoint(val position: Point2D) : WallAnchor
}

/**
 * Resultado de crear un rectángulo de forma atómica.
 */
data class RectangleResult(
    val vertexIds: List<GeometryId>,
    val wallIds: List<GeometryId>,
    val roomId: GeometryId?
)
