package com.personal.laserplan.geometry

/**
 * Error al consultar o modificar una capa inexistente.
 */
class LayerNotFoundException(id: LayerId) :
    GeometryModelException("No existe una capa con el identificador $id")

/**
 * Operaciones de dominio y validación del catálogo de capas.
 *
 * Las capas se guardan en [GeometryModel] como catálogo propio, separado de
 * los elementos geométricos, y participan en la misma revisión y transacción.
 * Toda mutación es atómica, validada y reversible mediante el delta del
 * historial de la aplicación.
 */
object LayerPlan {

    /**
     * Devuelve las capas ordenadas de forma determinista: primero la capa
     * predeterminada y después por identificador.
     */
    fun sorted(layers: Map<LayerId, LayerElement>): List<LayerElement> =
        layers.values.sortedWith(
            compareBy<LayerElement>(
                { if (it.id == LayerId.DEFAULT) 0 else 1 },
                { it.id.value }
            )
        )

    /**
     * Catálogo implícito para compatibilidad con llamadas sin catálogo
     * explícito: capa predeterminada más una capa sintética por cada
     * [LayerId] no nulo referenciado por los elementos.
     */
    fun implicitLayers(
        elements: Map<GeometryId, GeometryElement>
    ): Map<LayerId, LayerElement> {
        val result = linkedMapOf<LayerId, LayerElement>(
            LayerId.DEFAULT to LayerElement.DEFAULT
        )
        elements.values
            .mapNotNull { it.layerId }
            .distinct()
            .sortedBy { it.value }
            .forEach { id ->
                if (!result.containsKey(id)) {
                    result[id] = LayerElement(
                        id = id,
                        name = id.value
                    )
                }
            }
        return result
    }

    /**
     * Crea una capa nueva con identidad generada. El nombre se recorta y no
     * puede quedar vacío; el color debe ser ARGB de 32 bits y el grosor
     * positivo y finito.
     */
    fun createLayer(
        model: GeometryModel,
        name: String,
        colorArgb: Long = LayerElement.DEFAULT_COLOR_ARGB,
        lineWidthMm: Double = LayerElement.DEFAULT_LINE_WIDTH_MM,
        printEnabled: Boolean = true
    ): LayerId {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            throw InvalidGeometryException("El nombre de la capa no puede estar vacío")
        }
        validateStyle(colorArgb, lineWidthMm)
        val newLayer = LayerElement(
            id = LayerId.generate(),
            name = trimmedName,
            visible = true,
            locked = false,
            colorArgb = colorArgb,
            lineWidthMm = lineWidthMm,
            printEnabled = printEnabled
        )
        val tx = model.beginTransaction()
        try {
            tx.applyLayerChange(newLayer)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
        return newLayer.id
    }

    /**
     * Actualiza nombre, color, grosor, impresión, visibilidad y bloqueo de
     * una capa conservando identidad y todas las referencias existentes.
     */
    fun updateLayer(
        model: GeometryModel,
        layerId: LayerId,
        name: String,
        colorArgb: Long = LayerElement.DEFAULT_COLOR_ARGB,
        lineWidthMm: Double = LayerElement.DEFAULT_LINE_WIDTH_MM,
        printEnabled: Boolean = true,
        visible: Boolean = true,
        locked: Boolean = false
    ): LayerElement {
        val trimmedName = name.trim()
        if (trimmedName.isEmpty()) {
            throw InvalidGeometryException("El nombre de la capa no puede estar vacío")
        }
        validateStyle(colorArgb, lineWidthMm)
        val current = model.getLayer(layerId)
        val updated = current.copy(
            name = trimmedName,
            visible = visible,
            locked = locked,
            colorArgb = colorArgb,
            lineWidthMm = lineWidthMm,
            printEnabled = printEnabled
        )
        if (updated == current) return current
        val tx = model.beginTransaction()
        try {
            tx.applyLayerChange(updated)
            tx.validateAll(emptyList(), emptyList())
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

    /**
     * Elimina una capa vacía. Rechaza la capa predeterminada y cualquier capa
     * referenciada por algún elemento del proyecto.
     */
    fun deleteLayer(model: GeometryModel, layerId: LayerId) {
        val snapshotLayers = model.snapshotLayers()
        val target = snapshotLayers[layerId] ?: throw LayerNotFoundException(layerId)
        if (layerId == LayerId.DEFAULT) {
            throw InvalidGeometryException("No se puede eliminar la capa predeterminada")
        }
        val usedBy = model.snapshot().values.count { it.layerId == layerId }
        if (usedBy > 0) {
            throw InvalidGeometryException(
                "No se puede eliminar la capa '${target.name}': contiene $usedBy elementos"
            )
        }
        if (snapshotLayers.size <= 1) {
            throw InvalidGeometryException("No se puede eliminar la única capa del proyecto")
        }
        val tx = model.beginTransaction()
        try {
            tx.applyLayerRemoval(layerId)
            tx.validateAll(emptyList(), emptyList())
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción pudo quedar cerrada por fallo de validación.
            }
            throw e
        }
    }

    /**
     * Valida el catálogo de capas: no vacío, capa predeterminada presente,
     * claves coherentes con IDs, nombres no vacíos, colores ARGB de 32 bits y
     * grosores positivos/finitos.
     */
    fun validateLayers(layers: Map<LayerId, LayerElement>) {
        if (layers.isEmpty()) {
            throw TransactionException("El proyecto debe tener al menos una capa")
        }
        if (!layers.containsKey(LayerId.DEFAULT)) {
            throw TransactionException("El proyecto debe conservar la capa predeterminada")
        }
        for ((key, layer) in layers) {
            if (key != layer.id) {
                throw TransactionException(
                    "Capa con clave $key incoherente con su id ${layer.id}"
                )
            }
            try {
                LayerElement(
                    id = layer.id,
                    name = layer.name,
                    visible = layer.visible,
                    locked = layer.locked,
                    colorArgb = layer.colorArgb,
                    lineWidthMm = layer.lineWidthMm,
                    printEnabled = layer.printEnabled
                )
            } catch (e: IllegalArgumentException) {
                throw TransactionException("Capa ${layer.id}: ${e.message}")
            }
        }
    }

    /**
     * Valida que toda referencia de capa no nula apunte a una capa existente.
     */
    fun validateElementLayerReferences(
        elements: Map<GeometryId, GeometryElement>,
        layers: Map<LayerId, LayerElement>
    ) {
        for ((id, element) in elements) {
            val layerId = element.layerId ?: continue
            if (!layers.containsKey(layerId)) {
                throw TransactionException(
                    "Elemento $id: referencia a capa inexistente $layerId"
                )
            }
        }
    }

    private fun validateStyle(colorArgb: Long, lineWidthMm: Double) {
        if (colorArgb !in 0L..0xFFFF_FFFFL) {
            throw InvalidGeometryException(
                "El color de la capa debe ser ARGB de 32 bits: $colorArgb"
            )
        }
        if (lineWidthMm <= 0.0 || !lineWidthMm.isFinite()) {
            throw InvalidGeometryException(
                "El grosor de la capa debe ser positivo y finito: $lineWidthMm mm"
            )
        }
    }
}
