package com.personal.laserplan.geometry.persistence

/**
 * Documento raíz del plano serializado.
 *
 * Formato fijo: "laserplan-plan" y versión de esquema 2.
 */
data class PlanDocumentDto(
    val format: String,
    val schemaVersion: Int,
    val project: ProjectMetadataDto,
    val levels: List<LevelDto>,
    val elements: ElementsDto
)
