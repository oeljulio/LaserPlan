package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.derivation.BimDerivationKind
import com.personal.laserplan.geometry.bim.derivation.BimDerivationRequirement
import com.personal.laserplan.geometry.bim.derivation.BimDerivationScope
import com.personal.laserplan.geometry.bim.derivation.BimElementRef
import com.personal.laserplan.geometry.bim.derivation.BimElementType
import com.personal.laserplan.geometry.bim.derivation.BimDerivationInputs
import java.util.Collections

/** Qué le ocurrió a un elemento entre la revisión de origen y la confirmada. */
enum class BimChangeType { CREATED, MODIFIED, REMOVED }

/**
 * Cambio tipado de un elemento fuente. [parameterIds] son identificadores
 * estables de los campos que difieren (en alta y baja, todos).
 */
data class BimElementChange(
    val element: BimElementRef,
    val type: BimChangeType,
    val parameterIds: List<String>
)

/** Cambio en los metadatos de origen de un parámetro numérico. */
data class BimProvenanceChange(val elementId: String, val parameterId: String, val type: BimChangeType)

enum class BimRelationKind { WALL_NODE, WALL_LEVEL, NODE_LEVEL, OPENING_HOST, SPACE_NODE, SPACE_WALL, SPACE_LEVEL }

/** Relación tipada añadida ([added]) o retirada. */
data class BimRelationChange(
    val kind: BimRelationKind,
    val source: BimElementRef,
    val target: BimElementRef,
    val added: Boolean
)

/**
 * Correspondencia de identidad entre revisiones. Las estaciones y longitudes en
 * mm son informativas (`Double` más cercano): no deciden geometría.
 */
sealed interface BimCorrespondence {
    fun inverse(): BimCorrespondence

    /** `[0, L]` de [wallId] pasa a `[0, s]` de [wallId] más `[s, L]` de [newWallId]. */
    data class WallSplit(
        val wallId: BimWallId,
        val newWallId: BimWallId,
        val nodeId: BimNodeId,
        val stationMm: Double,
        val lengthMm: Double
    ) : BimCorrespondence {
        override fun inverse() = WallMerge(wallId, newWallId, nodeId, stationMm, lengthMm)
    }

    /** Compensación de [WallSplit]: [removedWallId] vuelve a formar parte de [wallId]. */
    data class WallMerge(
        val wallId: BimWallId,
        val removedWallId: BimWallId,
        val nodeId: BimNodeId,
        val stationMm: Double,
        val lengthMm: Double
    ) : BimCorrespondence {
        override fun inverse() = WallSplit(wallId, removedWallId, nodeId, stationMm, lengthMm)
    }

    data class WallReversal(val wallId: BimWallId) : BimCorrespondence {
        override fun inverse() = this
    }

    data class NodeMerge(val survivorId: BimNodeId, val absorbedId: BimNodeId) : BimCorrespondence {
        override fun inverse() = NodeSeparation(survivorId, absorbedId)
    }

    data class NodeSeparation(val survivorId: BimNodeId, val restoredId: BimNodeId) : BimCorrespondence {
        override fun inverse() = NodeMerge(survivorId, restoredId)
    }

    /** Cambio de anfitrión o de estación local de un hueco. */
    data class OpeningRemap(
        val openingId: BimOpeningId,
        val fromWallId: BimWallId,
        val toWallId: BimWallId,
        val fromOffsetMm: Double,
        val toOffsetMm: Double
    ) : BimCorrespondence {
        override fun inverse() = OpeningRemap(openingId, toWallId, fromWallId, toOffsetMm, fromOffsetMm)
    }
}

/** Derivación cuyas entradas cambiaron. */
data class BimDerivationEffect(val kind: BimDerivationKind, val scope: BimDerivationScope)

/**
 * ChangeSet confirmado (contratos BIM-3 §2.4). Se calcula comparando los dos
 * snapshots, así que enumera todo lo que difiere sea cual sea el comando.
 *
 * Undo y Redo aplican [inverseCommand] como una revisión nueva y heredan
 * [requirements]: las derivaciones que la operación original tuvo que demostrar.
 */
class BimChangeSet internal constructor(
    val sourceRevision: Long,
    val committedRevision: Long,
    val forwardCommand: BimCommand,
    val inverseCommand: BimCommand,
    val changes: List<BimElementChange>,
    val provenanceChanges: List<BimProvenanceChange>,
    val relationChanges: List<BimRelationChange>,
    /** Elementos sin cambio propio que referencian a uno cambiado. */
    val affectedDependents: List<BimElementRef>,
    val correspondences: List<BimCorrespondence>,
    val invalidatedDerivations: List<BimDerivationEffect>,
    /** Derivaciones exigidas VALID para publicar; finalidad COMMAND_PRECONDITION. */
    val requirements: List<BimDerivationRequirement>,
    val diagnostics: List<BimDiagnostic>,
    val rulesVersion: Int
)

/** Construcción del ChangeSet por comparación de snapshots. */
internal object BimChangeSetBuilder {
    fun <K, V> diff(before: Map<K, V>, after: Map<K, V>): List<Pair<K, BimChangeType>> =
        (before.keys + after.keys).mapNotNull { key ->
            val old = before[key]
            val new = after[key]
            when {
                old == null -> key to BimChangeType.CREATED
                new == null -> key to BimChangeType.REMOVED
                old != new -> key to BimChangeType.MODIFIED
                else -> null
            }
        }

    fun changes(before: BimDocument, after: BimDocument): List<BimElementChange> {
        val out = ArrayList<BimElementChange>()
        fun <K, V : Any> collect(
            old: Map<K, V>, new: Map<K, V>, type: BimElementType, id: (K) -> String, fields: (V) -> Map<String, Any?>
        ) {
            for ((key, change) in diff(old, new)) {
                val previous = old[key]?.let(fields).orEmpty()
                val next = new[key]?.let(fields).orEmpty()
                out += BimElementChange(
                    BimElementRef(type, id(key)), change,
                    (previous.keys + next.keys).filter { previous[it] != next[it] }.sorted()
                )
            }
        }
        collect(before.levelStore, after.levelStore, BimElementType.LEVEL, { it.value }) {
            mapOf(
                "level.name" to it.name, BimNumericParameterIds.LEVEL_ELEVATION to it.elevationMm,
                BimNumericParameterIds.LEVEL_HEIGHT to it.heightMm
            )
        }
        collect(before.nodeStore, after.nodeStore, BimElementType.NODE, { it.value }) {
            mapOf(
                "node.levelId" to it.levelId, BimNumericParameterIds.NODE_X to it.position.xMm,
                BimNumericParameterIds.NODE_Y to it.position.yMm
            )
        }
        collect(before.materialStore, after.materialStore, BimElementType.MATERIAL, { it.value }) {
            mapOf("material.name" to it.name, "material.color" to it.color,
                "material.properties" to it.properties, "material.fireClass" to it.fireClass)
        }
        collect(before.openingStyleStore, after.openingStyleStore, BimElementType.OPENING_STYLE, { it.value }) {
            mapOf("openingStyle.value" to it)
        }
        collect(before.wallTypeStore, after.wallTypeStore, BimElementType.WALL_TYPE, { it.value }) {
            mapOf("wallType.name" to it.name, "wallType.function" to it.function, "wallType.thicknessMm" to it.thicknessMm,
                "wallType.layers" to it.layers,
                "wallType.acousticRaDba" to it.acousticRaDba, "wallType.fireResistance" to it.fireResistance)
        }
        collect(before.wallStore, after.wallStore, BimElementType.WALL, { it.value }) {
            mapOf(
                "wall.startNodeId" to it.startNodeId, "wall.endNodeId" to it.endNodeId, "wall.levelId" to it.levelId,
                BimNumericParameterIds.WALL_BASE_OFFSET to it.baseOffsetMm,
                BimNumericParameterIds.WALL_THICKNESS to it.thicknessMm,
                BimNumericParameterIds.WALL_HEIGHT to it.heightMm, "wall.typeId" to it.typeId, "wall.flipped" to it.flipped
            )
        }
        collect(before.openingStore, after.openingStore, BimElementType.OPENING, { it.value }) {
            mapOf(
                "opening.hostWallId" to it.hostWallId, "opening.type" to it.type,
                BimNumericParameterIds.OPENING_OFFSET to it.offsetFromStartMm,
                BimNumericParameterIds.OPENING_WIDTH to it.widthMm,
                BimNumericParameterIds.OPENING_SILL to it.sillHeightMm,
                BimNumericParameterIds.OPENING_HEIGHT to it.heightMm,
                "opening.hingeAtEnd" to it.hingeAtEnd, "opening.opensRight" to it.opensRight, "opening.styleId" to it.styleId
            )
        }
        collect(before.spaceStore, after.spaceStore, BimElementType.SPACE, { it.value }) {
            mapOf(
                "space.name" to it.name, "space.levelId" to it.levelId, "space.boundaryNodeIds" to it.boundaryNodeIds,
                "space.boundaryWallIds" to it.boundaryWallIds, "space.verticalExtent" to it.verticalExtent
            )
        }
        collect(before.sectionTypeStore, after.sectionTypeStore, BimElementType.SECTION_TYPE, { it.value }) {
            mapOf("sectionType.content" to it)
        }
        collect(before.objectDefinitionStore, after.objectDefinitionStore, BimElementType.OBJECT_DEFINITION, { it }) {
            mapOf("objectDefinition.content" to it)
        }
        collect(before.partTypeStore, after.partTypeStore, BimElementType.PART_TYPE, { it.value }) {
            mapOf("partType.content" to it)
        }
        collect(before.slabTypeStore, after.slabTypeStore, BimElementType.SLAB_TYPE, { it.value }) {
            mapOf("slabType.content" to it)
        }
        collect(before.elementStore, after.elementStore, BimElementType.BUILDING, { it.value }) {
            mapOf("building.content" to it)
        }
        collect(before.slabStore, after.slabStore, BimElementType.SLAB, { it.value }) {
            mapOf("slab.content" to it)
        }
        collect(before.documentationStore, after.documentationStore, BimElementType.DOCUMENTATION, { it.value }) {
            mapOf("documentation.content" to it)
        }
        collect(before.draftingStore, after.draftingStore, BimElementType.DRAFTING, { it.value }) {
            mapOf("drafting.content" to it)
        }
        if (before.site != after.site) {
            out += BimElementChange(
                BimElementRef(BimElementType.SITE, "site"), BimChangeType.MODIFIED, listOf("site.content")
            )
        }
        return Collections.unmodifiableList(out.sortedBy { it.element })
    }

    fun provenanceChanges(before: BimDocument, after: BimDocument): List<BimProvenanceChange> =
        Collections.unmodifiableList(
            diff(before.parameterProvenanceStore, after.parameterProvenanceStore)
                .map { (key, type) -> BimProvenanceChange(key.first, key.second, type) }
                .sortedWith(compareBy<BimProvenanceChange>({ it.elementId }, { it.parameterId }))
        )

    private fun relations(document: BimDocument): Set<Triple<BimRelationKind, BimElementRef, BimElementRef>> {
        val out = LinkedHashSet<Triple<BimRelationKind, BimElementRef, BimElementRef>>()
        fun add(kind: BimRelationKind, source: BimElementRef, target: BimElementRef) {
            out += Triple(kind, source, target)
        }
        for (node in document.nodes()) {
            add(BimRelationKind.NODE_LEVEL, BimElementRef.of(node.id), BimElementRef.of(node.levelId))
        }
        for (wall in document.walls()) {
            val ref = BimElementRef.of(wall.id)
            add(BimRelationKind.WALL_NODE, ref, BimElementRef.of(wall.startNodeId))
            add(BimRelationKind.WALL_NODE, ref, BimElementRef.of(wall.endNodeId))
            add(BimRelationKind.WALL_LEVEL, ref, BimElementRef.of(wall.levelId))
        }
        for (opening in document.openings()) {
            add(BimRelationKind.OPENING_HOST, BimElementRef.of(opening.id), BimElementRef.of(opening.hostWallId))
        }
        for (space in document.spaces()) {
            val ref = BimElementRef.of(space.id)
            add(BimRelationKind.SPACE_LEVEL, ref, BimElementRef.of(space.levelId))
            space.boundaryNodeIds.forEach { add(BimRelationKind.SPACE_NODE, ref, BimElementRef.of(it)) }
            space.boundaryWallIds.forEach { add(BimRelationKind.SPACE_WALL, ref, BimElementRef.of(it)) }
        }
        return out
    }

    fun relationChanges(before: BimDocument, after: BimDocument): List<BimRelationChange> {
        val old = relations(before)
        val new = relations(after)
        return Collections.unmodifiableList(
            ((old - new).map { BimRelationChange(it.first, it.second, it.third, false) } +
                (new - old).map { BimRelationChange(it.first, it.second, it.third, true) })
                .sortedWith(compareBy<BimRelationChange>({ it.source }, { it.kind }, { it.target }, { it.added }))
        )
    }

    /** Transitivo: quien referencia a un dependiente afectado también lo está. */
    fun affectedDependents(
        before: BimDocument,
        after: BimDocument,
        changes: List<BimElementChange>
    ): List<BimElementRef> {
        val changed = changes.mapTo(HashSet()) { it.element }
        val reverse = HashMap<BimElementRef, MutableList<BimElementRef>>()
        for ((_, source, target) in relations(before) + relations(after)) {
            reverse.getOrPut(target) { ArrayList() } += source
        }
        val seen = HashSet(changed)
        val pending = ArrayDeque(changed)
        while (pending.isNotEmpty()) {
            for (dependent in reverse[pending.removeFirst()].orEmpty()) {
                if (seen.add(dependent)) pending.addLast(dependent)
            }
        }
        return Collections.unmodifiableList((seen - changed).sorted())
    }

    /** Derivaciones existentes cuyas entradas difieren entre los dos snapshots. */
    fun invalidated(before: BimDocument, after: BimDocument): List<BimDerivationEffect> {
        val candidates = listOf(BimDerivationKind.WALL_BANDS)
            .map { BimDerivationEffect(it, BimDerivationScope.Document) } +
            (before.levelStore.keys + after.levelStore.keys).sortedBy { it.value }
                .map { BimDerivationEffect(BimDerivationKind.PLAN_PROJECTION, BimDerivationScope.Level(it)) }
        return Collections.unmodifiableList(candidates.filter { (kind, scope) ->
            BimDerivationInputs.recordsOf(before, kind, scope) != BimDerivationInputs.recordsOf(after, kind, scope)
        })
    }
}
