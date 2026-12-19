package com.personal.laserplan.geometry.persistence

/**
 * DTO para un rectángulo geométrico independiente (no topológico).
 */
data class RectangleDto(
    val id: String,
    val cornerAXMm: Double,
    val cornerAYMm: Double,
    val cornerBXMm: Double,
    val cornerBYMm: Double,
    val layerId: String? = null,
    val visible: Boolean = true,
    val fill: FillDto? = null,
    val levelId: String = "default"
)
