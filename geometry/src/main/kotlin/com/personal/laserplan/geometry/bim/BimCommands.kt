package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.derivation.BimCommandDerivationPolicy
import com.personal.laserplan.geometry.bim.derivation.BimDerivationRequirement
import com.personal.laserplan.geometry.bim.derivation.BimElementType
import java.math.BigDecimal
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
    /** Crea o sustituye un material. */
    data class PutMaterial(val value: BimMaterial) : BimCommand
    /** Elimina un material que ninguna capa use. */
    data class RemoveMaterial(val id: BimMaterialId) : BimCommand
    /** Crea o sustituye un tipo de muro; sus muros deben quedar con su grosor. */
    data class PutOpeningStyle(val value: BimOpeningStyle) : BimCommand
    /** Elimina un tipo de puerta o ventana que ningún hueco use. */
    data class RemoveOpeningStyle(val id: BimOpeningStyleId) : BimCommand
    /** Crea o sustituye un tipo de muro. */
    data class PutWallType(val value: BimWallType) : BimCommand
    /** Elimina un tipo de muro que ningún muro use. */
    data class RemoveWallType(val id: BimWallTypeId) : BimCommand
    /** Elimina un nivel si ninguna entidad conserva referencias a él. */
    data class RemoveLevel(val id: BimLevelId) : BimCommand
    /** Crea o mueve un nodo topológico; las referencias conectadas permanecen explícitas. */
    data class PutNode(val value: BimNode) : BimCommand
    /** Elimina un nodo si no está referenciado por muros o espacios. */
    data class RemoveNode(val id: BimNodeId) : BimCommand
    /**
     * Divide [wallId] en [at], que debe estar exactamente sobre su eje y
     * estrictamente entre sus extremos. `[inicio, at]` conserva [wallId] y
     * `[at, fin]` recibe [newWallId]. [newNodeId] puede ser un nodo existente
     * situado exactamente en [at] (segundo anfitrión de un cruce).
     */
    data class SplitWall(
        val wallId: BimWallId,
        val at: BimPoint2,
        val newNodeId: BimNodeId,
        val newWallId: BimWallId
    ) : BimCommand
    /** Intercambia los extremos conservando identidad y posición física. */
    data class ReverseWall(val wallId: BimWallId) : BimCommand
    /** Migra toda referencia de [absorbedId] a [survivorId]; no mueve ningún nodo. */
    data class JoinNodes(val survivorId: BimNodeId, val absorbedId: BimNodeId) : BimCommand
    /** Cambia el anfitrión de un hueco a una ubicación indicada por completo. */
    data class RehostOpening(
        val openingId: BimOpeningId,
        val hostWallId: BimWallId,
        val offsetFromStartMm: Double,
        val sillHeightMm: BimSillHeight,
        val heightMm: Double
    ) : BimCommand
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
    /** Crea o sustituye un pilar, cubierta, escalera o hueco. */
    data class PutElement(val value: BimBuildingElement) : BimCommand
    /** Elimina uno de esos elementos. */
    data class RemoveElement(val id: BimBuildingId) : BimCommand
    /** Crea o sustituye un tipo de forjado. */
    data class PutSlabType(val value: BimSlabType) : BimCommand
    /** Crea o sustituye un tipo de escalera, barandilla o puerta de cerrajería. */
    data class PutPartType(val value: BimPartType) : BimCommand
    /** Borra un tipo que no use ninguna pieza. */
    data class RemovePartType(val id: BimPartTypeId) : BimCommand
    /** Crea o sustituye un tipo de pilar o viga. */
    data class PutSectionType(val value: BimSectionType) : BimCommand
    /** Borra un tipo de sección que no use ninguna pieza. */
    data class RemoveSectionType(val id: BimSectionTypeId) : BimCommand

    /** Crea o cambia la definición de un objeto. Sus copias colocadas se cambian en el mismo lote. */
    data class PutObjectDefinition(val value: BimObjectDefinition) : BimCommand

    data class RemoveObjectDefinition(val id: String) : BimCommand
    /** Sustituye el emplazamiento completo. */
    data class PutSite(val value: BimSite) : BimCommand
    /** Elimina un tipo de forjado sin uso. */
    data class RemoveSlabType(val id: BimSlabTypeId) : BimCommand
    /** Crea o sustituye un forjado. */
    data class PutSlab(val value: BimSlab) : BimCommand
    /** Elimina un forjado. */
    data class RemoveSlab(val id: BimSlabId) : BimCommand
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
 *
 * `PutWall`, `PutNode` y `PutOpening` no pueden cambiar extremos, orientación,
 * nivel ni anfitrión de una entidad existente: para eso están los comandos
 * topológicos. Solo la compensación de Undo/Redo repone estados anteriores.
 */
object BimCommandProcessor {
    /** Versión de las reglas transaccionales registrada en cada ChangeSet. */
    const val RULES_VERSION: Int = 2

    /**
     * Ejecuta un comando si la revisión esperada coincide y publica un snapshot
     * válido. [consumed] son las derivaciones que la intención declara exigir.
     */
    fun execute(
        document: BimDocument,
        command: BimCommand,
        expectedRevision: Long = document.revision,
        consumed: List<BimDerivationRequirement> = emptyList()
    ): BimCommandResult = apply(document, command, expectedRevision, consumed, compensated = null)

    /**
     * Aplica el inverso de un cambio ya aceptado. Repone el estado anterior, así
     * que admite cambios topológicos por upsert y ventanas heredadas sin
     * alféizar; hereda las exigencias de [compensated].
     */
    internal fun restore(
        document: BimDocument,
        compensated: BimChangeSet,
        consumed: List<BimDerivationRequirement> = emptyList()
    ): BimCommandResult =
        apply(document, compensated.inverseCommand, document.revision, consumed, compensated)

    private fun apply(
        document: BimDocument,
        command: BimCommand,
        expectedRevision: Long,
        consumed: List<BimDerivationRequirement>,
        compensated: BimChangeSet?
    ): BimCommandResult {
        if (document.revision != expectedRevision) {
            throw BimModelException(
                "Conflicto de revisión: esperada " + expectedRevision +
                    ", disponible " + document.revision + "."
            )
        }
        val commands = flatten(command)
        val restoring = compensated != null
        // La compensación de un comando sin efecto neto está vacía y sigue siendo válida.
        if (commands.isEmpty() && !restoring) throw BimModelException("Un comando vacío no crea una revisión.")
        val draft = Draft(document)
        for (item in commands) draft.apply(item, restoring)
        // Lo apoyado en un muro va con él; al deshacer ya vuelve con el estado anterior.
        if (!restoring) draft.followWalls()

        val currentSources = BimNumericParameterIds.sourceValues(draft.document(emptyProvenance = true))
        val originalSources = BimNumericParameterIds.sourceValues(document)
        for (record in document.parameterProvenanceStore.values) {
            val key = record.elementId to record.parameterId
            if (draft.provenance[key] == record && originalSources[key] != currentSources[key]) {
                draft.provenance.remove(key)
            }
        }

        val candidate = draft.document(emptyProvenance = false)
        val diagnostics = BimDocumentValidator.validate(candidate)
        val errors = diagnostics.filter { it.severity == BimDiagnosticSeverity.ERROR }
        if (errors.isNotEmpty()) throw BimModelException(errors.joinToString("; ") { it.code + ": " + it.message })
        if (!restoring) BimDimensions.requireLocks(document, candidate)

        val changes = BimChangeSetBuilder.changes(document, candidate)
        if (!restoring) {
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
            if (commands.any { it is BimCommand.SplitWall || it is BimCommand.JoinNodes }) {
                BimContactGuard.requireNoNewPenetration(document, candidate)
            }
        }

        val provenanceChanges = BimChangeSetBuilder.provenanceChanges(document, candidate)
        val requirements = if (compensated == null) {
            BimCommandDerivationPolicy.requiredBeforePublishing(command) + consumed
        } else compensated.requirements + consumed
        return BimCommandResult(
            candidate,
            BimChangeSet(
                sourceRevision = document.revision,
                committedRevision = candidate.revision,
                forwardCommand = freezeCommand(command),
                inverseCommand = inverse(document, changes, provenanceChanges),
                changes = changes,
                provenanceChanges = provenanceChanges,
                relationChanges = BimChangeSetBuilder.relationChanges(document, candidate),
                affectedDependents = BimChangeSetBuilder.affectedDependents(document, candidate, changes),
                correspondences = Collections.unmodifiableList(
                    compensated?.correspondences?.map { it.inverse() } ?: ArrayList(draft.correspondences)
                ),
                invalidatedDerivations = BimChangeSetBuilder.invalidated(document, candidate),
                requirements = Collections.unmodifiableList(requirements.distinct()),
                diagnostics = Collections.unmodifiableList(ArrayList(diagnostics)),
                rulesVersion = RULES_VERSION
            ),
            diagnostics
        )
    }

    /** Lote que repone exactamente cada elemento que difiere, sea cual sea el comando. */
    private fun inverse(
        before: BimDocument,
        changes: List<BimElementChange>,
        provenance: List<BimProvenanceChange>
    ): BimCommand {
        val commands = ArrayList<BimCommand>()
        for (change in changes) {
            val id = change.element.id
            val created = change.type == BimChangeType.CREATED
            commands += when (change.element.type) {
                BimElementType.LEVEL -> BimLevelId(id).let {
                    if (created) BimCommand.RemoveLevel(it) else BimCommand.PutLevel(before.level(it)!!)
                }
                BimElementType.NODE -> BimNodeId(id).let {
                    if (created) BimCommand.RemoveNode(it) else BimCommand.PutNode(before.node(it)!!)
                }
                BimElementType.MATERIAL -> BimMaterialId(id).let {
                    if (created) BimCommand.RemoveMaterial(it) else BimCommand.PutMaterial(before.material(it)!!)
                }
                BimElementType.OPENING_STYLE -> BimOpeningStyleId(id).let {
                    if (created) BimCommand.RemoveOpeningStyle(it)
                    else BimCommand.PutOpeningStyle(before.openingStyle(it)!!)
                }
                BimElementType.WALL_TYPE -> BimWallTypeId(id).let {
                    if (created) BimCommand.RemoveWallType(it) else BimCommand.PutWallType(before.wallType(it)!!)
                }
                BimElementType.WALL -> BimWallId(id).let {
                    if (created) BimCommand.RemoveWall(it) else BimCommand.PutWall(before.wall(it)!!)
                }
                BimElementType.OPENING -> BimOpeningId(id).let {
                    if (created) BimCommand.RemoveOpening(it) else BimCommand.PutOpening(before.opening(it)!!)
                }
                BimElementType.SPACE -> BimSpaceId(id).let {
                    if (created) BimCommand.RemoveSpace(it) else BimCommand.PutSpace(before.space(it)!!)
                }
                BimElementType.BUILDING -> BimBuildingId(id).let {
                    if (created) BimCommand.RemoveElement(it) else BimCommand.PutElement(before.element(it)!!)
                }
                BimElementType.SECTION_TYPE -> BimSectionTypeId(id).let {
                    if (created) BimCommand.RemoveSectionType(it)
                    else BimCommand.PutSectionType(before.sectionType(it)!!)
                }
                BimElementType.OBJECT_DEFINITION ->
                    if (created) BimCommand.RemoveObjectDefinition(id)
                    else BimCommand.PutObjectDefinition(before.objectDefinition(id)!!)
                BimElementType.PART_TYPE -> BimPartTypeId(id).let {
                    if (created) BimCommand.RemovePartType(it)
                    else BimCommand.PutPartType(before.partType(it)!!)
                }
                BimElementType.SLAB_TYPE -> BimSlabTypeId(id).let {
                    if (created) BimCommand.RemoveSlabType(it) else BimCommand.PutSlabType(before.slabType(it)!!)
                }
                BimElementType.SLAB -> BimSlabId(id).let {
                    if (created) BimCommand.RemoveSlab(it) else BimCommand.PutSlab(before.slab(it)!!)
                }
                BimElementType.SITE -> BimCommand.PutSite(before.site)
                BimElementType.DOCUMENTATION -> BimDocumentationId(id).let {
                    if (created) BimCommand.RemoveDocumentation(it)
                    else BimCommand.PutDocumentation(before.documentationStore.getValue(it))
                }
                BimElementType.DRAFTING -> BimDraftingId(id).let {
                    if (created) BimCommand.RemoveDrafting(it)
                    else BimCommand.PutDrafting(before.draftingStore.getValue(it))
                }
            }
        }
        for (change in provenance) {
            commands += if (change.type == BimChangeType.CREATED) {
                BimCommand.RemoveParameterProvenance(change.elementId, change.parameterId)
            } else BimCommand.PutParameterProvenance(
                before.parameterProvenanceStore.getValue(change.elementId to change.parameterId)
            )
        }
        return freezeCommand(BimCommand.Batch(commands))
    }

    /** Revierte un ChangeSet como una revisión compensatoria nueva. */
    fun undo(document: BimDocument, changeSet: BimChangeSet): BimCommandResult {
        if (document.revision != changeSet.committedRevision) {
            throw BimModelException("Undo rechazado: el ChangeSet no corresponde a la revisión vigente.")
        }
        return restore(document, changeSet)
    }

    /** Reaplica el comando original como una revisión compensatoria nueva. */
    fun redo(document: BimDocument, undoChangeSet: BimChangeSet): BimCommandResult {
        if (document.revision != undoChangeSet.committedRevision) {
            throw BimModelException("Redo rechazado: el ChangeSet de Undo no corresponde a la revisión vigente.")
        }
        return restore(document, undoChangeSet)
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

    /** Copia de trabajo mutable del documento; solo vive dentro de [apply]. */
    private class Draft(private val source: BimDocument) {
        val levels = LinkedHashMap(source.levelStore)
        val nodes = LinkedHashMap(source.nodeStore)
        val walls = LinkedHashMap(source.wallStore)
        val openings = LinkedHashMap(source.openingStore)
        val spaces = LinkedHashMap(source.spaceStore)
        val slabs = LinkedHashMap(source.slabStore)
        val slabTypes = LinkedHashMap(source.slabTypeStore)
        val partTypes = LinkedHashMap(source.partTypeStore)
        val sectionTypes = LinkedHashMap(source.sectionTypeStore)
        val elements = LinkedHashMap(source.elementStore)
        val objectDefinitions = LinkedHashMap(source.objectDefinitionStore)
        val documentation = LinkedHashMap(source.documentationStore)
        val drafting = LinkedHashMap(source.draftingStore)
        val provenance = LinkedHashMap(source.parameterProvenanceStore)
        val wallTypes = LinkedHashMap(source.wallTypeStore)
        val openingStyles = LinkedHashMap(source.openingStyleStore)
        val materials = LinkedHashMap(source.materialStore)
        var site = source.site
        val correspondences = ArrayList<BimCorrespondence>()

        /** Construir el documento lo valida; un candidato inválido lanza aquí. */
        fun document(emptyProvenance: Boolean): BimDocument = source.evolve(
            revision = source.nextRevision(), levels = levels, nodes = nodes, walls = walls, openings = openings,
            spaces = spaces, documentation = documentation, drafting = drafting,
            parameterProvenance = if (emptyProvenance) emptyMap() else provenance,
            wallTypes = wallTypes,
            openingStyles = openingStyles,
            materials = materials,
            slabs = slabs,
            slabTypes = slabTypes,
            partTypes = partTypes,
            sectionTypes = sectionTypes,
            elements = elements,
            site = site,
            objectDefinitions = objectDefinitions
        )

        fun followWalls() = BimObjectHosting.follow(source, walls, nodes, elements)

        fun apply(item: BimCommand, restoring: Boolean) {
            when (item) {
                is BimCommand.Batch -> error("Los lotes anidados deben aplanarse.")
                is BimCommand.PutMaterial -> materials[item.value.id] = item.value
                is BimCommand.RemoveMaterial -> materials.remove(item.id)
                    ?: throw BimModelException("No existe el material " + item.id.value + ".")
                is BimCommand.PutOpeningStyle -> openingStyles[item.value.id] = item.value
                is BimCommand.RemoveOpeningStyle -> openingStyles.remove(item.id)
                    ?: throw BimModelException("No existe el tipo " + item.id.value + ".")
                is BimCommand.PutWallType -> wallTypes[item.value.id] = item.value
                is BimCommand.RemoveWallType -> wallTypes.remove(item.id)
                    ?: throw BimModelException("No existe el tipo de muro " + item.id.value + ".")
                is BimCommand.PutLevel -> levels[item.value.id] = item.value
                is BimCommand.RemoveLevel -> levels.remove(item.id)
                    ?: throw BimModelException("No existe el nivel " + item.id.value + ".")
                is BimCommand.PutNode -> {
                    val previous = nodes[item.value.id] ?: source.nodeStore[item.value.id]
                    if (!restoring && previous != null && previous.levelId != item.value.levelId) {
                        requiresTopologyCommand("el nivel del nodo " + item.value.id.value)
                    }
                    nodes[item.value.id] = item.value
                }
                is BimCommand.RemoveNode -> nodes.remove(item.id)
                    ?: throw BimModelException("No existe el nodo " + item.id.value + ".")
                is BimCommand.PutWall -> {
                    val previous = walls[item.value.id] ?: source.wallStore[item.value.id]
                    if (!restoring && previous != null && (
                            previous.startNodeId != item.value.startNodeId ||
                                previous.endNodeId != item.value.endNodeId ||
                                previous.levelId != item.value.levelId
                            )
                    ) requiresTopologyCommand("extremos, orientación o nivel del muro " + item.value.id.value)
                    walls[item.value.id] = item.value
                }
                is BimCommand.RemoveWall -> walls.remove(item.id)
                    ?: throw BimModelException("No existe el muro " + item.id.value + ".")
                is BimCommand.PutOpening -> {
                    val value = item.value
                    val previous = openings[value.id] ?: source.openingStore[value.id]
                    if (!restoring && previous != null && previous.hostWallId != value.hostWallId) {
                        requiresTopologyCommand("el anfitrión del hueco " + value.id.value)
                    }
                    if (!restoring && previous == null && value.type == BimOpeningType.WINDOW &&
                        value.sillHeightMm !is BimSillHeight.Defined
                    ) throw BimModelException("Una ventana nueva requiere alféizar explícito.")
                    requireDoorSill(value)
                    openings[value.id] = value
                }
                is BimCommand.RemoveOpening -> openings.remove(item.id)
                    ?: throw BimModelException("No existe el hueco " + item.id.value + ".")
                is BimCommand.PutSpace -> spaces[item.value.id] = item.value
                is BimCommand.RemoveSpace -> spaces.remove(item.id)
                    ?: throw BimModelException("No existe el espacio " + item.id.value + ".")
                is BimCommand.PutElement -> elements[item.value.id] = item.value
                is BimCommand.RemoveElement -> {
                    elements.remove(item.id)
                        ?: throw BimModelException("No existe el elemento " + item.id.value + ".")
                    // Las barandillas alojadas en una escalera se van con ella.
                    elements.values.removeAll { it is BimRailing && it.stairId == item.id }
                }
                is BimCommand.PutSite -> site = item.value.copy(
                    parcel = Collections.unmodifiableList(ArrayList(item.value.parcel)),
                    terrain = Collections.unmodifiableList(ArrayList(item.value.terrain))
                )
                is BimCommand.PutSectionType -> sectionTypes[item.value.id] = item.value
                is BimCommand.RemoveSectionType -> sectionTypes.remove(item.id)
                    ?: throw BimModelException("No existe el tipo " + item.id.value + ".")
                is BimCommand.PutObjectDefinition -> objectDefinitions[item.value.id] = item.value
                is BimCommand.RemoveObjectDefinition -> objectDefinitions.remove(item.id)
                    ?: throw BimModelException("No existe el objeto " + item.id + ".")
                is BimCommand.PutPartType -> partTypes[item.value.id] = item.value
                is BimCommand.RemovePartType -> partTypes.remove(item.id)
                    ?: throw BimModelException("No existe el tipo " + item.id.value + ".")
                is BimCommand.PutSlabType -> slabTypes[item.value.id] = item.value
                is BimCommand.RemoveSlabType -> slabTypes.remove(item.id)
                    ?: throw BimModelException("No existe el tipo de forjado " + item.id.value + ".")
                is BimCommand.PutSlab -> slabs[item.value.id] = item.value
                is BimCommand.RemoveSlab -> slabs.remove(item.id)
                    ?: throw BimModelException("No existe el forjado " + item.id.value + ".")
                is BimCommand.PutDocumentation -> documentation[item.value.id] = item.value
                is BimCommand.RemoveDocumentation -> documentation.remove(item.id)
                    ?: throw BimModelException("No existe la anotación " + item.id.value + ".")
                is BimCommand.PutDrafting -> drafting[item.value.id] = item.value
                is BimCommand.RemoveDrafting -> drafting.remove(item.id)
                    ?: throw BimModelException("No existe la primitiva gráfica " + item.id.value + ".")
                is BimCommand.PutParameterProvenance ->
                    provenance[item.value.elementId to item.value.parameterId] = item.value
                is BimCommand.RemoveParameterProvenance ->
                    provenance.remove(item.elementId to item.parameterId) ?: throw BimModelException(
                        "No existe procedencia para " + item.elementId + "/" + item.parameterId + "."
                    )
                is BimCommand.SplitWall -> split(item)
                is BimCommand.ReverseWall -> reverse(item)
                is BimCommand.JoinNodes -> join(item)
                is BimCommand.RehostOpening -> rehost(item)
            }
        }

        private fun requiresTopologyCommand(what: String): Nothing = reject(
            "TOPOLOGY_REQUIRES_EXPLICIT_COMMAND",
            "No se puede cambiar $what con un upsert; usa el comando topológico correspondiente."
        )

        private fun reject(code: String, message: String): Nothing = throw BimModelException("$code: $message")

        private fun requireDoorSill(value: BimOpening) {
            // Una puerta puede llevar umbral; un paso arranca en el suelo.
            if (value.type == BimOpeningType.PASSAGE && value.sillHeightMm != BimSillHeight.Defined(0.0)) {
                throw BimModelException("Los pasos requieren alféizar definido en 0 mm.")
            }
        }

        private fun wall(id: BimWallId) =
            walls[id] ?: reject("WALL_MISSING", "No existe el muro " + id.value + ".")

        private fun position(id: BimNodeId) =
            nodes[id]?.position ?: reject("NODE_MISSING", "No existe el nodo " + id.value + ".")

        /** Literal decimal de origen si representa el valor; si no, el canónico. */
        private fun sourceDecimal(id: String, parameter: String, value: Double): BigDecimal =
            provenance[id to parameter]?.sourceDecimal?.let(::BigDecimal)?.takeIf { it.toDouble() == value }
                ?: BigDecimal.valueOf(value)

        private fun offsetOf(opening: BimOpening) =
            sourceDecimal(opening.id.value, BimNumericParameterIds.OPENING_OFFSET, opening.offsetFromStartMm)

        private fun widthOf(opening: BimOpening) =
            sourceDecimal(opening.id.value, BimNumericParameterIds.OPENING_WIDTH, opening.widthMm)

        private fun hosted(wallId: BimWallId) =
            openings.values.filter { it.hostWallId == wallId }.sortedBy { it.id.value }

        private fun remappedOffset(exact: BigDecimal, opening: BimOpening): Double =
            BimExactGeometry.exactDouble(exact) ?: reject(
                "OPENING_OFFSET_NOT_REPRESENTABLE",
                "El nuevo desplazamiento del hueco " + opening.id.value + " no se puede representar exactamente."
            )

        private fun split(command: BimCommand.SplitWall) {
            val wall = wall(command.wallId)
            if (command.newWallId in walls || command.newWallId in source.wallStore) {
                reject("SPLIT_WALL_ID_IN_USE", "El identificador del nuevo muro ya existe.")
            }
            val start = position(wall.startNodeId)
            val end = position(wall.endNodeId)
            if (!BimExactGeometry.isOnAxis(start, end, command.at)) {
                reject("SPLIT_POINT_NOT_ON_AXIS", "El punto no está sobre el interior del eje.")
            }
            val existing = nodes[command.newNodeId]
            if (existing != null) {
                if (existing.levelId != wall.levelId || existing.position.xMm != command.at.xMm ||
                    existing.position.yMm != command.at.yMm
                ) reject("SPLIT_NODE_MISMATCH", "El nodo indicado no está en el punto de corte y nivel del muro.")
            } else {
                if (nodes.values.any { it.levelId == wall.levelId && it.position.xMm == command.at.xMm &&
                        it.position.yMm == command.at.yMm }
                ) reject("SPLIT_NODE_COINCIDENT", "Ya hay un nodo en ese punto; indícalo por su identificador.")
                nodes[command.newNodeId] = BimNode(command.newNodeId, wall.levelId, command.at)
            }

            val stationSquared = BimExactGeometry.lengthSquared(start, command.at)
            val station = BimExactGeometry.exactSqrt(stationSquared)
            for (opening in hosted(wall.id)) {
                val from = offsetOf(opening)
                val to = from + widthOf(opening)
                when {
                    // Comparaciones exactas aunque la estación sea irracional.
                    to * to <= stationSquared -> Unit
                    from * from >= stationSquared -> {
                        if (station == null) reject(
                            "SPLIT_STATION_NOT_REPRESENTABLE",
                            "La estación del corte es irracional y el hueco " + opening.id.value +
                                " quedaría en el tramo final con un desplazamiento aproximado."
                        )
                        val offset = remappedOffset(from - station, opening)
                        openings[opening.id] = opening.copy(
                            hostWallId = command.newWallId, offsetFromStartMm = offset
                        )
                        correspondences += BimCorrespondence.OpeningRemap(
                            opening.id, wall.id, command.newWallId, opening.offsetFromStartMm, offset
                        )
                    }
                    else -> reject("SPLIT_CUTS_OPENING", "El corte atraviesa el hueco " + opening.id.value + ".")
                }
            }

            walls[wall.id] = wall.copy(endNodeId = command.newNodeId)
            walls[command.newWallId] = wall.copy(id = command.newWallId, startNodeId = command.newNodeId)
            for (parameter in listOf(
                BimNumericParameterIds.WALL_BASE_OFFSET, BimNumericParameterIds.WALL_THICKNESS,
                BimNumericParameterIds.WALL_HEIGHT
            )) {
                provenance[wall.id.value to parameter]?.let {
                    provenance[command.newWallId.value to parameter] = it.copy(elementId = command.newWallId.value)
                }
            }
            for (space in spaces.values.filter { wall.id in it.boundaryWallIds }) {
                spaces[space.id] = splitBoundary(space, wall, command)
            }
            correspondences += BimCorrespondence.WallSplit(
                wall.id, command.newWallId, command.newNodeId,
                start.distanceTo(command.at), start.distanceTo(end)
            )
        }

        /** Inserta nodo y muro nuevos entre los extremos del muro dividido, en su sentido. */
        private fun splitBoundary(space: BimSpace, wall: BimWall, command: BimCommand.SplitWall): BimSpace {
            val ring = space.boundaryNodeIds
            val index = ring.indices.singleOrNull {
                val a = ring[it]
                val b = ring[(it + 1) % ring.size]
                a == wall.startNodeId && b == wall.endNodeId || a == wall.endNodeId && b == wall.startNodeId
            } ?: reject("SPLIT_SPACE_BOUNDARY_AMBIGUOUS", "No se puede remapear el contorno de " + space.id.value + ".")
            val forward = ring[index] == wall.startNodeId
            val wallIds = ArrayList(space.boundaryWallIds)
            wallIds.add(wallIds.indexOf(wall.id) + if (forward) 1 else 0, command.newWallId)
            return space.copy(
                boundaryNodeIds = ArrayList(ring).apply { add(index + 1, command.newNodeId) },
                boundaryWallIds = wallIds
            )
        }

        private fun reverse(command: BimCommand.ReverseWall) {
            val wall = wall(command.wallId)
            val hosted = hosted(wall.id)
            if (hosted.isNotEmpty()) {
                val length = BimExactGeometry.exactLength(position(wall.startNodeId), position(wall.endNodeId))
                    ?: reject(
                        "REVERSE_LENGTH_NOT_REPRESENTABLE",
                        "La longitud del muro es irracional: sus huecos no conservarían la posición exacta."
                    )
                for (opening in hosted) {
                    val offset = remappedOffset(length - (offsetOf(opening) + widthOf(opening)), opening)
                    openings[opening.id] = opening.copy(
                        offsetFromStartMm = offset,
                        hingeAtEnd = !opening.hingeAtEnd, opensRight = !opening.opensRight
                    )
                    if (offset != opening.offsetFromStartMm) {
                        correspondences += BimCorrespondence.OpeningRemap(
                            opening.id, wall.id, wall.id, opening.offsetFromStartMm, offset
                        )
                    }
                }
            }
            walls[wall.id] = wall.copy(
                startNodeId = wall.endNodeId, endNodeId = wall.startNodeId, flipped = !wall.flipped
            )
            correspondences += BimCorrespondence.WallReversal(wall.id)
        }

        private fun join(command: BimCommand.JoinNodes) {
            val survivorId = command.survivorId
            val absorbedId = command.absorbedId
            if (survivorId == absorbedId) reject("JOIN_SAME_NODE", "Hacen falta dos nodos distintos.")
            val survivor = nodes[survivorId] ?: reject("NODE_MISSING", "No existe el nodo " + survivorId.value + ".")
            val absorbed = nodes[absorbedId] ?: reject("NODE_MISSING", "No existe el nodo " + absorbedId.value + ".")
            if (survivor.levelId != absorbed.levelId) {
                reject("JOIN_LEVEL_MISMATCH", "Los nodos pertenecen a niveles distintos.")
            }
            if (survivor.position.xMm != absorbed.position.xMm || survivor.position.yMm != absorbed.position.yMm) {
                reject("JOIN_POSITION_MISMATCH", "Los nodos no tienen coordenadas exactamente iguales.")
            }
            fun migrated(id: BimNodeId) = if (id == absorbedId) survivorId else id
            val axes = HashMap<Set<BimNodeId>, BimWallId>()
            for (wall in walls.values) {
                if (absorbedId != wall.startNodeId && absorbedId != wall.endNodeId) {
                    axes[setOf(wall.startNodeId, wall.endNodeId)] = wall.id
                }
            }
            for (wall in walls.values.toList()) {
                if (absorbedId != wall.startNodeId && absorbedId != wall.endNodeId) continue
                val start = migrated(wall.startNodeId)
                val end = migrated(wall.endNodeId)
                if (start == end) reject("JOIN_DEGENERATE_WALL", "El muro " + wall.id.value + " quedaría degenerado.")
                axes.put(setOf(start, end), wall.id)?.let {
                    reject(
                        "JOIN_DUPLICATE_AXIS",
                        "Los muros " + it.value + " y " + wall.id.value + " quedarían sobre el mismo eje."
                    )
                }
                walls[wall.id] = wall.copy(startNodeId = start, endNodeId = end)
            }
            for (space in spaces.values.toList()) {
                if (absorbedId in space.boundaryNodeIds) {
                    spaces[space.id] = space.copy(boundaryNodeIds = space.boundaryNodeIds.map(::migrated))
                }
            }
            nodes.remove(absorbedId)
            correspondences += BimCorrespondence.NodeMerge(survivorId, absorbedId)
        }

        private fun rehost(command: BimCommand.RehostOpening) {
            val opening = openings[command.openingId]
                ?: reject("OPENING_MISSING", "No existe el hueco " + command.openingId.value + ".")
            wall(command.hostWallId)
            if (opening.hostWallId == command.hostWallId) {
                reject("REHOST_SAME_HOST", "El muro destino es el anfitrión actual.")
            }
            val moved = opening.copy(
                hostWallId = command.hostWallId, offsetFromStartMm = command.offsetFromStartMm,
                sillHeightMm = command.sillHeightMm, heightMm = command.heightMm
            )
            if (moved.type == BimOpeningType.WINDOW && moved.sillHeightMm !is BimSillHeight.Defined) {
                reject("REHOST_SILL_REQUIRED", "El destino de una ventana requiere alféizar explícito.")
            }
            requireDoorSill(moved)
            openings[moved.id] = moved
            correspondences += BimCorrespondence.OpeningRemap(
                moved.id, opening.hostWallId, moved.hostWallId,
                opening.offsetFromStartMm, moved.offsetFromStartMm
            )
        }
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
    fun execute(command: BimCommand, consumed: List<BimDerivationRequirement> = emptyList()): BimHistoryStep {
        val result = BimCommandProcessor.execute(document, command, consumed = consumed)
        return step(result, (undoStack + result.changeSet).takeLast(maxDepth), emptyList())
    }

    /** Prepara deshacer la última operación, o devuelve null si no la hay. */
    fun undo(consumed: List<BimDerivationRequirement> = emptyList()): BimHistoryStep? {
        val previous = undoStack.lastOrNull() ?: return null
        val result = BimCommandProcessor.restore(document, previous, consumed)
        return step(result, undoStack.dropLast(1), redoStack + result.changeSet)
    }

    /** Prepara rehacer la última operación deshecha, o devuelve null. */
    fun redo(consumed: List<BimDerivationRequirement> = emptyList()): BimHistoryStep? {
        val previousUndo = redoStack.lastOrNull() ?: return null
        val result = BimCommandProcessor.restore(document, previousUndo, consumed)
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
