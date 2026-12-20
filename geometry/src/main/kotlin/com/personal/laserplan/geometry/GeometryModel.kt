package com.personal.laserplan.geometry

import java.util.concurrent.atomic.AtomicLong

/**
 * Modelo geométrico central: fuente de verdad única para el editor 2D y el
 * futuro entorno 3D.
 *
 * Gestiona elementos geométricos con identidad estable, organiza por capas y
 * controla visibilidad. Es independiente de Android, Compose, almacenamiento
 * y BLE. Todas las unidades internas son milímetros.
 *
 * El modelo mantiene un número de revisión atómico que se incrementa en cada
 * modificación efectiva del estado (add, remove, updateMetadata, transacción).
 * Las transacciones capturan la revisión base al iniciarse y solo se confirman
 * si la revisión actual coincide con la capturada (optimistic locking).
 *
 * Todas las operaciones públicas están sincronizadas para garantizar
 * consistencia bajo concurrencia. Los lectores observan snapshots inmutables.
 */
class GeometryModel {

    private val elements = mutableMapOf<GeometryId, GeometryElement>()
    private val levels = linkedMapOf<LevelId, LevelElement>(
        LevelId.DEFAULT to LevelElement.DEFAULT
    )
    private val layers = linkedMapOf<LayerId, LayerElement>(
        LayerId.DEFAULT to LayerElement.DEFAULT
    )
    private val materials = linkedMapOf<MaterialId, MaterialElement>()
    private val revision = AtomicLong(0L)

    /**
     * Revisión actual del modelo. Se incrementa en cada modificación efectiva.
     * Lectura sincronizada para garantizar visibilidad consistente con el bloqueo
     * usado en beginTransaction/commit (optimistic locking).
     */
    fun currentRevision(): Long = synchronized(this) { revision.get() }

    /**
     * Cantidad de elementos registrados en el modelo (sin contar niveles,
     * que forman el catálogo del proyecto).
     */
    fun elementCount(): Int = synchronized(this) { elements.size }

    /**
     * Devuelve el catálogo de niveles como copia inmutable.
     */
    fun snapshotLevels(): Map<LevelId, LevelElement> = synchronized(this) {
        levels.toMap()
    }

    /**
     * Devuelve los niveles ordenados de forma determinista por orden e ID.
     */
    fun allLevels(): List<LevelElement> = synchronized(this) {
        LevelPlan.sorted(levels)
    }

    /**
     * Devuelve el nivel con el identificador dado o lanza [LevelNotFoundException].
     */
    fun getLevel(id: LevelId): LevelElement = synchronized(this) {
        levels[id] ?: throw LevelNotFoundException(id)
    }

    /**
     * Devuelve el nivel con el identificador dado, o null si no existe.
     */
    fun getLevelOrNull(id: LevelId): LevelElement? = synchronized(this) {
        levels[id]
    }

    /**
     * Indica si existe un nivel con el identificador dado.
     */
    fun containsLevel(id: LevelId): Boolean = synchronized(this) {
        levels.containsKey(id)
    }

    /**
     * Devuelve el catálogo de capas como copia inmutable.
     */
    fun snapshotLayers(): Map<LayerId, LayerElement> = synchronized(this) {
        layers.toMap()
    }

    /**
     * Devuelve las capas ordenadas de forma determinista (predeterminada
     * primero, después por identificador).
     */
    fun allLayers(): List<LayerElement> = synchronized(this) {
        LayerPlan.sorted(layers)
    }

    fun getLayer(id: LayerId): LayerElement = synchronized(this) {
        layers[id] ?: throw LayerNotFoundException(id)
    }

    fun getLayerOrNull(id: LayerId): LayerElement? = synchronized(this) {
        layers[id]
    }

    fun containsLayer(id: LayerId): Boolean = synchronized(this) {
        layers.containsKey(id)
    }

    /**
     * Devuelve el catálogo de materiales como copia inmutable.
     */
    fun snapshotMaterials(): Map<MaterialId, MaterialElement> = synchronized(this) {
        materials.toMap()
    }

    /**
     * Devuelve los materiales ordenados de forma determinista por ID.
     */
    fun allMaterials(): List<MaterialElement> = synchronized(this) {
        MaterialPlan.sorted(materials)
    }

    fun getMaterial(id: MaterialId): MaterialElement = synchronized(this) {
        materials[id] ?: throw MaterialNotFoundException(id)
    }

    fun getMaterialOrNull(id: MaterialId): MaterialElement? = synchronized(this) {
        materials[id]
    }

    fun containsMaterial(id: MaterialId): Boolean = synchronized(this) {
        materials.containsKey(id)
    }

    /**
     * Indica si existe un elemento con el identificador dado.
     */
    fun contains(id: GeometryId): Boolean = synchronized(this) { elements.containsKey(id) }

    /**
     * Devuelve todos los elementos del modelo como lista inmutable (copia defensiva).
     */
    fun allElements(): List<GeometryElement> = synchronized(this) { elements.values.toList() }

    /**
     * Devuelve los elementos pertenecientes a una capa como lista inmutable.
     */
    fun elementsInLayer(layerId: LayerId): List<GeometryElement> =
        synchronized(this) { elements.values.filter { it.layerId == layerId }.toList() }

    /**
     * Devuelve los elementos marcados como visibles como lista inmutable.
     */
    fun visibleElements(): List<GeometryElement> =
        synchronized(this) { elements.values.filter { it.visible }.toList() }

    /**
     * Agrega un elemento al modelo.
     *
     * Si no se provee [id], se usa el identificador del propio elemento.
     * Si se provee un [id] explícito, debe coincidir con [element.id];
     * de lo contrario se lanza [InvalidGeometryException].
     * Si el identificador resultante ya existe, lanza [DuplicateElementIdException].
     */
    fun add(element: GeometryElement, id: GeometryId? = null): GeometryId {
        synchronized(this) {
            val elementId = id ?: element.id
            if (id != null && id != element.id) {
                throw InvalidGeometryException(
                    "Identificador explícito ($id) difiere del identificador del elemento (${element.id}). " +
                    "Omita el parámetro id para usar el del elemento, o asegúrese de que coincidan."
                )
            }
            if (elements.containsKey(elementId)) {
                throw DuplicateElementIdException(elementId)
            }
            if (!levels.containsKey(element.levelId)) {
                throw InvalidGeometryException(
                    "El elemento $elementId referencia un nivel inexistente: ${element.levelId}"
                )
            }
            val layerId = element.layerId
            if (layerId != null) {
                val layer = layers[layerId] ?: throw InvalidGeometryException(
                    "El elemento $elementId referencia una capa inexistente: $layerId"
                )
                if (layer.locked) {
                    throw InvalidGeometryException(
                        "No se puede añadir el elemento $elementId a la capa bloqueada '$layerId'"
                    )
                }
            }
            val elementMaterialId = when (element) {
                is WallElement -> element.materialId
                is WallOpeningElement -> element.materialId
                else -> null
            }
            if (elementMaterialId != null && !materials.containsKey(elementMaterialId)) {
                throw InvalidGeometryException(
                    "El elemento $elementId referencia un material inexistente: $elementMaterialId"
                )
            }
            elements[elementId] = element
            revision.incrementAndGet()
            return elementId
        }
    }

    /**
     * Devuelve el elemento con el identificador dado como copia inmutable.
     *
     * Lanza [ElementNotFoundException] si no existe.
     */
    fun get(id: GeometryId): GeometryElement = synchronized(this) {
        elements[id] ?: throw ElementNotFoundException(id)
    }

    /**
     * Devuelve el elemento con el identificador dado, o null si no existe.
     */
    fun getOrNull(id: GeometryId): GeometryElement? = synchronized(this) {
        elements[id]
    }

    /**
     * Actualiza metadatos de un elemento no topológico.
     *
     * Permite cambios en layerId, visible y fill (en primitivas que admiten
     * relleno opcional). No permite modificar propiedades geométricas ni de
     * topología.
     *
     * Lanza [ElementNotFoundException] si no existe.
     * Lanza [InvalidGeometryException] si el elemento es topológico,
     * si el modificador cambia el identificador, o si modifica geometría.
     */
    fun updateMetadata(id: GeometryId, modifier: (GeometryElement) -> GeometryElement): GeometryElement {
        synchronized(this) {
            val current = get(id)
            // Solo elementos no topológicos pueden usar updateMetadata
            if (current !is NonTopologicalElement) {
                throw InvalidGeometryException(
                    "El elemento ${current::class.simpleName} (id=$id) es topológico. " +
                    "Sus propiedades geométricas solo pueden modificarse mediante transacción."
                )
            }
            val updated = modifier(current)
            if (updated.id != id) {
                throw InvalidGeometryException(
                    "El modificador cambió el identificador del elemento de $id a ${updated.id}. " +
                    "El identificador del elemento debe conservarse durante la actualización."
                )
            }
            // Solo permite cambios en metadatos (layerId, visible, fill), no en geometría
            // Verifica que las propiedades geométricas no han cambiado
            if (!geometricPropertiesEqual(current, updated)) {
                throw InvalidGeometryException(
                    "updateMetadata() solo permite cambios en layerId, visible y fill. " +
                    "Use operaciones de dominio con transacción para modificar geometría."
                )
            }
            if (updated.levelId != current.levelId) {
                throw InvalidGeometryException(
                    "updateMetadata() no permite cambiar el nivel de un elemento. " +
                    "Use operaciones de dominio con transacción."
                )
            }
            if (!levels.containsKey(updated.levelId)) {
                throw InvalidGeometryException(
                    "El elemento $id referencia un nivel inexistente: ${updated.levelId}"
                )
            }
            val currentLayerLocked = current.layerId?.let { layers[it]?.locked } == true
            if (currentLayerLocked) {
                throw InvalidGeometryException(
                    "No se puede modificar el elemento $id: la capa ${current.layerId} está bloqueada"
                )
            }
            val updatedLayerId = updated.layerId
            if (updatedLayerId != null) {
                val layer = layers[updatedLayerId]
                    ?: throw InvalidGeometryException(
                        "El elemento $id referencia una capa inexistente: $updatedLayerId"
                    )
                if (layer.locked) {
                    throw InvalidGeometryException(
                        "No se puede asignar el elemento $id a la capa bloqueada '$updatedLayerId'"
                    )
                }
            }
            elements[id] = updated
            revision.incrementAndGet()
            return updated
        }
    }

    /**
     * Elimina el elemento con el identificador dado y lo devuelve.
     *
     * Lanza [ElementNotFoundException] si el elemento no existe.
     */
    fun remove(id: GeometryId): GeometryElement {
        synchronized(this) {
            val existing = elements[id] ?: throw ElementNotFoundException(id)
            val locked = existing.layerId?.let { layers[it]?.locked } == true
            if (locked) {
                throw InvalidGeometryException(
                    "No se puede eliminar el elemento $id: la capa ${existing.layerId} está bloqueada"
                )
            }
            val removed = elements.remove(id)!!
            revision.incrementAndGet()
            return removed
        }
    }

    /**
     * Inicia una nueva transacción sobre el estado actual del modelo.
     * Captura la revisión actual y un snapshot inmutable bajo el mismo bloqueo.
     */
    fun beginTransaction(): TransactionCandidate = synchronized(this) {
        val snapshot = elements.toMap() // copia inmutable del mapa actual
        val levelSnapshot = levels.toMap()
        val layerSnapshot = layers.toMap()
        val materialSnapshot = materials.toMap()
        TransactionCandidate(
            snapshot,
            levelSnapshot,
            revision.get(),
            originalLayers = layerSnapshot,
            originalMaterials = materialSnapshot
        )
    }

    /**
     * Aplica atómicamente el resultado de una transacción confirmada.
     *
     * Toda la operación (comprobación de lifecycle, optimistic locking, snapshot
     * del resultado y publicación) se ejecuta bajo un único bloqueo del modelo.
     * Esto impide que dos transacciones iniciadas desde la misma revisión puedan
     * superar ambas la comprobación de revisión y publicar cambios, y garantiza
     * que los lectores nunca observen un estado parcial.
     *
     * Solo debe invocarse a través de TransactionCandidate.commit().
     */
    internal fun applyCommittedTransaction(transaction: TransactionCandidate): Map<GeometryId, GeometryElement> =
        synchronized(this) {
            val result = transaction.validateCommitLocked(this)
            val levelResult = transaction.validatedLevelsLocked()
            val layerResult = transaction.validatedLayersLocked()
            val materialResult = transaction.validatedMaterialsLocked()
            elements.clear()
            elements.putAll(result)
            levels.clear()
            levels.putAll(levelResult)
            layers.clear()
            layers.putAll(layerResult)
            materials.clear()
            materials.putAll(materialResult)
            revision.incrementAndGet()
            transaction.markCommitted()
            result
        }

    /**
     * Devuelve un snapshot inmutable del estado actual del modelo.
     */
    fun snapshot(): Map<GeometryId, GeometryElement> = synchronized(this) {
        elements.toMap()
    }

    /**
     * Verifica si dos elementos no topológicos tienen las mismas propiedades geométricas.
     * Para PointElement compara position; para SegmentElement compara segment.
     * Los metadatos (layerId, visible, fill) pueden cambiar libremente vía updateMetadata.
     */
    private fun geometricPropertiesEqual(a: GeometryElement, b: GeometryElement): Boolean {
        return when {
            a is PointElement && b is PointElement -> a.position == b.position
            a is SegmentElement && b is SegmentElement -> a.segment == b.segment
            a is CircleElement && b is CircleElement ->
                a.center == b.center && a.radiusMm == b.radiusMm
            a is RectangleElement && b is RectangleElement ->
                a.cornerA == b.cornerA && a.cornerB == b.cornerB
            else -> false
        }
    }
}