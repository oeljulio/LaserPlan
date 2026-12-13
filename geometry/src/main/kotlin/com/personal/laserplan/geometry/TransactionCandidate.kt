package com.personal.laserplan.geometry

import java.util.LinkedHashMap
import java.util.LinkedHashSet

/**
 * Estado candidato de una transacción.
 *
 * Mantiene un snapshot del estado original y las operaciones propuestas.
 * Solo se fusiona con el modelo real mediante commit() tras validación exitosa.
 * Implementa optimistic locking: captura la revisión base y la valida al confirmar.
 *
 * Ciclo de vida:
 * - Abierta: se pueden aplicar cambios (applyChange, applyRemoval) y validar.
 * - Validada: validateAll() ejecutado sin errores; commit() permitido.
 * - Fallida: validateAll() lanzó excepción; transacción cerrada, solo rollback() permitido una vez.
 * - Confirmada: commit() exitoso; transacción cerrada.
 * - Descartada: rollback() llamado; transacción cerrada.
 *
 * Cualquier operación sobre una transacción cerrada lanza TransactionException.
 */
class TransactionCandidate internal constructor(
    private val originalSnapshot: Map<GeometryId, GeometryElement>,
    private val baseRevision: Long,
    private val candidateChanges: MutableMap<GeometryId, GeometryElement> = LinkedHashMap(),
    private val removedIds: MutableSet<GeometryId> = LinkedHashSet(),
    private var committed: Boolean = false,
    private var rolledBack: Boolean = false,
    private var validated: Boolean = false,
    private var failed: Boolean = false
) {

    /**
     * Revisión del modelo en el momento de crear la transacción.
     */
    val revisionBase: Long = baseRevision

    /**
     * IDs afectados por esta transacción (cambios + eliminaciones).
     */
    val affectedIds: Set<GeometryId>
        get() = (candidateChanges.keys + removedIds).toSet()

    /**
     * Propone la adición o actualización de un elemento en el candidato.
     *
     * Lanza [TransactionException] si la transacción está cerrada.
     * Lanza [InvalidGeometryException] si el elemento tiene un ID que colisiona
     * con otro cambio en la misma transacción.
     * Lanza [InvalidGeometryException] si se intenta reutilizar un ID que fue
     * eliminado en esta misma transacción (reutilización de ID rechazada).
     */
    fun applyChange(element: GeometryElement): TransactionCandidate {
        checkState()
        val id = element.id

        // Rechazar reutilización de ID que fue eliminado en esta transacción
        if (removedIds.contains(id)) {
            throw InvalidGeometryException(
                "Reutilización de ID rechazada: el identificador $id fue eliminado en esta transacción y no puede reutilizarse."
            )
        }

        // Detectar colisión con otro cambio en la misma transacción
        if (candidateChanges.containsKey(id) && candidateChanges[id] != element) {
            throw InvalidGeometryException(
                "Colisión de identidad en la transacción: se intenta aplicar dos elementos distintos con el mismo id=$id"
            )
        }

        // Detectar si el ID ya existe en el snapshot original pero el elemento es diferente
        if (originalSnapshot.containsKey(id) && originalSnapshot[id] != element) {
            // Se permite modificar un elemento existente (no es un alta nueva)
            // Se validará en commit que no haya conflicto con el estado actual del modelo
        }

        candidateChanges[id] = element
        removedIds.remove(id)
        return this
    }

    /**
     * Propone la eliminación de un elemento en el candidato.
     *
     * Lanza [TransactionException] si la transacción está cerrada.
     * Lanza [TransactionException] si el ID no existe en el snapshot original
     * ni en los cambios propuestos (no existe en la transacción).
     */
    fun applyRemoval(id: GeometryId): TransactionCandidate {
        checkState()
        // El ID debe existir en el snapshot original o en los cambios propuestos
        if (!originalSnapshot.containsKey(id) && !candidateChanges.containsKey(id)) {
            throw TransactionException(
                "Eliminación rechazada: el identificador $id no existe en la transacción."
            )
        }
        candidateChanges.remove(id)
        removedIds.add(id)
        return this
    }

    /**
     * Obtiene un elemento del estado candidato, cayendo al snapshot original.
     *
     * Lanza [TransactionException] si la transacción está cerrada.
     */
    fun get(id: GeometryId): GeometryElement? {
        checkState()
        if (removedIds.contains(id)) return null
        return candidateChanges[id] ?: originalSnapshot[id]
    }

    /**
     * Verifica si el candidato contiene cambios para el id dado.
     */
    fun hasChangesFor(id: GeometryId): Boolean {
        return candidateChanges.containsKey(id) || removedIds.contains(id)
    }

    /**
     * Obtiene una vista de solo lectura del estado resultante de la transacción.
     * El mapa devuelto es inmutable y coherente con el estado candidato.
     *
     * Lanza [TransactionException] si la transacción está cerrada.
     */
    fun preview(): Map<GeometryId, GeometryElement> {
        checkState()
        val preview = originalSnapshot.toMutableMap()
        preview.putAll(candidateChanges)
        removedIds.forEach { preview.remove(it) }
        return preview.toMap()
    }

    /**
     * Valida el estado candidato ejecutando validadores técnicos y de dominio.
     *
     * Ejecuta siempre la validación técnica integrada (integridad estructural)
     * antes de los validadores proporcionados por el llamante.
     *
     * Lanza la primera excepción que falle.
     * Si algún validador falla, la transacción queda marcada como fallida
     * y cerrada: no puede confirmarse ni descartarse; el estado original permanece intacto.
     *
     * Lanza [TransactionException] si la transacción está cerrada o ya validada.
     * Lanza la excepción del validador que falle (InvalidGeometryException, TransactionException, etc.).
     */
    fun validateAll(
        technicalValidators: List<(Map<GeometryId, GeometryElement>) -> Unit>,
        domainValidators: List<(Map<GeometryId, GeometryElement>) -> Unit>
    ): TransactionCandidate {
        checkState()
        require(!validated) { "La transacción ya ha sido validada. Cree una nueva para reintentar." }

        val preview = preview()

        // 1. Validación técnica integrada (integridad estructural mínima)
        // Verifica coherencia entre claves del mapa e IDs de elementos
        val incoherentEntries = preview.filter { (id, element) -> id != element.id }.toList()
        if (incoherentEntries.isNotEmpty()) {
            markFailed()
            throw TransactionException(
                "Validación técnica fallida: incoherencia entre clave de mapa e ID de elemento. " +
                "Entradas incoherentes: ${incoherentEntries.map { "${it.first} -> ${it.second.id}" }.joinToString(", ")}"
            )
        }
        // Nota: Map<GeometryId, GeometryElement> no permite valores null por tipado,
        // por lo que la comprobación de nulidad es redundante y se omite.

        // 2. Validadores técnicos adicionales (proporcionados por el llamante)
        technicalValidators.forEach { validator ->
            try {
                validator(preview)
            } catch (e: Exception) {
                markFailed()
                throw e
            }
        }

        // 3. Validadores de dominio (invariantes geométricas/topológicas)
        domainValidators.forEach { validator ->
            try {
                validator(preview)
            } catch (e: Exception) {
                markFailed()
                throw e
            }
        }

        validated = true
        return this
    }

    /**
     * Confirma la transacción, devolviendo el mapa resultante para que el modelo lo aplique.
     * Solo puede llamarse una vez, tras validateAll() sin excepciones, y si la revisión
     * del modelo coincide con la capturada al iniciar la transacción (optimistic locking).
     *
     * Lanza [TransactionException] si la transacción está cerrada, no validada,
     * o si la revisión del modelo ha cambiado (transacción obsoleta).
     */
    fun commit(model: GeometryModel): Map<GeometryId, GeometryElement> {
        // La validación de revisión y la aplicación deben ser atómicas
        return synchronized(model) {
            // Verificación exhaustiva con mensajes detallados
            if (committed || rolledBack || failed) {
                val msg = "checkState falló: committed=$committed, rolledBack=$rolledBack, failed=$failed"
                System.err.println("TX COMMIT ERROR: $msg")
                throw TransactionException(msg)
            }
            if (!validated) {
                val msg = "require(validated) falló: validated=$validated, committed=$committed, rolledBack=$rolledBack, failed=$failed"
                System.err.println("TX COMMIT ERROR: $msg")
                throw TransactionException(msg)
            }
            if (committed) {
                val msg = "require(!committed) falló: committed=$committed"
                System.err.println("TX COMMIT ERROR: $msg")
                throw TransactionException(msg)
            }
            if (rolledBack) {
                val msg = "require(!rolledBack) falló: rolledBack=$rolledBack"
                System.err.println("TX COMMIT ERROR: $msg")
                throw TransactionException(msg)
            }
            if (failed) {
                val msg = "require(!failed) falló: failed=$failed"
                System.err.println("TX COMMIT ERROR: $msg")
                throw TransactionException(msg)
            }

            // Optimistic locking: verificar que la revisión no ha cambiado
            val currentRevision = model.currentRevision()
            if (currentRevision != baseRevision) {
                val msg = "Optimistic locking falló: currentRevision=$currentRevision, baseRevision=$baseRevision, diff=${currentRevision - baseRevision}"
                System.err.println("TX COMMIT ERROR: $msg")
                throw TransactionException(msg)
            }

            committed = true
            preview()
        }
    }

    /**
     * Descarta la transacción sin aplicar cambios.
     * Invalida la transacción para que no pueda reutilizarse.
     *
     * Lanza [TransactionException] si la transacción ya está cerrada (commit/rollback/fallo).
     */
    fun rollback(): TransactionCandidate {
        // Permitir rollback solo si no está committed ni ya rolledBack
        // Si failed=true (validación fallida), rollback NO está permitido
        if (committed || rolledBack || failed) {
            throw TransactionException(
                "Rollback rechazado: la transacción ya ha finalizado (commit/rollback/fallo)."
            )
        }
        rolledBack = true
        return this
    }

    private fun checkState() {
        if (committed || rolledBack || failed) {
            throw TransactionException(
                "La transacción ya ha finalizado (commit/rollback/fallo). Cree una nueva."
            )
        }
    }

    /**
     * Marca la transacción como fallida (llamado internamente cuando validateAll falla).
     */
    internal fun markFailed() {
        failed = true
    }
}

/**
 * Construye un TransactionCandidate a partir del estado actual del modelo.
 * Captura el snapshot actual y la revisión base bajo el mismo bloqueo.
 */
fun TransactionCandidate.fromModel(model: GeometryModel): TransactionCandidate {
    return synchronized(model) {
        val snapshot = model.snapshot() // ya devuelve copia inmutable
        TransactionCandidate(snapshot, model.currentRevision())
    }
}