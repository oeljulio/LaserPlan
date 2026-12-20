package com.personal.laserplan.geometry.persistence

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId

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
    val levels: Map<LevelId, LevelElement>,
    val layers: Map<LayerId, LayerElement> = mapOf(LayerId.DEFAULT to LayerElement.DEFAULT),
    val materials: Map<MaterialId, MaterialElement> = emptyMap()
)
