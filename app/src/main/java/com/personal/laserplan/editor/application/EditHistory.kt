package com.personal.laserplan.editor.application

import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.LayerElement
import com.personal.laserplan.geometry.LayerId
import com.personal.laserplan.geometry.LevelElement
import com.personal.laserplan.geometry.LevelId
import com.personal.laserplan.geometry.MaterialElement
import com.personal.laserplan.geometry.MaterialId
import com.personal.laserplan.geometry.TransactionException

/**
 * Cambio de estado por identificador de elemento.
 *
 * Un valor null indica que el elemento no existe en ese estado. Solo se
 * almacenan los elementos que realmente cambian entre el antes y el después.
 */
data class ElementDelta(
    val before: Map<GeometryId, GeometryElement?>,
    val after: Map<GeometryId, GeometryElement?>
) {
    val isEmpty: Boolean
        get() = before.isEmpty() && after.isEmpty()

    companion object {
        fun between(
            before: Map<GeometryId, GeometryElement>,
            after: Map<GeometryId, GeometryElement>
        ): ElementDelta {
            val ids = LinkedHashSet<GeometryId>()
            ids.addAll(before.keys)
            ids.addAll(after.keys)

            val beforeChanges = LinkedHashMap<GeometryId, GeometryElement?>()
            val afterChanges = LinkedHashMap<GeometryId, GeometryElement?>()
            for (id in ids) {
                val beforeElement = before[id]
                val afterElement = after[id]
                if (beforeElement != afterElement) {
                    beforeChanges[id] = beforeElement
                    afterChanges[id] = afterElement
                }
            }
            return ElementDelta(beforeChanges, afterChanges)
        }
    }
}

/**
 * Cambio de estado del catálogo de niveles por identificador.
 */
data class LevelDelta(
    val before: Map<LevelId, LevelElement?>,
    val after: Map<LevelId, LevelElement?>
) {
    val isEmpty: Boolean
        get() = before.isEmpty() && after.isEmpty()

    companion object {
        val EMPTY: LevelDelta = LevelDelta(emptyMap(), emptyMap())

        fun between(
            before: Map<LevelId, LevelElement>,
            after: Map<LevelId, LevelElement>
        ): LevelDelta {
            val ids = LinkedHashSet<LevelId>()
            ids.addAll(before.keys)
            ids.addAll(after.keys)
            val beforeChanges = LinkedHashMap<LevelId, LevelElement?>()
            val afterChanges = LinkedHashMap<LevelId, LevelElement?>()
            for (id in ids) {
                val b = before[id]
                val a = after[id]
                if (b != a) {
                    beforeChanges[id] = b
                    afterChanges[id] = a
                }
            }
            return LevelDelta(beforeChanges, afterChanges)
        }
    }
}

/**
 * Cambio de estado del catálogo de capas por identificador.
 */
data class LayerDelta(
    val before: Map<LayerId, LayerElement?>,
    val after: Map<LayerId, LayerElement?>
) {
    val isEmpty: Boolean
        get() = before.isEmpty() && after.isEmpty()

    companion object {
        val EMPTY: LayerDelta = LayerDelta(emptyMap(), emptyMap())

        fun between(
            before: Map<LayerId, LayerElement>,
            after: Map<LayerId, LayerElement>
        ): LayerDelta {
            val ids = LinkedHashSet<LayerId>()
            ids.addAll(before.keys)
            ids.addAll(after.keys)
            val beforeChanges = LinkedHashMap<LayerId, LayerElement?>()
            val afterChanges = LinkedHashMap<LayerId, LayerElement?>()
            for (id in ids) {
                val b = before[id]
                val a = after[id]
                if (b != a) {
                    beforeChanges[id] = b
                    afterChanges[id] = a
                }
            }
            return LayerDelta(beforeChanges, afterChanges)
        }
    }
}

/**
 * Cambio de estado del catálogo de materiales por identificador.
 */
data class MaterialDelta(
    val before: Map<MaterialId, MaterialElement?>,
    val after: Map<MaterialId, MaterialElement?>
) {
    val isEmpty: Boolean
        get() = before.isEmpty() && after.isEmpty()

    companion object {
        val EMPTY: MaterialDelta = MaterialDelta(emptyMap(), emptyMap())

        fun between(
            before: Map<MaterialId, MaterialElement>,
            after: Map<MaterialId, MaterialElement>
        ): MaterialDelta {
            val ids = LinkedHashSet<MaterialId>()
            ids.addAll(before.keys)
            ids.addAll(after.keys)
            val beforeChanges = LinkedHashMap<MaterialId, MaterialElement?>()
            val afterChanges = LinkedHashMap<MaterialId, MaterialElement?>()
            for (id in ids) {
                val b = before[id]
                val a = after[id]
                if (b != a) {
                    beforeChanges[id] = b
                    afterChanges[id] = a
                }
            }
            return MaterialDelta(beforeChanges, afterChanges)
        }
    }
}

/**
 * Comando de edición deshacible.
 */
data class EditCommand(
    val label: EditorMessage,
    val delta: ElementDelta,
    val levelDelta: LevelDelta = LevelDelta.EMPTY,
    val layerDelta: LayerDelta = LayerDelta.EMPTY,
    val materialDelta: MaterialDelta = MaterialDelta.EMPTY
)

/**
 * Historial de edición con deshacer/rehacer.
 *
 * Cada operación se registra como un delta de elementos y se deshace o rehace
 * mediante una transacción atómica validada con [FloorPlan.validatePlan], de
 * modo que se preservan identidades, invariantes y atomicidad. El historial
 * detecta modificaciones externas del modelo comparando la revisión conocida
 * con la revisión actual y rechaza deshacer/rehacer sobre un estado obsoleto.
 */
class EditHistory(
    private val capacity: Int = DEFAULT_CAPACITY
) {
    init {
        require(capacity > 0) { "La capacidad del historial debe ser positiva: $capacity" }
    }

    private val undoStack = ArrayDeque<EditCommand>()
    private val redoStack = ArrayDeque<EditCommand>()
    private var knownRevision: Long? = null

    val canUndo: Boolean
        get() = undoStack.isNotEmpty()

    val canRedo: Boolean
        get() = redoStack.isNotEmpty()

    val undoLabel: EditorMessage?
        get() = undoStack.lastOrNull()?.label

    val redoLabel: EditorMessage?
        get() = redoStack.lastOrNull()?.label

    /**
     * Fija la revisión de referencia del modelo (estado inicial de la sesión).
     */
    fun bind(revision: Long) {
        knownRevision = revision
    }

    /**
     * Sincroniza la revisión conocida tras una operación confirmada que no
     * produjo cambios efectivos (por ejemplo, aplicar el mismo valor).
     */
    fun syncRevision(revision: Long) {
        knownRevision = revision
    }

    /**
     * Registra una edición ya confirmada en el modelo.
     */
    fun record(
        label: EditorMessage,
        delta: ElementDelta,
        revisionAfter: Long
    ) {
        record(
            label,
            delta,
            LevelDelta.EMPTY,
            LayerDelta.EMPTY,
            MaterialDelta.EMPTY,
            revisionAfter
        )
    }

    fun record(
        label: EditorMessage,
        delta: ElementDelta,
        levelDelta: LevelDelta,
        revisionAfter: Long
    ) {
        record(
            label,
            delta,
            levelDelta,
            LayerDelta.EMPTY,
            MaterialDelta.EMPTY,
            revisionAfter
        )
    }

    fun record(
        label: EditorMessage,
        delta: ElementDelta,
        levelDelta: LevelDelta,
        layerDelta: LayerDelta,
        materialDelta: MaterialDelta,
        revisionAfter: Long
    ) {
        if (delta.isEmpty && levelDelta.isEmpty && layerDelta.isEmpty && materialDelta.isEmpty) return
        undoStack.addLast(
            EditCommand(label, delta, levelDelta, layerDelta, materialDelta)
        )
        while (undoStack.size > capacity) {
            undoStack.removeFirst()
        }
        redoStack.clear()
        knownRevision = revisionAfter
    }

    /**
     * Deshace la última edición. Devuelve su etiqueta.
     */
    fun undo(model: GeometryModel): EditorMessage {
        val command = undoStack.lastOrNull()
            ?: throw TransactionException("No hay acciones para deshacer")
        checkKnownRevision(model)
        applyDelta(
            model,
            command.delta.before,
            command.levelDelta.before,
            command.layerDelta.before,
            command.materialDelta.before
        )
        undoStack.removeLast()
        redoStack.addLast(command)
        knownRevision = model.currentRevision()
        return command.label
    }

    /**
     * Rehace la última edición deshecha. Devuelve su etiqueta.
     */
    fun redo(model: GeometryModel): EditorMessage {
        val command = redoStack.lastOrNull()
            ?: throw TransactionException("No hay acciones para rehacer")
        checkKnownRevision(model)
        applyDelta(
            model,
            command.delta.after,
            command.levelDelta.after,
            command.layerDelta.after,
            command.materialDelta.after
        )
        redoStack.removeLast()
        undoStack.addLast(command)
        knownRevision = model.currentRevision()
        return command.label
    }

    fun clear() {
        undoStack.clear()
        redoStack.clear()
        knownRevision = null
    }

    private fun checkKnownRevision(model: GeometryModel) {
        val known = knownRevision ?: return
        if (model.currentRevision() != known) {
            throw TransactionException(
                "Historial obsoleto: el modelo cambió fuera del historial " +
                    "(revisión actual ${model.currentRevision()}, esperada $known)"
            )
        }
    }

    private fun applyDelta(
        model: GeometryModel,
        target: Map<GeometryId, GeometryElement?>,
        levelTarget: Map<LevelId, LevelElement?> = emptyMap(),
        layerTarget: Map<LayerId, LayerElement?> = emptyMap(),
        materialTarget: Map<MaterialId, MaterialElement?> = emptyMap()
    ) {
        val tx = model.beginTransaction()
        try {
            for ((id, element) in target) {
                if (element == null) {
                    if (tx.get(id) != null) {
                        tx.applyRemoval(id)
                    }
                } else {
                    tx.applyChange(element)
                }
            }
            for ((id, level) in levelTarget) {
                if (level == null) {
                    if (tx.getLevel(id) != null) {
                        tx.applyLevelRemoval(id)
                    }
                } else {
                    tx.applyLevelChange(level)
                }
            }
            for ((id, layer) in layerTarget) {
                if (layer == null) {
                    if (tx.getLayer(id) != null) {
                        tx.applyLayerRemoval(id)
                    }
                } else {
                    tx.applyLayerChange(layer)
                }
            }
            for ((id, material) in materialTarget) {
                if (material == null) {
                    if (tx.getMaterial(id) != null) {
                        tx.applyMaterialRemoval(id)
                    }
                } else {
                    tx.applyMaterialChange(material)
                }
            }
            tx.validateAll(emptyList(), listOf(FloorPlan::validatePlan))
            tx.commit(model)
        } catch (e: Exception) {
            try {
                tx.rollback()
            } catch (_: Exception) {
                // La transacción ya está cerrada por el fallo de validación.
            }
            throw e
        }
    }

    companion object {
        const val DEFAULT_CAPACITY: Int = 100
    }
}
