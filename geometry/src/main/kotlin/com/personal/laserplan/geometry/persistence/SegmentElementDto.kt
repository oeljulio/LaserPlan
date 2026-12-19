package com.personal.laserplan.geometry.persistence

/**
 * DTO para un elemento segmento (no topológico).
 */
data class SegmentElementDto(
    val id: String,
    val startXMm: Double,
    val startYMm: Double,
    val endXMm: Double,
    val endYMm: Double,
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default"
)