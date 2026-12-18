package com.personal.laserplan.editor.application

import com.personal.laserplan.editor.EditorMessage
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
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
 * Comando de edición deshacible.
 */
data class EditCommand(
    val label: EditorMessage,
    val delta: ElementDelta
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
        if (delta.isEmpty) return
        undoStack.addLast(EditCommand(label, delta))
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
        applyDelta(model, command.delta.before)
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
        applyDelta(model, command.delta.after)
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
        target: Map<GeometryId, GeometryElement?>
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
