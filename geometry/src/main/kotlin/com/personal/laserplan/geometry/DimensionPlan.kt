package com.personal.laserplan.geometry

/**
 * Operaciones de dominio para crear y gestionar cotas.
 *
 * Todas las operaciones son atómicas y usan transacciones para garantizar
 * consistencia. Las validaciones se ejecutan mediante `validateAll()` y
 * [FloorPlan.validatePlan].
 */
object DimensionPlan {

    /**
     * Offset por defecto de la cota respecto a la línea media de sus anclas
     * (en mm). Es un valor de producto configurable, no una cifra normativa.
     */
    const val DEFAULT_OFFSET_MM = 600.0

    /**
     * Separación por defecto entre niveles de cota exteriores (en mm). Es un
     * valor de producto configurable, no una cifra normativa.
     */
    const val DEFAULT_TIER_SPACING_MM = 600.0

    const val MIN_TIER = 1
    const val MAX_EXTERIOR_TIERS = 3

    /**
     * Crea una cota entre dos anclas.
     *
     * Valida que las anclas resuelvan a puntos válidos, que la medida derivada
     * sea mayor que el epsilon geométrico y que no exista otra cota con el
     * mismo par de anclas y orientación (sin importar el orden).
     */
    fun create(
        model: GeometryModel,
        anchorA: DimensionAnchor,
        anchorB: DimensionAnchor,
        orientation: DimensionOrientation,
        offsetMm: Double = DEFAULT_OFFSET_MM,
        tier: Int = MIN_TIER,
        chainId: String? = null,
        generated: Boolean = false,
        levelId: LevelId = LevelId.DEFAULT
    ): GeometryId {
        if (!model.containsLevel(levelId)) {
            throw InvalidGeometryException("El nivel $levelId no existe en el proyecto")
        }
        if (!offsetMm.isFinite()) {
            throw InvalidGeometryException("offsetMm debe ser finito: $offsetMm mm")
        }
        if (tier < MIN_TIER) {
            throw InvalidGeometryException("tier debe ser >= $MIN_TIER: $tier")
        }
        if (anchorA == anchorB) {
            throw InvalidGeometryException("anchorA y anchorB no pueden ser la misma ancla")
        }

        val snapshot = model.snapshot()
        val newId = GeometryId.generate()
        val dimension = DimensionElement(
            id = newId,
            anchorA = anchorA,
            anchorB = anchorB,
            orientation = orientation,
            offsetMm = offsetMm,
            tier = tier,
            chainId = chainId,
            generated = generated,
            levelId = levelId
        )

        val resolution = DimensionResolver.resolveDimension(dimension, snapshot)
        if (resolution.status != DimensionResolutionStatus.OK ||
            resolution.valueMm == null ||
            resolution.valueMm <= GeometryTolerances.GEOMETRIC_EPSILON
        ) {
            val detail = resolution.reason ?: "medida degenerada"
            throw InvalidGeometryException("Cota no válida: $detail")
        }

        val newKey = DimensionValidation.dimensionKey(dimension)
        val duplicate = snapshot.values
            .filterIsInstance<DimensionElement>()
            .filter { it.levelId == levelId }
            .any { DimensionValidation.dimensionKey(it) == newKey }
        if (duplicate) {
            throw InvalidGeometryException(
                "Ya existe una cota con el mismo par de anclas y orientación"
            )
        }

        val tx = model.beginTransaction()
        try {
            tx.applyChange(dimension)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }

        return newId
    }

    /**
     * Actualiza el offset firmado de una cota existente.
     */
    fun updateOffset(
        model: GeometryModel,
        id: GeometryId,
        offsetMm: Double
    ): DimensionElement {
        if (!offsetMm.isFinite()) {
            throw InvalidGeometryException("offsetMm debe ser finito: $offsetMm mm")
        }
        val snapshot = model.snapshot()
        val current = snapshot[id] as? DimensionElement
            ?: throw ElementNotFoundException(id)
        if (current.offsetMm == offsetMm) return current
        return applyUpdate(model, current.copy(offsetMm = offsetMm))
    }

    /**
     * Actualiza el nivel (tier) de una cota existente. Debe ser >= 1.
     */
    fun updateTier(
        model: GeometryModel,
        id: GeometryId,
        tier: Int
    ): DimensionElement {
        if (tier < MIN_TIER) {
            throw InvalidGeometryException("tier debe ser >= $MIN_TIER: $tier")
        }
        val snapshot = model.snapshot()
        val current = snapshot[id] as? DimensionElement
            ?: throw ElementNotFoundException(id)
        if (current.tier == tier) return current
        return applyUpdate(model, current.copy(tier = tier))
    }

    /**
     * Invierte el lado de la cota cambiando el signo de su offset.
     */
    fun flipSide(
        model: GeometryModel,
        id: GeometryId
    ): DimensionElement {
        val snapshot = model.snapshot()
        val current = snapshot[id] as? DimensionElement
            ?: throw ElementNotFoundException(id)
        val newOffset = -current.offsetMm
        val normalized = if (newOffset == -0.0) 0.0 else newOffset
        if (current.offsetMm == normalized) return current
        return applyUpdate(model, current.copy(offsetMm = normalized))
    }

    private fun applyUpdate(
        model: GeometryModel,
        updated: DimensionElement
    ): DimensionElement {
        val tx = model.beginTransaction()
        try {
            tx.applyChange(updated)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }
        return updated
    }

    /**
     * Resultado de añadir cotas exteriores en una única transacción.
     */
    data class ExteriorAddResult(
        val addedIds: List<GeometryId>,
        val skippedDuplicateCount: Int,
        val removedIds: List<GeometryId>
    )

    /**
     * Añade cotas exteriores candidatas en una única transacción atómica.
     *
     * Omite candidatas degeneradas o duplicadas por par de anclas y orientación
     * frente a las cotas que permanecen en el modelo. Si [replaceGenerated] es
     * true, elimina antes todas las cotas con `generated = true` (y sus claves
     * dejan de bloquear la inserción de las nuevas) conservando las manuales.
     * Si no hay cambios efectivos no abre transacción ni registra historial.
     */
    fun addExteriorDimensions(
        model: GeometryModel,
        candidates: List<DimensionElement>,
        replaceGenerated: Boolean = false,
        levelId: LevelId? = null
    ): ExteriorAddResult {
        if (levelId != null && candidates.any { it.levelId != levelId }) {
            throw InvalidGeometryException(
                "Las cotas exteriores deben pertenecer al nivel indicado ($levelId)"
            )
        }
        val scopeLevelId = levelId
            ?: candidates.map { it.levelId }.distinct().singleOrNull()
        val snapshot = model.snapshot()
        val existingDimensions = snapshot.values
            .filterIsInstance<DimensionElement>()
            .filter { scopeLevelId == null || it.levelId == scopeLevelId }
        val removedIds = if (replaceGenerated) {
            existingDimensions.filter { it.generated }.map { it.id }.sortedBy { it.value }
        } else {
            emptyList()
        }
        val removedSet = removedIds.toSet()
        val remainingDimensions = existingDimensions.filter { it.id !in removedSet }

        val seenKeys = remainingDimensions
            .map { DimensionValidation.dimensionKey(it) }
            .toMutableSet()
        val toAdd = mutableListOf<DimensionElement>()
        var skipped = 0
        for (candidate in candidates) {
            val resolution = DimensionResolver.resolveDimension(candidate, snapshot)
            if (resolution.status != DimensionResolutionStatus.OK ||
                resolution.valueMm == null ||
                resolution.valueMm <= GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                skipped++
                continue
            }
            val key = DimensionValidation.dimensionKey(candidate)
            if (!seenKeys.add(key)) {
                skipped++
                continue
            }
            toAdd.add(candidate.copy(id = GeometryId.generate()))
        }

        if (removedIds.isEmpty() && toAdd.isEmpty()) {
            return ExteriorAddResult(
                addedIds = emptyList(),
                skippedDuplicateCount = skipped,
                removedIds = emptyList()
            )
        }

        val tx = model.beginTransaction()
        try {
            for (id in removedIds) {
                tx.applyRemoval(id)
            }
            for (dimension in toAdd) {
                tx.applyChange(dimension)
            }
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }

        return ExteriorAddResult(
            addedIds = toAdd.map { it.id }.sortedBy { it.value },
            skippedDuplicateCount = skipped,
            removedIds = removedIds
        )
    }

    /**
     * Elimina una cota del modelo.
     */
    fun delete(model: GeometryModel, id: GeometryId) {
        val snapshot = model.snapshot()
        if (snapshot[id] !is DimensionElement) {
            throw ElementNotFoundException(id)
        }
        val tx = model.beginTransaction()
        try {
            tx.applyRemoval(id)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya pudo quedar cerrada por el fallo de validación.
            }
            throw e
        }
    }
}
