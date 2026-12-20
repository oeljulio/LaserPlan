package com.personal.laserplan.geometry.persistence

/**
 * DTO de una capa del proyecto (esquema v3).
 */
data class LayerDto(
    val id: String,
    val name: String,
    val visible: Boolean,
    val locked: Boolean,
    val colorArgb: Long,
    val lineWidthMm: Double,
    val printEnabled: Boolean
)
