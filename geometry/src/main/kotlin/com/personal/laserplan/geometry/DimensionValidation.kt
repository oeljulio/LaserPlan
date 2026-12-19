package com.personal.laserplan.geometry

/**
 * Validación de cotas para detección de duplicados, huérfanas y inconsistencias.
 *
 * Se llama desde [FloorPlan.validatePlan] para garantizar la integridad del modelo.
 */
object DimensionValidation {

    /**
     * Genera una clave determinista para una ancla.
     */
    fun canonicalAnchorKey(anchor: DimensionAnchor): String {
        return when (anchor) {
            is VertexRef -> "V:${anchor.elementId.value}"
            is WallPointRef -> "WP:${anchor.elementId.value}:${anchor.offsetFromStartMm}"
            is WallFaceRef -> "WF:${anchor.elementId.value}:${anchor.face.name}:${anchor.offsetFromStartMm}"
            is OpeningEdgeRef -> "OE:${anchor.elementId.value}:${anchor.edge.name}"
        }
    }

    /**
     * Genera una clave única para una cota basada en el par de anclas y la orientación.
     *
     * El orden de las anclas no importa (se ordenan alfabéticamente).
     * No incluye tier, chainId, offset o generated, ya que esos son detalles de
     * presentación, no de la medida subyacente.
     *
     * NOTA: Este método asume que anchorA != anchorB (se valida en init de DimensionElement).
     */
    fun dimensionKey(dimension: DimensionElement): String {
        val keyA = canonicalAnchorKey(dimension.anchorA)
        val keyB = canonicalAnchorKey(dimension.anchorB)
        val orderedKeys = listOf(keyA, keyB).sorted()

        return "${orderedKeys[0]}|${orderedKeys[1]}|${dimension.orientation.name}"
    }

    /**
     * Encuentra grupos de IDs de cotas duplicados (mismo dimensionKey).
     *
     * Devuelve una lista de grupos, cada uno con >1 ID ordenados.
     */
    fun findDuplicates(
        elements: Map<GeometryId, GeometryElement>
    ): List<List<GeometryId>> {
        val dimensions = elements.values.filterIsInstance<DimensionElement>()
        val keyToIds = mutableMapOf<String, MutableList<GeometryId>>()

        for (dim in dimensions) {
            val key = "${dim.levelId.value}|${dimensionKey(dim)}"
            keyToIds.getOrPut(key) { mutableListOf() }.add(dim.id)
        }

        return keyToIds.values
            .filter { it.size > 1 }
            .map { it.sortedBy { id -> id.value } }
            .sortedBy { it.first().value }
    }

    /**
     * Encuentra IDs de cotas con estado de resolución que no son OK.
     *
     * Una cota está "huérfana" (orphaned) cuando al menos una ancla es ORPHANED
     * (referencia a un elemento eliminado).
     *
     * Una cota está "no resuelta" (unresolved) cuando el estado es ORPHANED o INVALID.
     */
    fun unresolvedIds(elements: Map<GeometryId, GeometryElement>): List<GeometryId> {
        val dimensions = elements.values.filterIsInstance<DimensionElement>()
        val result = mutableListOf<GeometryId>()

        for (dim in dimensions) {
            val resolution = DimensionResolver.resolveDimension(dim, elements)
            if (resolution.status != DimensionResolutionStatus.OK) {
                result.add(dim.id)
            }
        }

        return result.sortedBy { it.value }
    }

    /**
     * Alias para [unresolvedIds] por compatibilidad.
     *
     * Devuelve IDs con estado ORPHANED (elemento referenciado eliminado).
     * Para incluir también INVALID, use [unresolvedIds].
     */
    fun orphanedIds(elements: Map<GeometryId, GeometryElement>): List<GeometryId> {
        val dimensions = elements.values.filterIsInstance<DimensionElement>()
        val result = mutableListOf<GeometryId>()

        for (dim in dimensions) {
            val resolution = DimensionResolver.resolveDimension(dim, elements)
            if (resolution.status == DimensionResolutionStatus.ORPHANED) {
                result.add(dim.id)
            }
        }

        return result.sortedBy { it.value }
    }

    /**
     * Valida cotas en el contexto de un plano completo.
     *
     * Se llama desde [FloorPlan.validatePlan]. Verifica:
     * - offsetMm finito
     * - tier >= 1
     * - anchorA != anchorB
     * - No hay IDs referenciados de tipo incorrecto (pero SÍ permite IDs inexistentes,
     *   que resultarán en estado ORPHANED)
     * - No hay cotas duplicadas
     *
     * Lanza [TransactionException] si se detecta un error de validación.
     *
     * NOTA: No valida que el valor resuelto sea > 0, ya que una cota puede
     * volverse inválida temporalmente al mover geometría.
     */
    fun validate(elements: Map<GeometryId, GeometryElement>) {
        // Validate individual dimension constraints
        for (dimension in elements.values.filterIsInstance<DimensionElement>()) {
            // Validate offsetMm is finite
            if (!dimension.offsetMm.isFinite()) {
                throw TransactionException(
                    "DimensionElement ${dimension.id}: offsetMm no es finito: ${dimension.offsetMm}"
                )
            }

            // Validate tier >= 1
            if (dimension.tier < 1) {
                throw TransactionException(
                    "DimensionElement ${dimension.id}: tier debe ser >= 1: ${dimension.tier}"
                )
            }

            // anchorA != anchorB is already validated in init

            // Validate anchor references
            validateAnchorReferences(dimension, elements)
        }

        // Check for duplicates
        val duplicates = findDuplicates(elements)
        for (duplicateGroup in duplicates) {
            val key = dimensionKey(
                elements[duplicateGroup[0]] as DimensionElement
            )
            throw TransactionException(
                "Cotas duplicadas con clave '$key': ${duplicateGroup.map { it.value }.joinToString(", ")}"
            )
        }
    }

    private fun validateAnchorReferences(
        dimension: DimensionElement,
        elements: Map<GeometryId, GeometryElement>
    ) {
        // Validate anchorA
        validateSingleAnchorReference(dimension.anchorA, dimension.id, elements)
        validateSingleAnchorReference(dimension.anchorB, dimension.id, elements)
        for (anchor in listOf(dimension.anchorA, dimension.anchorB)) {
            val element = elements[anchor.elementId] ?: continue
            if (element.levelId != dimension.levelId) {
                throw TransactionException(
                    "DimensionElement ${dimension.id}: el ancla ${anchor.elementId} pertenece a otro nivel " +
                        "(${element.levelId} frente a ${dimension.levelId})"
                )
            }
        }
    }

    private fun validateSingleAnchorReference(
        anchor: DimensionAnchor,
        dimensionId: GeometryId,
        elements: Map<GeometryId, GeometryElement>
    ) {
        val element = elements[anchor.elementId]

        when (anchor) {
            is VertexRef -> {
                if (element != null && element !is VertexElement) {
                    throw TransactionException(
                        "DimensionElement $dimensionId: anchorA (VertexRef) referencia elemento de tipo incorrecto: ${element::class.simpleName}"
                    )
                }
            }

            is WallPointRef -> {
                if (element != null && element !is WallElement) {
                    throw TransactionException(
                        "DimensionElement $dimensionId: WallPointRef referencia elemento de tipo incorrecto: ${element::class.simpleName}"
                    )
                }
            }

            is WallFaceRef -> {
                if (element != null && element !is WallElement) {
                    throw TransactionException(
                        "DimensionElement $dimensionId: WallFaceRef referencia elemento de tipo incorrecto: ${element::class.simpleName}"
                    )
                }
            }

            is OpeningEdgeRef -> {
                // The elementId should refer to an OpeningElement, but we check the wall
                if (element != null && element !is WallOpeningElement) {
                    throw TransactionException(
                        "DimensionElement $dimensionId: OpeningEdgeRef referencia elemento de tipo incorrecto: ${element::class.simpleName}"
                    )
                }
            }
        }
    }
}