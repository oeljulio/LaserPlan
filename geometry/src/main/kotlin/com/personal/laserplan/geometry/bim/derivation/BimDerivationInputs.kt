package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.BimRoomSeparator
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDocumentationId
import com.personal.laserplan.geometry.bim.BimDraftingCircle
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimDraftingItem
import com.personal.laserplan.geometry.bim.BimDraftingLine
import com.personal.laserplan.geometry.bim.BimDraftingPoint
import com.personal.laserplan.geometry.bim.BimDraftingPolyline
import com.personal.laserplan.geometry.bim.BimDraftingRectangle
import com.personal.laserplan.geometry.bim.BimDraftingText
import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimSlabId
import com.personal.laserplan.geometry.bim.BimSpaceId
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import java.security.MessageDigest

/** Categoría de un elemento fuente. [code] forma parte del fingerprint. */
enum class BimElementType(val code: String) {
    LEVEL("level"),
    NODE("node"),
    WALL("wall"),
    OPENING("opening"),
    SPACE("space"),
    DOCUMENTATION("documentation"),
    DRAFTING("drafting"),
    SLAB("slab"),
    SLAB_TYPE("slab-type"),
    BUILDING("building"),
    OPENING_STYLE("opening-style"), WALL_TYPE("wall-type"),
    MATERIAL("material"),
    SITE("site"),
    SECTION_TYPE("section-type"),
    PART_TYPE("part-type"),
    OBJECT_DEFINITION("object-definition")
}

/**
 * Referencia tipada a un elemento fuente. El tipo es necesario porque dos
 * categorías pueden usar el mismo texto de identificador.
 */
data class BimElementRef(val type: BimElementType, val id: String) : Comparable<BimElementRef> {
    override fun compareTo(other: BimElementRef): Int =
        compareValuesBy(this, other, { it.type.code }, { it.id })

    companion object {
        fun of(id: BimLevelId) = BimElementRef(BimElementType.LEVEL, id.value)
        fun of(id: BimNodeId) = BimElementRef(BimElementType.NODE, id.value)
        fun of(id: BimWallId) = BimElementRef(BimElementType.WALL, id.value)
        fun of(id: BimOpeningId) = BimElementRef(BimElementType.OPENING, id.value)
        fun of(id: BimSpaceId) = BimElementRef(BimElementType.SPACE, id.value)
        fun of(id: BimDocumentationId) = BimElementRef(BimElementType.DOCUMENTATION, id.value)
        fun of(id: BimSlabId) = BimElementRef(BimElementType.SLAB, id.value)
        fun of(id: BimDraftingId) = BimElementRef(BimElementType.DRAFTING, id.value)
    }
}

/** SHA-256 en hexadecimal de la codificación canónica de las entradas. */
@JvmInline
value class BimFingerprint(val value: String) {
    init {
        require(value.length == 64 && value.all { it in '0'..'9' || it in 'a'..'f' }) {
            "Fingerprint SHA-256 no válido."
        }
    }
}

/**
 * Entradas que lee una derivación. Cada elemento leído aporta un registro con
 * solo los campos que el cálculo consume; este registro es la única definición de
 * «dependencia», usada tanto por el fingerprint como por la invalidación.
 *
 * Codificación canónica (versión [ENCODING_VERSION]): secuencia de tokens
 * `longitud:texto`, registros ordenados por [BimElementRef], números como los 64
 * bits IEEE-754 en hexadecimal (`-0.0` se trata como `0.0`) y digest sobre las
 * unidades UTF-16 big-endian. No usa `hashCode`, identidad de objetos, orden de
 * inserción ni la configuración regional.
 *
 * Quien modifique lo que lee un cálculo debe actualizar [recordsOf].
 */
class BimDerivationInputs private constructor(
    val dependencies: List<BimElementRef>,
    val fingerprint: BimFingerprint
) {
    companion object {
        const val ENCODING_VERSION: Int = 1

        /** Entradas y fingerprint de una derivación; función pura. */
        fun of(document: BimDocument, kind: BimDerivationKind, scope: BimDerivationScope): BimDerivationInputs {
            val records = recordsOf(document, kind, scope)
            val canonical = StringBuilder().apply {
                token("laserplan.derivation-inputs")
                token(ENCODING_VERSION.toString())
                token(kind.code)
                when (scope) {
                    BimDerivationScope.Document -> token("document")
                    is BimDerivationScope.Level -> {
                        token("level")
                        token(scope.levelId.value)
                    }
                }
                for ((ref, fields) in records) {
                    token(ref.type.code)
                    token(ref.id)
                    token(fields.size.toString())
                    fields.forEach { token(it) }
                }
            }
            return BimDerivationInputs(records.keys.toList(), digest(canonical))
        }

        /** Registro canónico de cada elemento leído, ordenado por referencia. */
        internal fun recordsOf(
            document: BimDocument,
            kind: BimDerivationKind,
            scope: BimDerivationScope
        ): Map<BimElementRef, List<String>> {
            require(kind.isLevelScoped == (scope is BimDerivationScope.Level)) {
                "El ámbito $scope no corresponde a la derivación $kind."
            }
            val records = sortedMapOf<BimElementRef, List<String>>()
            when (kind) {
                BimDerivationKind.PLAN_PROJECTION ->
                    planRecords(document, (scope as BimDerivationScope.Level).levelId, records)
                // Los sólidos se construyen solo desde las bandas: mismas entradas.
                BimDerivationKind.WALL_BANDS -> wallRecords(document, records)
            }
            return records
        }

        /** Lo que lee el kernel de muros; el tipo de hueco no interviene. */
        private fun wallRecords(document: BimDocument, out: MutableMap<BimElementRef, List<String>>) {
            for (wall in document.walls()) {
                out[BimElementRef.of(wall.id)] = listOf(
                    wall.startNodeId.value, wall.endNodeId.value, wall.levelId.value,
                    number(wall.baseOffsetMm), number(wall.thicknessMm), number(wall.heightMm)
                ) + joinRecords(document, wall)
                document.level(wall.levelId)?.let {
                    out[BimElementRef.of(it.id)] = listOf(number(it.elevationMm))
                }
                addEndNodes(document, wall, out)
            }
            for (opening in document.openings()) {
                out[BimElementRef.of(opening.id)] = listOf(
                    opening.hostWallId.value, number(opening.offsetFromStartMm), number(opening.widthMm),
                    number(opening.heightMm), sill(opening)
                )
            }
        }

        /** Identidad de muro entero y encuentros elegidos; vacío en el caso por defecto. */
        private fun joinRecords(document: BimDocument, wall: BimWall): List<String> = listOfNotNull(
            wall.runId.takeIf { it != wall.id.value }?.let { "run:$it" },
            document.node(wall.startNodeId)?.throughRunId?.let { "through-start:$it" },
            document.node(wall.endNodeId)?.throughRunId?.let { "through-end:$it" }
        )

        /** Lo que lee la proyección de planta de un nivel. */
        private fun planRecords(
            document: BimDocument,
            levelId: BimLevelId,
            out: MutableMap<BimElementRef, List<String>>
        ) {
            // El registro del nivel solo expresa que existe.
            if (document.level(levelId) != null) out[BimElementRef.of(levelId)] = emptyList()
            for (wall in document.walls()) {
                if (wall.levelId != levelId) continue
                // La extensión vertical decide si una esquina se une en inglete.
                out[BimElementRef.of(wall.id)] = listOf(
                    wall.startNodeId.value, wall.endNodeId.value, number(wall.thicknessMm),
                    number(wall.baseOffsetMm), number(wall.heightMm)
                ) + joinRecords(document, wall)
                addEndNodes(document, wall, out)
            }
            for (opening in document.openings()) {
                if (document.wall(opening.hostWallId)?.levelId != levelId) continue
                out[BimElementRef.of(opening.id)] = listOf(
                    opening.hostWallId.value, opening.type.name, number(opening.offsetFromStartMm),
                    number(opening.widthMm), sill(opening)
                )
            }
            for (space in document.spaces()) {
                if (space.levelId != levelId) continue
                out[BimElementRef.of(space.id)] = space.boundaryNodeIds.map { it.value }
                space.boundaryNodeIds.forEach { addNode(document, it, out) }
            }
            for (item in document.documentation()) {
                if (item.levelId != levelId) continue
                out[BimElementRef.of(item.id)] =
                    point(item.anchor) + listOf(item.text, number(item.textHeightMm))
            }
            for (item in document.draftingItems()) {
                if (item.levelId != levelId) continue
                out[BimElementRef.of(item.id)] = drafting(item)
            }
        }

        private fun addEndNodes(document: BimDocument, wall: BimWall, out: MutableMap<BimElementRef, List<String>>) {
            addNode(document, wall.startNodeId, out)
            addNode(document, wall.endNodeId, out)
        }

        private fun addNode(document: BimDocument, id: BimNodeId, out: MutableMap<BimElementRef, List<String>>) {
            document.node(id)?.let { out[BimElementRef.of(id)] = point(it.position) }
        }

        private fun drafting(item: BimDraftingItem): List<String> = when (item) {
            is BimRoomSeparator -> listOf("separator") + point(item.start) + point(item.end)
            is BimDraftingLine -> listOf("line") + point(item.start) + point(item.end)
            is BimDraftingPolyline -> listOf("polyline") + item.points.flatMap(::point)
            is BimDraftingCircle -> listOf("circle") + point(item.center) + number(item.radiusMm)
            is BimDraftingPoint -> listOf("point") + point(item.position)
            is com.personal.laserplan.geometry.bim.BimGridLine ->
                listOf("grid", item.label) + point(item.start) + point(item.end)
            is BimDraftingRectangle ->
                listOf("rectangle") + point(item.origin) + number(item.widthMm) + number(item.heightMm)
            is BimDraftingText -> listOf("text") + point(item.anchor) + item.text + number(item.heightMm)
            is com.personal.laserplan.geometry.bim.BimDimensionLine ->
                listOf("dimension", item.toString())
            is com.personal.laserplan.geometry.bim.BimTag -> listOf("tag", item.toString())
        }

        private fun sill(opening: BimOpening): String = when (val sill = opening.sillHeightMm) {
            BimSillHeight.Unset -> "unset"
            is BimSillHeight.Defined -> number(sill.valueMm)
        }

        private fun point(value: BimPoint2): List<String> = listOf(number(value.xMm), number(value.yMm))

        private fun number(value: Double): String =
            (if (value == 0.0) 0.0 else value).toBits().toULong().toString(16).padStart(16, '0')

        private fun StringBuilder.token(value: String) {
            append(value.length).append(':').append(value)
        }

        private fun digest(canonical: CharSequence): BimFingerprint {
            val bytes = ByteArray(canonical.length * 2)
            for (i in canonical.indices) {
                bytes[i * 2] = (canonical[i].code ushr 8).toByte()
                bytes[i * 2 + 1] = canonical[i].code.toByte()
            }
            val hash = MessageDigest.getInstance("SHA-256").digest(bytes)
            return BimFingerprint(
                hash.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
            )
        }
    }
}
