package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.hypot

/**
 * Referencias de cota que son una línea entera: caras y ejes de muro, ejes de
 * replanteo y bordes de pilar, escalera, hueco, cubierta y forjado.
 *
 * Una cota a una línea se mide siempre a escuadra con ella. El punto guardado solo
 * recuerda dónde se tocó. El índice de un borde es `bordes * 1000 + posición`.
 */
object BimLineAnchors {
    private const val RING = 1000
    /** Seno máximo del ángulo entre dos líneas que se consideran paralelas. */
    private const val PARALLEL = 1.0e-4

    /** Extremos actuales de la línea de [anchor]; nulo si no es una línea o ya no existe. */
    fun lineOf(document: BimDocument, anchor: BimDimensionAnchor): Pair<BimPoint2, BimPoint2>? {
        val target = anchor.target ?: return null
        return when (anchor.kind) {
            BimAnchorKind.WALL_LINE -> wallLine(document, BimWallId(target), anchor.side)
            BimAnchorKind.AXIS -> BimGridCommands.lines(document).firstOrNull { it.id.value == target }
                ?.let { it.start to it.end }
            BimAnchorKind.EDGE -> document.element(BimBuildingId(target))
                ?.let { indexed(edges(it), anchor.index) }
            BimAnchorKind.SLAB_EDGE -> document.slabs().firstOrNull { it.id.value == target }
                ?.let { indexed(ringEdges(it.outline), anchor.index) }
            else -> null
        }
    }

    /** Pie de la perpendicular desde [point] a la recta que pasa por [line]. */
    fun foot(point: BimPoint2, line: Pair<BimPoint2, BimPoint2>): BimPoint2 {
        val (a, b) = line
        val dx = b.xMm - a.xMm
        val dy = b.yMm - a.yMm
        val t = ((point.xMm - a.xMm) * dx + (point.yMm - a.yMm) * dy) / (dx * dx + dy * dy)
        // Sin ruido de coma flotante en las líneas en ángulo recto.
        fun clean(value: Double) = Math.round(value * 1.0e6) / 1.0e6
        return BimPoint2(clean(a.xMm + dx * t), clean(a.yMm + dy * t))
    }

    fun parallel(a: Pair<BimPoint2, BimPoint2>, b: Pair<BimPoint2, BimPoint2>): Boolean {
        val ax = a.second.xMm - a.first.xMm
        val ay = a.second.yMm - a.first.yMm
        val bx = b.second.xMm - b.first.xMm
        val by = b.second.yMm - b.first.yMm
        return abs(ax * by - ay * bx) <= PARALLEL * hypot(ax, ay) * hypot(bx, by)
    }

    /**
     * Línea de [reference] más cercana a [point], a no más de [reach], sujeta por el
     * punto que se ha tocado. Sin referencia, de punto a punto, valen todas.
     */
    fun nearest(
        document: BimDocument,
        levelId: BimLevelId,
        reference: BimDimensionReference?,
        point: BimPoint2,
        reach: Double,
        inRoom: (BimPoint2) -> Boolean
    ): BimDimensionAnchor? {
        var best: BimDimensionAnchor? = null
        var bestDistance = reach
        candidates(document, levelId, reference, inRoom).forEach { draft ->
            val line = lineOf(document, draft) ?: return@forEach
            val distance = BimViewPick.distance(point, line.first, line.second)
            if (distance <= bestDistance) {
                bestDistance = distance
                best = draft.copy(point = foot(point, line))
            }
        }
        return best
    }

    private fun candidates(
        document: BimDocument,
        levelId: BimLevelId,
        reference: BimDimensionReference?,
        inRoom: (BimPoint2) -> Boolean
    ): List<BimDimensionAnchor> {
        val result = ArrayList<BimDimensionAnchor>()
        fun add(kind: BimAnchorKind, target: String, side: Int, index: Int = 0) {
            result += BimDimensionAnchor(kind, target, side, BimPoint2(0.0, 0.0), index)
        }
        document.walls().filter { it.levelId == levelId }.forEach { wall ->
            val sides = when (reference) {
                null -> listOf(1, -1, 0)
                BimDimensionReference.AXIS -> listOf(0)
                else -> BimDimensions.facingSides(
                    document, wall.id, reference,
                    BimWallDimensions.interiorSide(document, wall.id, inRoom), inRoom
                )
            }
            sides.forEach { add(BimAnchorKind.WALL_LINE, wall.id.value, it) }
        }
        if (reference == null || reference == BimDimensionReference.AXIS) {
            BimGridCommands.lines(document).forEach { add(BimAnchorKind.AXIS, it.id.value, 0) }
        }
        if (reference != null) return result
        fun addEdges(kind: BimAnchorKind, target: String, count: Int) =
            (0 until count).forEach { add(kind, target, 0, count * RING + it) }
        val columns = BimStoreys.columnsOn(document, levelId).map { it.column }
        val others = document.elements().filter {
            when (it) {
                // La escalera se ve en la planta de la que sale y en la que llega.
                is BimStair -> it.levelId == levelId || it.topLink?.levelId == levelId
                is BimSlabHole, is BimRoof -> it.levelId == levelId
                is BimColumn, is BimBeam, is BimDrainage, is BimRailing, is BimGate, is BimCeiling, is BimTiling, is BimObject -> false
            }
        }
        (columns + others).forEach { addEdges(BimAnchorKind.EDGE, it.id.value, edges(it).size) }
        document.slabs().filter { it.levelId == levelId }.forEach {
            addEdges(BimAnchorKind.SLAB_EDGE, it.id.value, ringEdges(it.outline).size)
        }
        return result
    }

    /** Lados de un elemento que valen como referencia; un pilar redondo no tiene. */
    private fun edges(element: BimBuildingElement): List<Pair<BimPoint2, BimPoint2>> = when (element) {
        is BimRoof -> ringEdges(element.outline)
        is BimColumn -> if (element.circular) emptyList()
        else BimElementPlacement.rings(element).flatMap(::ringEdges)
        is BimStair, is BimSlabHole -> BimElementPlacement.rings(element).flatMap(::ringEdges)
        is BimBeam, is BimDrainage, is BimRailing, is BimGate, is BimCeiling, is BimTiling, is BimObject -> emptyList()
    }

    private fun ringEdges(ring: List<BimPoint2>): List<Pair<BimPoint2, BimPoint2>> =
        if (ring.size < 2) emptyList() else ring.indices.map { ring[it] to ring[(it + 1) % ring.size] }

    private fun indexed(edges: List<Pair<BimPoint2, BimPoint2>>, index: Int) =
        if (index / RING == edges.size) edges.getOrNull(index % RING)?.takeIf { it.first.distanceTo(it.second) > 0.0 }
        else null

    /** Eje o cara de un muro entero. */
    private fun wallLine(document: BimDocument, id: BimWallId, side: Int): Pair<BimPoint2, BimPoint2>? {
        if (document.wall(id) == null) return null
        if (side != 0) {
            val span = BimWallDimensions.span(document, id, BimDimensionReference.INTERIOR, side)
            return span.from to span.to
        }
        val run = BimWallRuns.of(document, id)
        return document.node(run.startNodeId)!!.position to document.node(run.endNodeId)!!.position
    }
}
