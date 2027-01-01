package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomFace
import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.cos
import kotlin.math.sin

/** Qué clase de elemento nombra una etiqueta. */
enum class BimTagTarget { OPENING, COLUMN, ROOM }

/**
 * Etiqueta de un elemento en planta. Su texto se lee del modelo y su sitio se guarda como
 * separación desde el elemento, así que lo sigue cuando se mueve.
 */
data class BimTag(
    override val id: BimDraftingId,
    override val levelId: BimLevelId,
    val target: BimTagTarget,
    val targetId: String,
    val dxMm: Double,
    val dyMm: Double,
    /** Código escrito a mano; vacío usa el automático. */
    val code: String = "",
    /** Línea que une la etiqueta con el elemento. */
    val leader: Boolean = false
) : BimDraftingItem

/** Forma del recuadro de una etiqueta. */
enum class BimTagShape { CIRCLE, HEXAGON, BOX, DIAMOND }

/** Dónde va cada etiqueta, qué dice y cuáles faltan. */
object BimTags {
    private const val OFFSET_MM = 400.0

    /** Punto del elemento al que pertenece la etiqueta; nulo si ya no existe. */
    fun anchor(document: BimDocument, target: BimTagTarget, targetId: String): BimPoint2? = when (target) {
        BimTagTarget.OPENING -> document.opening(BimOpeningId(targetId))?.let { opening ->
            val wall = document.wall(opening.hostWallId) ?: return null
            val a = document.node(wall.startNodeId)?.position ?: return null
            val b = document.node(wall.endNodeId)?.position ?: return null
            val t = (opening.offsetFromStartMm + opening.widthMm / 2.0) / a.distanceTo(b)
            BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
        }
        BimTagTarget.COLUMN -> (document.element(BimBuildingId(targetId)) as? BimColumn)?.location
        BimTagTarget.ROOM -> document.spaces().firstOrNull { it.id.value == targetId }?.location
    }

    /** Dónde se dibuja la etiqueta. */
    fun position(document: BimDocument, tag: BimTag): BimPoint2? =
        anchor(document, tag.target, tag.targetId)?.let { BimPoint2(it.xMm + tag.dxMm, it.yMm + tag.dyMm) }

    /** [tag] colocada en [at]. */
    fun moved(document: BimDocument, tag: BimTag, at: BimPoint2): BimTag {
        val anchor = anchor(document, tag.target, tag.targetId) ?: return tag
        return tag.copy(dxMm = at.xMm - anchor.xMm, dyMm = at.yMm - anchor.yMm)
    }

    fun shape(document: BimDocument, tag: BimTag): BimTagShape = when (tag.target) {
        BimTagTarget.ROOM -> BimTagShape.DIAMOND
        BimTagTarget.COLUMN -> BimTagShape.BOX
        BimTagTarget.OPENING ->
            if (document.opening(BimOpeningId(tag.targetId))?.type == BimOpeningType.WINDOW) BimTagShape.HEXAGON
            else BimTagShape.CIRCLE
    }

    /** Código que lleva el elemento si no se escribe otro: el del cuadro o su nombre. */
    fun automaticCode(document: BimDocument, tag: BimTag): String = when (tag.target) {
        BimTagTarget.OPENING -> {
            val id = BimOpeningId(tag.targetId)
            val level = document.opening(id)?.let { document.wall(it.hostWallId) }?.levelId
            level?.let { BimCarpentrySchedule.rows(document, it).firstOrNull { row -> id in row.openings }?.mark }
                .orEmpty()
        }
        BimTagTarget.COLUMN -> (document.element(BimBuildingId(tag.targetId)) as? BimColumn)?.name.orEmpty()
        BimTagTarget.ROOM -> document.spaces().firstOrNull { it.id.value == tag.targetId }?.number.orEmpty()
    }

    /** Texto de la etiqueta: el código del elemento o, en un recinto, su número. */
    fun text(document: BimDocument, tag: BimTag): String = tag.code.ifBlank { automaticCode(document, tag) }

    /** El primer número sin usar después del mayor que haya. */
    fun nextRoomNumber(document: BimDocument): String =
        ((document.spaces().mapNotNull { it.number.toIntOrNull() }.maxOrNull() ?: 0) + 1).toString()

    /**
     * Órdenes que dejan puestas [tags]. El número de un recinto es suyo, no de la etiqueta:
     * lo que se escriba en ella cambia el recinto, y el que no tenga número recibe el siguiente.
     */
    fun commands(document: BimDocument, tags: List<BimTag>): List<BimCommand> {
        var next = nextRoomNumber(document).toInt()
        return tags.flatMap { tag ->
            if (tag.target != BimTagTarget.ROOM) return@flatMap listOf(BimCommand.PutDrafting(tag))
            val room = document.spaces().firstOrNull { it.id.value == tag.targetId }
                ?: return@flatMap listOf(BimCommand.PutDrafting(tag))
            val number = tag.code.trim().ifBlank { room.number }.ifBlank { (next++).toString() }
            listOfNotNull(
                BimCommand.PutSpace(room.copy(number = number)).takeIf { number != room.number },
                BimCommand.PutDrafting(tag.copy(code = ""))
            )
        }
    }

    /**
     * Etiqueta nueva en su sitio de partida: junto al hueco o al pilar, o en medio del
     * recinto. Nulo si el elemento no existe o no lleva código.
     */
    fun draft(
        document: BimDocument, levelId: BimLevelId, target: BimTagTarget, targetId: String,
        faces: List<BimRoomFace>, leader: Boolean
    ): BimTag? {
        val anchor = anchor(document, target, targetId) ?: return null
        val tag = BimTag(BimDraftingId.generate(), levelId, target, targetId, 0.0, 0.0, leader = leader)
        // Un recinto sin número lo recibe al ponerle la etiqueta.
        if (target != BimTagTarget.ROOM && automaticCode(document, tag).isBlank()) return null
        return when (target) {
            BimTagTarget.ROOM -> moved(
                document, tag, BimRoomGeometry.faceAt(faces, anchor)?.interiorPoint ?: anchor
            )
            BimTagTarget.COLUMN -> tag.copy(dxMm = OFFSET_MM, dyMm = OFFSET_MM)
            BimTagTarget.OPENING -> {
                val opening = document.opening(BimOpeningId(targetId))!!
                val wall = document.wall(opening.hostWallId)!!
                val a = document.node(wall.startNodeId)!!.position
                val b = document.node(wall.endNodeId)!!.position
                val angle = kotlin.math.atan2(b.yMm - a.yMm, b.xMm - a.xMm)
                val out = (if (opening.opensRight) 1.0 else -1.0) * (wall.thicknessMm / 2.0 + OFFSET_MM)
                tag.copy(dxMm = -sin(angle) * out, dyMm = cos(angle) * out)
            }
        }
    }

    /** Elementos de la planta que admiten etiqueta. */
    fun taggable(document: BimDocument, levelId: BimLevelId): List<Pair<BimTagTarget, String>> =
        document.openings()
            .filter { it.type != BimOpeningType.PASSAGE && document.wall(it.hostWallId)?.levelId == levelId }
            .map { BimTagTarget.OPENING to it.id.value } +
            BimStoreys.columnsOn(document, levelId).map { BimTagTarget.COLUMN to it.column.id.value } +
            document.spaces().filter { it.levelId == levelId && it.location != null }
                .map { BimTagTarget.ROOM to it.id.value }
}
