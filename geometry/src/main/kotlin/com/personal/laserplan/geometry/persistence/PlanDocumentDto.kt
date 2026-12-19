package com.personal.laserplan.geometry.persistence

/**
 * Documento raíz del plano serializado.
 *
 * Formato fijo: "laserplan-plan" y versión esquema 1.
 */
data class PlanDocumentDto(
    val format: String,
    val schemaVersion: Int,
    val project: ProjectMetadataDto,
    val elements: ElementsDto
)