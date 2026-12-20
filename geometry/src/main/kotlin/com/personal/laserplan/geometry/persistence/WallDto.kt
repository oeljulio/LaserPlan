package com.personal.laserplan.geometry.persistence

/**
 * DTO para una pared del plano.
 *
 * Una pared está definida por sus vértices de inicio y fin, un espesor y una altura.
 * El eje se recalcula a partir de las posiciones de los vértices durante la deserialización.
 */
data class WallDto(
    val id: String,
    val startVertexId: String,
    val endVertexId: String,
    val thicknessMm: Double,
    val heightMm: Double,
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default",
    val materialId: String? = null
)