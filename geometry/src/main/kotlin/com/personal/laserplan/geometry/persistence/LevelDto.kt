package com.personal.laserplan.geometry.persistence

/**
 * DTO de un nivel arquitectónico del proyecto.
 *
 * `id` es la identidad estable; `order` define el orden determinista
 * (0 = inferior). Elevaciones y alturas se expresan en milímetros.
 */
data class LevelDto(
    val id: String,
    val name: String,
    val elevationMm: Double,
    val heightMm: Double,
    val order: Int
)
