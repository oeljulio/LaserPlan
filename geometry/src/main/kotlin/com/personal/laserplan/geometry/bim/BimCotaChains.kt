package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Las cotas que salen al tocar un elemento, como parejas de puntos sujetos al modelo. */
object BimCotaChains {
    private const val SAME_MM = 1.0
    private const val PARALLEL = 1.0e-3

    /** Del hueco [openingId]: su anchura y lo que hay hasta lo siguiente a cada lado. */
    fun opening(
        document: BimDocument, openingId: BimOpeningId, side: Int, centers: Boolean
    ): List<Pair<BimDimensionAnchor, BimDimensionAnchor>> {
        val opening = document.opening(openingId) ?: return emptyList()
        val chain = BimDimensions.wholeWall(document, opening.hostWallId, side, centers)
        val own = chain.indices.filter { chain[it].target == openingId.value }
        if (own.isEmpty()) return emptyList()
        return chain.subList(maxOf(0, own.first() - 1), minOf(chain.size, own.last() + 2)).zipWithNext()
    }

    /**
     * Posición del pilar [columnId]: de su centro, en cada una de sus dos direcciones, al eje
     * de replanteo más cercano o, si no lo hay, al muro más cercano por [reference].
     */
    fun column(
        document: BimDocument, levelId: BimLevelId, columnId: BimBuildingId, reference: BimDimensionReference
    ): List<Pair<BimDimensionAnchor, BimDimensionAnchor>> {
        val column = document.element(columnId) as? BimColumn ?: return emptyList()
        val draft = BimDimensionAnchor(BimAnchorKind.OBJECT, columnId.value, 0, column.location)
        val centre = draft.copy(point = BimObjectAnchors.resolve(document, draft) ?: return emptyList())
        val axes = BimGridCommands.lines(document)
            .map { BimDimensionAnchor(BimAnchorKind.AXIS, it.id.value, 0, centre.point) }
        val sides = if (reference == BimDimensionReference.AXIS) listOf(0) else listOf(1, -1)
        val walls = document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }.flatMap { wall ->
            sides.map { BimDimensionAnchor(BimAnchorKind.WALL_LINE, wall.id.value, it, centre.point) }
        }
        val angle = Math.toRadians(BimElementPlacement.angle(column))
        val directions = listOf(cos(angle) to sin(angle), -sin(angle) to cos(angle))
        return directions.mapNotNull { (ux, uy) ->
            fun nearest(lines: List<BimDimensionAnchor>, onSegment: Boolean) = lines.mapNotNull { anchor ->
                val line = BimLineAnchors.lineOf(document, anchor) ?: return@mapNotNull null
                val (a, b) = line
                val dx = b.xMm - a.xMm
                val dy = b.yMm - a.yMm
                val length = hypot(dx, dy)
                // Solo las líneas a escuadra con la dirección que se mide.
                if (length <= 0.0 || abs(dx * ux + dy * uy) / length > PARALLEL) return@mapNotNull null
                val t = ((centre.point.xMm - a.xMm) * dx + (centre.point.yMm - a.yMm) * dy) / (length * length)
                // Un muro que no llega hasta el pilar no sirve de referencia.
                if (onSegment && (t < 0.0 || t > 1.0)) return@mapNotNull null
                val foot = BimLineAnchors.foot(centre.point, line)
                val distance = foot.distanceTo(centre.point)
                if (distance < SAME_MM) null else anchor.copy(point = foot) to distance
            }.minByOrNull { it.second }?.first
            (nearest(axes, false) ?: nearest(walls, true))?.let { it to centre }
        }
    }

    /** Si ya hay en la planta una cota entre esas dos mismas referencias. */
    fun exists(
        document: BimDocument, levelId: BimLevelId, from: BimDimensionAnchor, to: BimDimensionAnchor
    ): Boolean {
        fun same(a: BimDimensionAnchor, b: BimDimensionAnchor) =
            a.kind == b.kind && a.target == b.target && a.side == b.side && a.index == b.index && a.target != null
        return document.draftingItems().filterIsInstance<BimDimensionLine>().any {
            it.levelId == levelId && (same(it.from, from) && same(it.to, to) || same(it.from, to) && same(it.to, from))
        }
    }
}
