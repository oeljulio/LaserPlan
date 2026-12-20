package com.personal.laserplan.geometry.persistence

/**
 * DTO de un material del proyecto (esquema v3).
 */
data class MaterialDto(
    val id: String,
    val name: String,
    val category: String,
    val colorArgb: Long,
    val pattern: String
)
