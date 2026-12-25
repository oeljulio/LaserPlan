package com.personal.laserplan.geometry.bim

import java.util.Collections

/**
 * Comandos declarativos del documento. Los comandos describen cambios semánticos;
 * nunca mutan directamente una escena, huella o estructura JTS.
 */
sealed interface BimCommand {
    /** Agrupa cambios relacionados para validarlos y publicarlos como una sola revisión. */
    class Batch(commands: List<BimCommand>) : BimCommand {
        val commands: List<BimCommand> = Collections.unmodifiableList(ArrayList(commands))
    }
    /** Crea o sustituye un nivel identificado. */
    data class PutLevel(val value: BimLevel) : BimCommand
    /** Elimina un nivel si ninguna entidad conserva referencias a él. */
    data class RemoveLevel(val id: BimLevelId) : BimCommand
    /** Crea o mueve un nodo topológico; las referencias conectadas permanecen explícitas. */
    data class PutNode(val value: BimNode) : BimCommand
    /** Elimina un nodo si no está referenciado por muros o espacios. */
    data class RemoveNode(val id: BimNodeId) : BimCommand
    /** Crea o sustituye un segmento muro con sus nodos compartidos. */
    data class PutWall(val value: BimWall) : BimCommand
    /** Elimina un muro si antes se resuelven huecos y espacios dependientes. */
    data class RemoveWall(val id: BimWallId) : BimCommand
    /** Crea o sustituye un hueco asociado a un único muro anfitrión. */
    data class PutOpening(val value: BimOpening) : BimCommand
    /** Elimina un hueco. */
    data class RemoveOpening(val id: BimOpeningId) : BimCommand
    /** Crea o sustituye un espacio delimitado por nodos y muros existentes. */
    data class PutSpace(val value: BimSpace) : BimCommand
    /** Elimina un espacio. */
    data class RemoveSpace(val id: BimSpaceId) : BimCommand
    /** Crea o sustituye una anotación documental. */
    data class PutDocumentation(val value: BimDocumentationItem) : BimCommand
    /** Elimina una anotación documental. */
    data class RemoveDocumentation(val id: BimDocumentationId) : BimCommand
    /** Crea o sustituye una primitiva gráfica independiente del modelo. */
    data class PutDrafting(val value: BimDraftingItem) : BimCommand
    /** Elimina una primitiva gráfica. */
    data class RemoveDrafting(val id: BimDraftingId) : BimCommand
    /** Registra o sustituye metadatos de origen de un parámetro fuente existente. */
    data class PutParameterProvenance(val value: BimParameterProvenance) : BimCommand
    /** Elimina metadatos de origen sin alterar el valor BIM. */
    data class RemoveParameterProvenance(val elementId: String, val parameterId: String) : BimCommand
}

/**
 * ChangeSet confirmado. Undo y Redo aplican el comando inverso/directo como
 * una revisión nueva; nunca rebobinan ni reescriben el historial del documento.
 */
class BimChangeSet(
    val sourceRevision: Long,
    val committedRevision: Long,
    val forwardCommand: BimCommand,
    val inverseCommand: BimCommand,
    changedElementIds: List<String>
) {
    val changedElementIds: List<String> = Collections.unmodifiableList(ArrayList(changedElementIds))
}

/** Resultado atómico de una edición validada, con el nuevo snapshot y sus diagnósticos. */
class BimCommandResult(
    val document: BimDocument,
    val changeSet: BimChangeSet,
    diagnostics: List<BimDiagnostic>
) {
    val diagnostics: List<BimDiagnostic> = Collections.unmodifiableList(ArrayList(diagnostics))
}

/**
 * Motor único de comandos BIM. Construye un candidato aislado, valida el
 * documento completo y publica una revisión solo si todas las operaciones
 * del lote son válidas y la revisión de origen sigue siendo la esperada.
 */
object BimCommandProcessor {
    /** Ejecuta un comando si la revisión esperada coincide y publica un snapshot válido. */
    fun execute(
        document: BimDocument,
        command: BimCommand,
        expectedRevision: Long = document.revision
    ): BimCommandResult = apply(document, command, expectedRevision, restoring = false)

    /**
     * Aplica el comando inverso de un cambio ya aceptado. Solo difiere en que puede
     * reponer una ventana heredada sin alféizar; crear una nueva sigue prohibido.
     */
    internal fun restore(document: BimDocument, command: BimCommand): BimCommandResult =
        apply(document, command, document.revision, restoring = true)

    private fun apply(
        document: BimDocument,
        command: BimCommand,
        expectedRevision: Long,
        restoring: Boolean
    ): BimCommandResult {
        if (document.revision != expectedRevision) {
            throw BimModelException(
                "Conflicto de revisión: esperada " + expectedRevision +
                    ", disponible " + document.revision + "."
            )
        }
        val commands = flatten(command)
        if (commands.isEmpty()) throw BimModelException("Un comando vacío no crea una revisión.")
        val levels = LinkedHashMap(document.levelStore)
        val nodes = LinkedHashMap(document.nodeStore)
        val walls = LinkedHashMap(document.wallStore)
        val openings = LinkedHashMap(document.openingStore)
        val spaces = LinkedHashMap(document.spaceStore)
        val documentation = LinkedHashMap(document.documentationStore)
        val drafting = LinkedHashMap(document.draftingStore)
        val provenance = LinkedHashMap(document.parameterProvenanceStore)
        val inverses = ArrayList<BimCommand>()
        val changedIds = LinkedHashSet<String>()

        for (item in commands) {
            when (item) {
                is BimCommand.Batch -> error("Los lotes anidados deben aplanarse.")
                is BimCommand.PutLevel -> {
                    val previous = levels.put(item.value.id, item.value)
                    inverses.add(if (previous == null) BimCommand.RemoveLevel(item.value.id) else BimCommand.PutLevel(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveLevel -> {
                    val previous = levels.remove(item.id) ?: throw BimModelException("No existe el nivel " + item.id.value + ".")
                    inverses.add(BimCommand.PutLevel(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutNode -> {
                    val previous = nodes.put(item.value.id, item.value)
                    inverses.add(if (previous == null) BimCommand.RemoveNode(item.value.id) else BimCommand.PutNode(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveNode -> {
                    val previous = nodes.remove(item.id) ?: throw BimModelException("No existe el nodo " + item.id.value + ".")
                    inverses.add(BimCommand.PutNode(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutWall -> {
                    val previous = walls.put(item.value.id, item.value)
                    inverses.add(if (previous == null) BimCommand.RemoveWall(item.value.id) else BimCommand.PutWall(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveWall -> {
                    val previous = walls.remove(item.id) ?: throw BimModelException("No existe el muro " + item.id.value + ".")
                    inverses.add(BimCommand.PutWall(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutOpening -> {
                    val previous = openings[item.value.id]
                    if (!restoring && previous == null && item.value.type == BimOpeningType.WINDOW &&
                        item.value.sillHeightMm !is BimSillHeight.Defined
                    ) throw BimModelException("Una ventana nueva requiere alféizar explícito.")
                    if (item.value.type != BimOpeningType.WINDOW &&
                        item.value.sillHeightMm != BimSillHeight.Defined(0.0)
                    ) throw BimModelException("Puertas y pasos requieren alféizar definido en 0 mm.")
                    openings[item.value.id] = item.value
                    inverses.add(if (previous == null) BimCommand.RemoveOpening(item.value.id) else BimCommand.PutOpening(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveOpening -> {
                    val previous = openings.remove(item.id) ?: throw BimModelException("No existe el hueco " + item.id.value + ".")
                    inverses.add(BimCommand.PutOpening(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutSpace -> {
                    val previous = spaces.put(item.value.id, item.value)
                    inverses.add(if (previous == null) BimCommand.RemoveSpace(item.value.id) else BimCommand.PutSpace(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveSpace -> {
                    val previous = spaces.remove(item.id) ?: throw BimModelException("No existe el espacio " + item.id.value + ".")
                    inverses.add(BimCommand.PutSpace(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutDocumentation -> {
                    val previous = documentation.put(item.value.id, item.value)
                    inverses.add(if (previous == null) BimCommand.RemoveDocumentation(item.value.id) else BimCommand.PutDocumentation(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveDocumentation -> {
                    val previous = documentation.remove(item.id) ?: throw BimModelException("No existe la anotación " + item.id.value + ".")
                    inverses.add(BimCommand.PutDocumentation(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutDrafting -> {
                    val previous = drafting.put(item.value.id, item.value)
                    inverses.add(if (previous == null) BimCommand.RemoveDrafting(item.value.id) else BimCommand.PutDrafting(previous))
                    changedIds.add(item.value.id.value)
                }
                is BimCommand.RemoveDrafting -> {
                    val previous = drafting.remove(item.id) ?: throw BimModelException("No existe la primitiva gráfica " + item.id.value + ".")
                    inverses.add(BimCommand.PutDrafting(previous))
                    changedIds.add(item.id.value)
                }
                is BimCommand.PutParameterProvenance -> {
                    val value = item.value
                    val key = value.elementId to value.parameterId
                    val previous = provenance.put(key, value)
                    inverses.add(if (previous == null) {
                        BimCommand.RemoveParameterProvenance(value.elementId, value.parameterId)
                    } else BimCommand.PutParameterProvenance(previous))
                    changedIds.add(value.elementId)
                }
                is BimCommand.RemoveParameterProvenance -> {
                    val key = item.elementId to item.parameterId
                    val previous = provenance.remove(key)
                        ?: throw BimModelException("No existe procedencia para " + item.elementId + "/" + item.parameterId + ".")
                    inverses.add(BimCommand.PutParameterProvenance(previous))
                    changedIds.add(item.elementId)
                }
            }
        }

        val currentSources = BimNumericParameterIds.sourceValues(
            document.evolve(levels = levels, nodes = nodes, walls = walls, openings = openings,
                spaces = spaces, documentation = documentation, drafting = drafting, parameterProvenance = emptyMap())
        )
        val originalSources = BimNumericParameterIds.sourceValues(document)
        val invalidated = document.parameterProvenanceStore.values.filter { record ->
            val key = record.elementId to record.parameterId
            provenance[key] == record &&
                originalSources[key] != currentSources[key]
        }
        for (record in invalidated) {
            provenance.remove(record.elementId to record.parameterId)
            inverses.add(BimCommand.PutParameterProvenance(record))
        }

        val candidate = document.evolve(
            revision = document.nextRevision(),
            levels = levels,
            nodes = nodes,
            walls = walls,
            openings = openings,
            spaces = spaces,
            documentation = documentation,
            drafting = drafting,
            parameterProvenance = provenance
        )
        val diagnostics = BimDocumentValidator.validate(candidate)
        val errors = diagnostics.filter { it.severity == BimDiagnosticSeverity.ERROR }
        if (errors.isNotEmpty()) throw BimModelException(errors.joinToString("; ") { it.code + ": " + it.message })
        // Contrato BIM-3 §5: un conflicto UNSET heredado se conserva al cargar,
        // pero ningún comando puede crear ni modificar un hueco que participe en él.
        val newConflicts = diagnostics.filter { diagnostic ->
            diagnostic.code == "OPENING_UNSET_CONFLICT" && diagnostic.elementIds.take(2).any {
                val id = BimOpeningId(it)
                candidate.openingStore[id] != document.openingStore[id]
            }
        }
        if (newConflicts.isNotEmpty()) {
            throw BimModelException(newConflicts.joinToString("; ") { it.code + ": " + it.message })
        }

        val forward = freezeCommand(command)
        val inverseOrdered = inverses.asReversed().map(::freezeCommand)
        val inverse = if (inverseOrdered.size == 1) inverseOrdered.single() else BimCommand.Batch(inverseOrdered)
        return BimCommandResult(
            candidate,
            BimChangeSet(
                sourceRevision = document.revision,
                committedRevision = candidate.revision,
                forwardCommand = forward,
                inverseCommand = inverse,
                changedElementIds = changedIds.toList()
            ),
            diagnostics
        )
    }

    /** Revierte un ChangeSet como una revisión compensatoria nueva. */
    fun undo(document: BimDocument, changeSet: BimChangeSet): BimCommandResult {
        if (document.revision != changeSet.committedRevision) {
            throw BimModelException("Undo rechazado: el ChangeSet no corresponde a la revisión vigente.")
        }
        return restore(document, changeSet.inverseCommand)
    }

    /** Reaplica el comando original como una revisión compensatoria nueva. */
    fun redo(document: BimDocument, undoChangeSet: BimChangeSet): BimCommandResult {
        if (document.revision != undoChangeSet.committedRevision) {
            throw BimModelException("Redo rechazado: el ChangeSet de Undo no corresponde a la revisión vigente.")
        }
        return restore(document, undoChangeSet.inverseCommand)
    }

    private fun flatten(command: BimCommand): List<BimCommand> =
        when (command) {
            is BimCommand.Batch -> command.commands.flatMap(::flatten)
            else -> listOf(command)
        }

    /** Congela los contenedores mutables para que Undo/Redo no dependan del llamador. */
    private fun freezeCommand(command: BimCommand): BimCommand = when (command) {
        is BimCommand.Batch -> BimCommand.Batch(command.commands.map(::freezeCommand))
        is BimCommand.PutSpace -> BimCommand.PutSpace(
            command.value.copy(
                boundaryNodeIds = Collections.unmodifiableList(ArrayList(command.value.boundaryNodeIds)),
                boundaryWallIds = Collections.unmodifiableList(ArrayList(command.value.boundaryWallIds))
            )
        )
        is BimCommand.PutDrafting -> {
            val value = command.value
            if (value is BimDraftingPolyline) {
                BimCommand.PutDrafting(value.copy(points = Collections.unmodifiableList(ArrayList(value.points))))
            } else command
        }
        else -> command
    }
}

/** Transición preparada del historial: nada cambia hasta que alguien la adopte. */
data class BimHistoryStep(val result: BimCommandResult, val history: BimHistory)

/**
 * Historial inmutable: documento vigente y pilas Undo/Redo. Cada operación
 * devuelve la transición candidata sin modificar este valor, de modo que un
 * fallo posterior (p. ej. una derivación obligatoria) no mueve las pilas.
 *
 * Undo y Redo aplican el comando inverso sobre la revisión vigente y crean una
 * revisión nueva. El orden LIFO garantiza que el contenido es el que dejó la
 * operación compensada, aunque su número de revisión sea anterior.
 */
class BimHistory private constructor(
    val document: BimDocument,
    private val undoStack: List<BimChangeSet>,
    private val redoStack: List<BimChangeSet>,
    private val maxDepth: Int
) {
    val canUndo: Boolean get() = undoStack.isNotEmpty()
    val canRedo: Boolean get() = redoStack.isNotEmpty()

    /** Prepara un comando; adoptarlo invalida la pila Redo. */
    fun execute(command: BimCommand): BimHistoryStep {
        val result = BimCommandProcessor.execute(document, command)
        return step(result, (undoStack + result.changeSet).takeLast(maxDepth), emptyList())
    }

    /** Prepara deshacer la última operación, o devuelve null si no la hay. */
    fun undo(): BimHistoryStep? {
        val previous = undoStack.lastOrNull() ?: return null
        val result = BimCommandProcessor.restore(document, previous.inverseCommand)
        return step(result, undoStack.dropLast(1), redoStack + result.changeSet)
    }

    /** Prepara rehacer la última operación deshecha, o devuelve null. */
    fun redo(): BimHistoryStep? {
        val previousUndo = redoStack.lastOrNull() ?: return null
        val result = BimCommandProcessor.restore(document, previousUndo.inverseCommand)
        return step(result, undoStack + result.changeSet, redoStack.dropLast(1))
    }

    private fun step(result: BimCommandResult, undo: List<BimChangeSet>, redo: List<BimChangeSet>) =
        BimHistoryStep(result, BimHistory(result.document, undo, redo, maxDepth))

    companion object {
        /** Historial vacío sobre un documento. */
        fun of(document: BimDocument, maxDepth: Int = 100): BimHistory {
            require(maxDepth > 0)
            return BimHistory(document, emptyList(), emptyList(), maxDepth)
        }
    }
}

/**
 * Historial JVM mínimo y serializado sobre [BimHistory]. Limita la retención de
 * cambios; las operaciones deshacen/rehacen mediante comandos compensatorios.
 * No publica derivaciones: para eso, `BimDerivationCoordinator`.
 */
class BimCommandHistory(
    initialDocument: BimDocument,
    maxDepth: Int = 100
) {
    @Volatile
    private var history = BimHistory.of(initialDocument, maxDepth)

    val document: BimDocument get() = history.document

    /** Ejecuta y registra un comando; una nueva edición invalida la pila Redo. */
    @Synchronized
    fun execute(command: BimCommand): BimCommandResult = adopt(history.execute(command))

    /** Deshace la última operación disponible o devuelve null. */
    @Synchronized
    fun undo(): BimCommandResult? = history.undo()?.let(::adopt)

    /** Rehace la última operación deshecha o devuelve null. */
    @Synchronized
    fun redo(): BimCommandResult? = history.redo()?.let(::adopt)

    /** Indica si existe una operación que pueda deshacerse. */
    fun canUndo(): Boolean = history.canUndo
    /** Indica si existe una operación que pueda rehacerse. */
    fun canRedo(): Boolean = history.canRedo

    private fun adopt(step: BimHistoryStep): BimCommandResult {
        history = step.history
        return step.result
    }
}
