package com.personal.laserplan.geometry.persistence

/**
 * DTO para un círculo independiente (pilar, elemento decorativo, etc.).
 */
data class CircleDto(
    val id: String,
    val centerX: Double,
    val centerY: Double,
    val radiusMm: Double,
    val layerId: String? = null,
    val visible: Boolean = true,
    val fill: FillDto? = null,
    val levelId: String = "default"
)