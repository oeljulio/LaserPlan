package com.personal.laserplan.editor.application

import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel

/**
 * Crea una cota manual transaccional y registra su delta en el historial.
 */
class CreateDimensionUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        anchorA: DimensionAnchor,
        anchorB: DimensionAnchor,
        orientation: DimensionOrientation,
        offsetMm: Double = DimensionPlan.DEFAULT_OFFSET_MM
    ): GeometryId = recorder.execute("Crear cota") {
        DimensionPlan.create(
            model,
            anchorA,
            anchorB,
            orientation,
            offsetMm = offsetMm
        )
    }
}

/**
 * Actualiza el offset firmado de una cota (posicionamiento de la línea).
 */
class UpdateDimensionOffsetUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(dimensionId: GeometryId, offsetMm: Double) {
        recorder.execute("Mover cota") {
            DimensionPlan.updateOffset(model, dimensionId, offsetMm)
        }
    }
}

/**
 * Actualiza el nivel (tier) de una cota.
 */
class UpdateDimensionTierUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(dimensionId: GeometryId, tier: Int) {
        recorder.execute("Cambiar nivel de cota") {
            DimensionPlan.updateTier(model, dimensionId, tier)
        }
    }
}

/**
 * Invierte el lado de una cota cambiando el signo de su offset.
 */
class FlipDimensionSideUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(dimensionId: GeometryId) {
        recorder.execute("Cambiar lado de cota") {
            DimensionPlan.flipSide(model, dimensionId)
        }
    }
}

/**
 * Añade o reemplaza cotas exteriores generadas en una única transacción.
 */
class AddExteriorDimensionsUseCase(
    private val model: GeometryModel,
    private val recorder: EditRecorder
) {
    operator fun invoke(
        candidates: List<DimensionElement>,
        replaceGenerated: Boolean
    ): DimensionPlan.ExteriorAddResult = recorder.execute(
        if (replaceGenerated) "Regenerar cotas exteriores" else "Generar cotas exteriores"
    ) {
        DimensionPlan.addExteriorDimensions(model, candidates, replaceGenerated)
    }
}
