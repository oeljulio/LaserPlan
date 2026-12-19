package com.personal.laserplan.geometry.persistence

/**
 * DTO de un ancla de cota.
 *
 * `kind` identifica el tipo exacto (`VERTEX`, `WALL_POINT`, `WALL_FACE`,
 * `OPENING_EDGE`). Los campos no aplicables a un tipo deben ser null.
 */
data class DimensionAnchorDto(
    val kind: String,
    val elementId: String,
    val offsetFromStartMm: Double? = null,
    val face: String? = null,
    val edge: String? = null
)

/**
 * DTO para una cota (entidad derivada sin valor de medición almacenado).
 */
data class DimensionDto(
    val id: String,
    val anchorA: DimensionAnchorDto,
    val anchorB: DimensionAnchorDto,
    val orientation: String,
    val offsetMm: Double,
    val tier: Long,
    val chainId: String? = null,
    val generated: Boolean = false,
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default"
)
