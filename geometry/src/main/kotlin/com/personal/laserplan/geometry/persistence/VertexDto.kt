package com.personal.laserplan.geometry.persistence

/**
 * DTO para un vértice del plano.
 *
 * Un vértice es un punto de anclaje de una pared.
 */
data class VertexDto(
    val id: String,
    val xMm: Double,
    val yMm: Double,
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default"
)