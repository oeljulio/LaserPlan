package com.personal.laserplan.geometry.persistence

/**
 * DTO para un elemento punto (no topológico).
 */
data class PointElementDto(
    val id: String,
    val xMm: Double,
    val yMm: Double,
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default"
)