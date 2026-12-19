package com.personal.laserplan.editor.application

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LevelId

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
        offsetMm: Double = DimensionPlan.DEFAULT_OFFSET_MM,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId = recorder.execute(EditorMessage(R.string.undo_create_dimension)) {
        DimensionPlan.create(
            model,
            anchorA,
            anchorB,
            orientation,
            offsetMm = offsetMm,
            levelId = levelId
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
        recorder.execute(EditorMessage(R.string.undo_move_dimension)) {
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
        recorder.execute(EditorMessage(R.string.undo_change_dimension_tier)) {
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
        recorder.execute(EditorMessage(R.string.undo_flip_dimension_side)) {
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
        replaceGenerated: Boolean,
        levelId: LevelId? = null
    ): DimensionPlan.ExteriorAddResult = recorder.execute(
        if (replaceGenerated) {
            EditorMessage(R.string.undo_regenerate_exterior_dimensions)
        } else {
            EditorMessage(R.string.undo_generate_exterior_dimensions)
        }
    ) {
        DimensionPlan.addExteriorDimensions(model, candidates, replaceGenerated, levelId)
    }
}
