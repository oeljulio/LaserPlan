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
    private val originalLevels: Map<LevelId, LevelElement> = emptyMap(),
    private val baseRevision: Long,
    private val candidateChanges: MutableMap<GeometryId, GeometryElement> = LinkedHashMap(),
    private val removedIds: MutableSet<GeometryId> = LinkedHashSet(),
    private val candidateLevelChanges: MutableMap<LevelId, LevelElement> = LinkedHashMap(),
    private val removedLevelIds: MutableSet<LevelId> = LinkedHashSet(),
    private val originalLayers: Map<LayerId, LayerElement> = mapOf(LayerId.DEFAULT to LayerElement.DEFAULT),
    private val originalMaterials: Map<MaterialId, MaterialElement> = emptyMap(),
    private val candidateLayerChanges: MutableMap<LayerId, LayerElement> = LinkedHashMap(),
    private val removedLayerIds: MutableSet<LayerId> = LinkedHashSet(),
    private val candidateMaterialChanges: MutableMap<MaterialId, MaterialElement> = LinkedHashMap(),
    private val removedMaterialIds: MutableSet<MaterialId> = LinkedHashSet(),
    private var committed: Boolean = false,
    private var rolledBack: Boolean = false,
    private var validated: Boolean = false,
    private var failed: Boolean = false,
    private var enforceLockedLayerGuard: Boolean = true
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
     * IDs de nivel afectados por esta transacción (cambios + eliminaciones).
     */
    val affectedLevelIds: Set<LevelId>
        get() = (candidateLevelChanges.keys + removedLevelIds).toSet()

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
     * Propone la adición o actualización de un nivel en el candidato.
     */
    fun applyLevelChange(level: LevelElement): TransactionCandidate {
        checkState()
        val id = level.id
        if (removedLevelIds.contains(id)) {
            throw InvalidGeometryException(
                "Reutilización de ID de nivel rechazada: $id fue eliminado en esta transacción"
            )
        }
        if (candidateLevelChanges.containsKey(id) && candidateLevelChanges[id] != level) {
            throw InvalidGeometryException(
                "Colisión de identidad de nivel en la transacción: $id"
            )
        }
        candidateLevelChanges[id] = level
        removedLevelIds.remove(id)
        return this
    }

    /**
     * Propone la eliminación de un nivel en el candidato.
     */
    fun applyLevelRemoval(id: LevelId): TransactionCandidate {
        checkState()
        if (!originalLevels.containsKey(id) && !candidateLevelChanges.containsKey(id)) {
            throw TransactionException(
                "Eliminación de nivel rechazada: el identificador $id no existe en la transacción."
            )
        }
        candidateLevelChanges.remove(id)
        removedLevelIds.add(id)
        return this
    }

    /**
     * Obtiene un nivel del estado candidato, cayendo al snapshot original.
     */
    fun getLevel(id: LevelId): LevelElement? {
        checkState()
        if (removedLevelIds.contains(id)) return null
        return candidateLevelChanges[id] ?: originalLevels[id]
    }

    /**
     * Indica si el candidato contiene cambios para el nivel dado.
     */
    fun hasLevelChangesFor(id: LevelId): Boolean =
        candidateLevelChanges.containsKey(id) || removedLevelIds.contains(id)

    /**
     * Obtiene una vista de solo lectura del estado resultante de los niveles.
     */
    fun previewLevels(): Map<LevelId, LevelElement> {
        checkState()
        val preview = originalLevels.toMutableMap()
        preview.putAll(candidateLevelChanges)
        removedLevelIds.forEach { preview.remove(it) }
        return preview.toMap()
    }

    /**
     * Propone la adición o actualización de una capa en el candidato.
     */
    fun applyLayerChange(layer: LayerElement): TransactionCandidate {
        checkState()
        val id = layer.id
        if (removedLayerIds.contains(id)) {
            throw InvalidGeometryException(
                "Reutilización de ID de capa rechazada: $id fue eliminada en esta transacción"
            )
        }
        if (candidateLayerChanges.containsKey(id) && candidateLayerChanges[id] != layer) {
            throw InvalidGeometryException(
                "Colisión de identidad de capa en la transacción: $id"
            )
        }
        candidateLayerChanges[id] = layer
        removedLayerIds.remove(id)
        return this
    }

    /**
     * Propone la eliminación de una capa en el candidato.
     */
    fun applyLayerRemoval(id: LayerId): TransactionCandidate {
        checkState()
        if (!originalLayers.containsKey(id) && !candidateLayerChanges.containsKey(id)) {
            throw TransactionException(
                "Eliminación de capa rechazada: el identificador $id no existe en la transacción."
            )
        }
        candidateLayerChanges.remove(id)
        removedLayerIds.add(id)
        return this
    }

    fun getLayer(id: LayerId): LayerElement? {
        checkState()
        if (removedLayerIds.contains(id)) return null
        return candidateLayerChanges[id] ?: originalLayers[id]
    }

    /**
     * Obtiene una vista de solo lectura del estado resultante de las capas.
     */
    fun previewLayers(): Map<LayerId, LayerElement> {
        checkState()
        val preview = originalLayers.toMutableMap()
        preview.putAll(candidateLayerChanges)
        removedLayerIds.forEach { preview.remove(it) }
        return preview.toMap()
    }

    /**
     * Propone la adición o actualización de un material en el candidato.
     */
    fun applyMaterialChange(material: MaterialElement): TransactionCandidate {
        checkState()
        val id = material.id
        if (removedMaterialIds.contains(id)) {
            throw InvalidGeometryException(
                "Reutilización de ID de material rechazada: $id fue eliminado en esta transacción"
            )
        }
        if (candidateMaterialChanges.containsKey(id) && candidateMaterialChanges[id] != material) {
            throw InvalidGeometryException(
                "Colisión de identidad de material en la transacción: $id"
            )
        }
        candidateMaterialChanges[id] = material
        removedMaterialIds.remove(id)
        return this
    }

    /**
     * Propone la eliminación de un material en el candidato.
     */
    fun applyMaterialRemoval(id: MaterialId): TransactionCandidate {
        checkState()
        if (!originalMaterials.containsKey(id) && !candidateMaterialChanges.containsKey(id)) {
            throw TransactionException(
                "Eliminación de material rechazada: el identificador $id no existe en la transacción."
            )
        }
        candidateMaterialChanges.remove(id)
        removedMaterialIds.add(id)
        return this
    }

    fun getMaterial(id: MaterialId): MaterialElement? {
        checkState()
        if (removedMaterialIds.contains(id)) return null
        return candidateMaterialChanges[id] ?: originalMaterials[id]
    }

    /**
     * Obtiene una vista de solo lectura del estado resultante de los materiales.
     */
    fun previewMaterials(): Map<MaterialId, MaterialElement> {
        checkState()
        val preview = originalMaterials.toMutableMap()
        preview.putAll(candidateMaterialChanges)
        removedMaterialIds.forEach { preview.remove(it) }
        return preview.toMap()
    }

    /**
     * IDs de capa afectados por esta transacción (cambios + eliminaciones).
     */
    val affectedLayerIds: Set<LayerId>
        get() = (candidateLayerChanges.keys + removedLayerIds).toSet()

    /**
     * IDs de material afectados por esta transacción (cambios + eliminaciones).
     */
    val affectedMaterialIds: Set<MaterialId>
        get() = (candidateMaterialChanges.keys + removedMaterialIds).toSet()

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
        if (validated) {
            throw TransactionException("La transacción ya ha sido validada. Cree una nueva para reintentar.")
        }

        val preview = preview()
        val previewLevels = previewLevels()
        val previewLayers = previewLayers()
        val previewMaterials = previewMaterials()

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
        val incoherentLevels = previewLevels.filter { (id, level) -> id != level.id }.toList()
        if (incoherentLevels.isNotEmpty()) {
            markFailed()
            throw TransactionException(
                "Validación técnica fallida: incoherencia entre clave de nivel e ID de nivel. " +
                    "Entradas incoherentes: ${incoherentLevels.map { "${it.first} -> ${it.second.id}" }.joinToString(", ")}"
            )
        }
        val incoherentLayers = previewLayers.filter { (id, layer) -> id != layer.id }.toList()
        if (incoherentLayers.isNotEmpty()) {
            markFailed()
            throw TransactionException(
                "Validación técnica fallida: incoherencia entre clave de capa e ID de capa. " +
                    "Entradas incoherentes: ${incoherentLayers.map { "${it.first} -> ${it.second.id}" }.joinToString(", ")}"
            )
        }
        val incoherentMaterials = previewMaterials.filter { (id, material) -> id != material.id }.toList()
        if (incoherentMaterials.isNotEmpty()) {
            markFailed()
            throw TransactionException(
                "Validación técnica fallida: incoherencia entre clave de material e ID de material. " +
                    "Entradas incoherentes: ${incoherentMaterials.map { "${it.first} -> ${it.second.id}" }.joinToString(", ")}"
            )
        }
        try {
            LevelPlan.validateLevels(previewLevels)
            LevelPlan.validateElementLevelReferences(preview, previewLevels)
            LayerPlan.validateLayers(previewLayers)
            MaterialPlan.validateMaterials(previewMaterials)
            LayerPlan.validateElementLayerReferences(preview, previewLayers)
            MaterialPlan.validateElementMaterialReferences(preview, previewMaterials)
            validateNoLockedLayerMutations(
                preview,
                previewLayers
            )
        } catch (e: Exception) {
            markFailed()
            throw e
        }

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
     * Confirma la transacción de forma atómica: valida el ciclo de vida y la
     * revisión base, y publica el resultado en el modelo bajo un único bloqueo.
     *
     * Al ejecutarse comprobación de revisión y publicación dentro del mismo
     * monitor del modelo, dos transacciones iniciadas desde la misma revisión
     * no pueden confirmarse ambas: la segunda se rechaza como obsoleta.
     *
     * Lanza [TransactionException] si la transacción está cerrada, no validada,
     * o si la revisión del modelo ha cambiado (transacción obsoleta).
     */
    fun commit(model: GeometryModel): Map<GeometryId, GeometryElement> =
        model.applyCommittedTransaction(this)

    /**
     * Comprueba lifecycle y revisión base con el bloqueo del modelo ya adquirido
     * por [GeometryModel.applyCommittedTransaction] y devuelve el estado
     * resultante sin publicarlo ni marcar la transacción como confirmada.
     */
    internal fun validateCommitLocked(model: GeometryModel): Map<GeometryId, GeometryElement> {
        checkState()
        if (!validated) {
            throw TransactionException("La transacción debe validarse (validateAll) antes de confirmarse.")
        }
        val currentRevision = model.currentRevision()
        if (currentRevision != baseRevision) {
            throw TransactionException(
                "Transacción obsoleta: la revisión del modelo ($currentRevision) difiere de la base ($baseRevision). " +
                "Otra transacción ha modificado el modelo. Cree una nueva transacción."
            )
        }
        // preview() exige transacción abierta; se obtiene antes de marcar committed.
        return preview()
    }

    /**
     * Permite a la carga/sustitución atómica de un proyecto restaurar el
     * estado persistido (incluidas capas bloqueadas con elementos) sin que la
     * guardia de bloqueo impida la importación del documento ya validado.
     * No debe usarse para ediciones de usuario.
     */
    fun allowLockedLayerMutationsForProjectLoad(): TransactionCandidate {
        checkState()
        enforceLockedLayerGuard = false
        return this
    }

    /**
     * Rechaza cualquier transacción que cree, modifique o elimine un elemento
     * cuya capa original o destino esté bloqueada (incluidas cascadas
     * topológicas que cambian paredes, huecos, habitaciones o vértices).
     */
    private fun validateNoLockedLayerMutations(
        preview: Map<GeometryId, GeometryElement>,
        previewLayers: Map<LayerId, LayerElement>
    ) {
        if (!enforceLockedLayerGuard) return
        for ((id, original) in originalSnapshot) {
            val updated = preview[id]
            if (updated == original) continue
            val originalLocked = original.layerId?.let { originalLayers[it]?.locked } == true
            if (originalLocked) {
                throw TransactionException(
                    "No se puede modificar el elemento $id: su capa ${original.layerId} está bloqueada"
                )
            }
            val targetLocked = updated?.layerId?.let { previewLayers[it]?.locked } == true
            if (targetLocked) {
                throw TransactionException(
                    "No se puede modificar el elemento $id en la capa bloqueada ${updated?.layerId}"
                )
            }
        }
        for ((id, updated) in preview) {
            if (originalSnapshot.containsKey(id)) continue
            val targetLocked = updated.layerId?.let { previewLayers[it]?.locked } == true
            if (targetLocked) {
                throw TransactionException(
                    "No se puede añadir el elemento $id a la capa bloqueada ${updated.layerId}"
                )
            }
        }
    }

    /**
     * Devuelve el estado validado de niveles para publicarlo junto al de
     * elementos en el commit atómico.
     */
    internal fun validatedLevelsLocked(): Map<LevelId, LevelElement> = previewLevels()

    internal fun validatedLayersLocked(): Map<LayerId, LayerElement> = previewLayers()

    internal fun validatedMaterialsLocked(): Map<MaterialId, MaterialElement> = previewMaterials()

    /**
     * Marca la transacción como confirmada una vez publicado el resultado.
     */
    internal fun markCommitted() {
        committed = true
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
        val levelSnapshot = model.snapshotLevels()
        TransactionCandidate(
            snapshot,
            levelSnapshot,
            model.currentRevision(),
            originalLayers = model.snapshotLayers(),
            originalMaterials = model.snapshotMaterials()
        )
    }
}