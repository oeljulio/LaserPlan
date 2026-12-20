package com.personal.laserplan.geometry

/**
 * Estilo efectivo derivado de un elemento a partir de su estado propio y de
 * los catálogos de capas y materiales. Es un valor puro de solo lectura.
 */
data class ElementStyle(
    val visible: Boolean,
    val locked: Boolean,
    val colorArgb: Long?,
    val lineWidthMm: Double?,
    val materialId: MaterialId?,
    val materialColorArgb: Long?,
    val materialPattern: MaterialPattern?
)

/**
 * Política pura de visibilidad, bloqueo y estilo efectivo.
 *
 * - Un elemento es visible si su propio `visible` es true y su capa (si
 *   existe) está visible.
 * - Un elemento está bloqueado si pertenece a una capa bloqueada.
 * - Los elementos ocultos no participan en render, hit-test, selección,
 *   snapping ni RAW_UNION; los bloqueados se dibujan pero no se seleccionan
 *   ni se modifican.
 */
object ElementStylePolicy {

    fun isEffectivelyVisible(
        element: GeometryElement,
        layers: Map<LayerId, LayerElement>
    ): Boolean {
        if (!element.visible) return false
        val layer = element.layerId?.let { layers[it] } ?: return true
        return layer.visible
    }

    fun isEffectivelyLocked(
        element: GeometryElement,
        layers: Map<LayerId, LayerElement>
    ): Boolean {
        val layer = element.layerId?.let { layers[it] } ?: return false
        return layer.locked
    }

    /**
     * Elementos con visibilidad efectiva (los ocultos no se renderizan ni
     * participan en RAW_UNION/hit/lista).
     */
    fun visibleElements(
        elements: Map<GeometryId, GeometryElement>,
        layers: Map<LayerId, LayerElement>
    ): Map<GeometryId, GeometryElement> =
        elements.filterValues { isEffectivelyVisible(it, layers) }

    /**
     * Elementos visibles y no bloqueados: objetivo de hit-test, selección y
     * snapping.
     */
    fun interactiveElements(
        elements: Map<GeometryId, GeometryElement>,
        layers: Map<LayerId, LayerElement>
    ): Map<GeometryId, GeometryElement> =
        elements.filterValues { element ->
            isEffectivelyVisible(element, layers) && !isEffectivelyLocked(element, layers)
        }

    fun resolve(
        element: GeometryElement,
        layers: Map<LayerId, LayerElement>,
        materials: Map<MaterialId, MaterialElement>
    ): ElementStyle {
        val layer = element.layerId?.let { layers[it] }
        val materialId = when (element) {
            is WallElement -> element.materialId
            is WallOpeningElement -> element.materialId
            else -> null
        }
        val material = materialId?.let { materials[it] }
        return ElementStyle(
            visible = isEffectivelyVisible(element, layers),
            locked = isEffectivelyLocked(element, layers),
            colorArgb = layer?.colorArgb,
            lineWidthMm = layer?.lineWidthMm,
            materialId = materialId,
            materialColorArgb = material?.colorArgb,
            materialPattern = material?.pattern
        )
    }
}

/**
 * Operaciones transaccionales sobre metadatos de estilo de elementos
 * existentes: capa, visibilidad propia y material.
 *
 * Conserva identidad, geometría, nivel, RAW_UNION y referencias; rechaza
 * cualquier mutación sobre elementos en capas bloqueadas. La aplicación
 * registra el delta en el historial para Undo/Redo.
 */
object ElementStylePlan {

    fun setLayer(
        model: GeometryModel,
        elementId: GeometryId,
        layerId: LayerId?
    ): GeometryElement {
        if (layerId != null && !model.containsLayer(layerId)) {
            throw InvalidGeometryException("La capa $layerId no existe")
        }
        val current = model.get(elementId)
        requireUnlockedForMutation(model, current)
        if (layerId != null && model.getLayer(layerId).locked) {
            throw InvalidGeometryException(
                "No se puede asignar un elemento a la capa bloqueada '$layerId'"
            )
        }
        val updated = copyStyle(current, layerId = layerId, visible = current.visible)
        if (updated == current) return current
        return commitUpdated(model, updated)
    }

    fun setVisible(
        model: GeometryModel,
        elementId: GeometryId,
        visible: Boolean
    ): GeometryElement {
        val current = model.get(elementId)
        requireUnlockedForMutation(model, current)
        val updated = copyStyle(current, layerId = current.layerId, visible = visible)
        if (updated == current) return current
        return commitUpdated(model, updated)
    }

    fun setMaterial(
        model: GeometryModel,
        elementId: GeometryId,
        materialId: MaterialId?
    ): GeometryElement {
        if (materialId != null && !model.containsMaterial(materialId)) {
            throw InvalidGeometryException("El material $materialId no existe")
        }
        val current = model.get(elementId)
        requireUnlockedForMutation(model, current)
        val updated = when (current) {
            is WallElement -> current.copy(materialId = materialId)
            is WallOpeningElement -> current.copy(materialId = materialId)
            else -> throw InvalidGeometryException(
                "El material solo puede asignarse a paredes y huecos " +
                    "(elemento ${current::class.simpleName} no admitido)"
            )
        }
        if (updated == current) return current
        return commitUpdated(model, updated)
    }

    /**
     * Copia de metadatos de estilo por tipo de entidad. `when` exhaustivo
     * controlado; cualquier entidad nueva debe declarar explícitamente si
     * admite capa/visibilidad.
     */
    internal fun copyStyle(
        element: GeometryElement,
        layerId: LayerId?,
        visible: Boolean
    ): GeometryElement = when (element) {
        is VertexElement -> element.copy(layerId = layerId, visible = visible)
        is WallElement -> element.copy(layerId = layerId, visible = visible)
        is WallOpeningElement -> element.copy(layerId = layerId, visible = visible)
        is RoomElement -> element.copy(layerId = layerId, visible = visible)
        is PointElement -> element.copy(layerId = layerId, visible = visible)
        is SegmentElement -> element.copy(layerId = layerId, visible = visible)
        is RectangleElement -> element.copy(layerId = layerId, visible = visible)
        is CircleElement -> element.copy(layerId = layerId, visible = visible)
        is DimensionElement -> element.copy(layerId = layerId, visible = visible)
        is TestOnlyTopologicalElement -> throw InvalidGeometryException(
            "TestOnlyTopologicalElement no admite operaciones de estilo persistibles"
        )
    }

    private fun requireUnlockedForMutation(
        model: GeometryModel,
        element: GeometryElement
    ) {
        val layers = model.snapshotLayers()
        if (ElementStylePolicy.isEffectivelyLocked(element, layers)) {
            val layerId = element.layerId
            throw InvalidGeometryException(
                "No se puede modificar el elemento ${element.id}: " +
                    "la capa $layerId está bloqueada"
            )
        }
    }

    private fun commitUpdated(
        model: GeometryModel,
        updated: GeometryElement
    ): GeometryElement {
        val tx = model.beginTransaction()
        try {
            tx.applyChange(updated)
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return updated
    }
}
