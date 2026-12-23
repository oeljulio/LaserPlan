package com.personal.laserplan.geometry.bim

/**
 * Comandos declarativos del documento. Los comandos describen cambios semánticos;
 * nunca mutan directamente una escena, huella o estructura JTS.
 */
sealed interface BimCommand {
    /** Agrupa cambios relacionados para validarlos y publicarlos como una sola revisión. */
    data class Batch(val commands: List<BimCommand>) : BimCommand
    data class PutLevel(val value: BimLevel) : BimCommand
    data class RemoveLevel(val id: BimLevelId) : BimCommand
    data class PutNode(val value: BimNode) : BimCommand
    data class RemoveNode(val id: BimNodeId) : BimCommand
    data class PutWall(val value: BimWall) : BimCommand
    data class RemoveWall(val id: BimWallId) : BimCommand
    data class PutOpening(val value: BimOpening) : BimCommand
    data class RemoveOpening(val id: BimOpeningId) : BimCommand
    data class PutSpace(val value: BimSpace) : BimCommand
    data class RemoveSpace(val id: BimSpaceId) : BimCommand
    data class PutDocumentation(val value: BimDocumentationItem) : BimCommand
    data class RemoveDocumentation(val id: BimDocumentationId) : BimCommand
    data class PutDrafting(val value: BimDraftingItem) : BimCommand
    data class RemoveDrafting(val id: BimDraftingId) : BimCommand
}

/**
 * ChangeSet confirmado. Undo y Redo aplican el comando inverso/directo como
 * una revisión nueva; nunca rebobinan ni reescriben el historial del documento.
 */
data class BimChangeSet(
    val sourceRevision: Long,
    val committedRevision: Long,
    val forwardCommand: BimCommand,
    val inverseCommand: BimCommand,
    val changedElementIds: List<String>
)

/** Resultado atómico de un comando. */
data class BimCommandResult(
    val document: BimDocument,
    val changeSet: BimChangeSet,
    val diagnostics: List<BimDiagnostic>
)

/**
 * Motor único de comandos BIM. Construye un candidato aislado, valida el
 * documento completo y publica una revisión solo si todas las operaciones
 * del lote son válidas y la revisión de origen sigue siendo la esperada.
 */
object BimCommandProcessor {
    fun execute(
        document: BimDocument,
        command: BimCommand,
        expectedRevision: Long = document.revision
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
                    if (previous == null && item.value.type == BimOpeningType.WINDOW &&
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
            }
        }

        val candidate = document.evolve(
            revision = document.nextRevision(),
            levels = levels,
            nodes = nodes,
            walls = walls,
            openings = openings,
            spaces = spaces,
            documentation = documentation,
            drafting = drafting
        )
        val diagnostics = BimDocumentValidator.validate(candidate)
        val errors = diagnostics.filter { it.severity == BimDiagnosticSeverity.ERROR }
        if (errors.isNotEmpty()) throw BimModelException(errors.joinToString("; ") { it.code + ": " + it.message })

        val forward = if (command is BimCommand.Batch) BimCommand.Batch(commands) else command
        val inverseOrdered = inverses.asReversed()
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

    /** Aplica Undo como una revisión compensatoria nueva. */
    fun undo(document: BimDocument, changeSet: BimChangeSet): BimCommandResult {
        if (document.revision != changeSet.committedRevision) {
            throw BimModelException("Undo rechazado: el ChangeSet no corresponde a la revisión vigente.")
        }
        return execute(document, changeSet.inverseCommand, document.revision)
    }

    /** Aplica Redo como una revisión nueva posterior al Undo. */
    fun redo(document: BimDocument, undoChangeSet: BimChangeSet): BimCommandResult {
        if (document.revision != undoChangeSet.committedRevision) {
            throw BimModelException("Redo rechazado: el ChangeSet de Undo no corresponde a la revisión vigente.")
        }
        return execute(document, undoChangeSet.inverseCommand, document.revision)
    }

    private fun flatten(command: BimCommand): List<BimCommand> =
        when (command) {
            is BimCommand.Batch -> command.commands.flatMap(::flatten)
            else -> listOf(command)
        }
}

/**
 * Historial JVM mínimo y serializado para BIM-1. Limita la retención de cambios;
 * las operaciones deshacen/rehacen mediante comandos compensatorios.
 */
class BimCommandHistory(
    initialDocument: BimDocument,
    private val maxDepth: Int = 100
) {
    var document: BimDocument = initialDocument
        private set
    private val undoStack = ArrayList<BimChangeSet>()
    private val redoStack = ArrayList<BimChangeSet>()

    init { require(maxDepth > 0) }

    @Synchronized
    fun execute(command: BimCommand): BimCommandResult {
        val result = BimCommandProcessor.execute(document, command)
        document = result.document
        undoStack.add(result.changeSet)
        if (undoStack.size > maxDepth) undoStack.removeAt(0)
        redoStack.clear()
        return result
    }

    @Synchronized
    fun undo(): BimCommandResult? {
        val previous = undoStack.removeLastOrNull() ?: return null
        val result = BimCommandProcessor.undo(document, previous)
        document = result.document
        redoStack.add(result.changeSet)
        return result
    }

    @Synchronized
    fun redo(): BimCommandResult? {
        val previousUndo = redoStack.removeLastOrNull() ?: return null
        val result = BimCommandProcessor.redo(document, previousUndo)
        document = result.document
        undoStack.add(result.changeSet)
        return result
    }

    @Synchronized fun canUndo(): Boolean = undoStack.isNotEmpty()
    @Synchronized fun canRedo(): Boolean = redoStack.isNotEmpty()
}
