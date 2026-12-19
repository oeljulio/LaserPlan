package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId

/**
 * Metadatos de proyecto persistidos en el documento.
 */
data class PlanMetadata(
    val projectName: String,
    val savedAtEpochMs: Long,
    val projectId: String,
    val generation: Long
)

/**
 * Resultado validado de decodificar un documento de plano.
 */
data class LoadedPlan(
    val projectName: String,
    val savedAtEpochMs: Long,
    val projectId: String,
    val generation: Long,
    val sourceSchemaVersion: Int,
    val elements: Map<GeometryId, GeometryElement>,
    val levels: Map<LevelId, LevelElement>
)
