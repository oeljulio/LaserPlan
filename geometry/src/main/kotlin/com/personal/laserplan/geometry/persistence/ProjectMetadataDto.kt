package com.personal.laserplan.geometry.persistence

/**
 * Metadatos del proyecto almacenados en el plano.
 */
data class ProjectMetadataDto(
    val name: String,
    val savedAtEpochMs: Long,
    val projectId: String,
    val generation: Long
)