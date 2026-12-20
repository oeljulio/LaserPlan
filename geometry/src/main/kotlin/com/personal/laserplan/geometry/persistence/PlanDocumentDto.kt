package com.personal.laserplan.geometry.persistence

/**
 * Documento raíz del plano serializado.
 *
 * Formato fijo: "laserplan-plan" y versión de esquema 3.
 */
data class PlanDocumentDto(
    val format: String,
    val schemaVersion: Int,
    val project: ProjectMetadataDto,
    val levels: List<LevelDto>,
    val layers: List<LayerDto>,
    val materials: List<MaterialDto>,
    val elements: ElementsDto
)
