package com.personal.laserplan.geometry.bim

import kotlin.math.abs

/** Línea por la que se mide un muro. */
enum class BimDimensionReference { INTERIOR, EXTERIOR, AXIS }

/**
 * Tramo medido de un muro entero. [from] y [to] están sobre la línea elegida y
 * [side] indica hacia qué lado del eje queda (1 izquierda de inicio a fin, -1 derecha).
 */
data class BimWallSpan(val from: BimPoint2, val to: BimPoint2, val side: Int) {
    val lengthMm: Double get() = from.distanceTo(to)
}

/** Medidas derivadas de un muro según su cara o su eje. No se guardan. */
object BimWallDimensions {
    private const val PARALLEL = 1.0e-6

    /**
     * Lado interior: el único que da a un recinto y, si no se distingue, el
     * opuesto a la cara exterior del muro.
     */
    fun interiorSide(document: BimDocument, wallId: BimWallId, inRoom: (BimPoint2) -> Boolean): Int {
        val wall = document.wall(wallId) ?: throw BimModelException("El muro ya no existe.")
        val run = BimWallRuns.of(document, wallId)
        val a = document.node(run.startNodeId)!!.position
        val b = document.node(run.endNodeId)!!.position
        val length = a.distanceTo(b)
        val nx = -(b.yMm - a.yMm) / length
        val ny = (b.xMm - a.xMm) / length
        val reach = wall.thicknessMm / 2.0 + 5.0
        fun touches(side: Int) = listOf(0.25, 0.5, 0.75).any { t ->
            inRoom(
                BimPoint2(
                    a.xMm + (b.xMm - a.xMm) * t + nx * reach * side,
                    a.yMm + (b.yMm - a.yMm) * t + ny * reach * side
                )
            )
        }
        val left = touches(1)
        if (left != touches(-1)) return if (left) 1 else -1
        return if (wall.flipped) 1 else -1
    }

    /**
     * Tramo del muro entero por [reference]. Cada cara acaba donde se la
     * encuentra con los muros unidos: en la esquina interior o en la exterior.
     */
    fun span(
        document: BimDocument,
        wallId: BimWallId,
        reference: BimDimensionReference,
        interiorSide: Int
    ): BimWallSpan {
        val wall = document.wall(wallId) ?: throw BimModelException("El muro ya no existe.")
        val run = BimWallRuns.of(document, wallId)
        val a = document.node(run.startNodeId)!!.position
        val b = document.node(run.endNodeId)!!.position
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        val side = if (reference == BimDimensionReference.EXTERIOR) -interiorSide else interiorSide
        if (reference == BimDimensionReference.AXIS) return BimWallSpan(a, b, side)
        val offsetX = -uy * side * wall.thicknessMm / 2.0
        val offsetY = ux * side * wall.thicknessMm / 2.0

        /** Cuánto se mete hacia el muro (negativo: sobresale) la esquina de un extremo. */
        fun inset(nodeId: BimNodeId, node: BimPoint2, inX: Double, inY: Double): Double {
            val onSide = ArrayList<Double>()
            val across = ArrayList<Double>()
            document.walls()
                .filter { it.id !in run.wallIds && (it.startNodeId == nodeId || it.endNodeId == nodeId) }
                .forEach { other ->
                    val there = document.node(
                        if (other.startNodeId == nodeId) other.endNodeId else other.startNodeId
                    )!!.position
                    val size = node.distanceTo(there)
                    val dx = (there.xMm - node.xMm) / size
                    val dy = (there.yMm - node.yMm) / size
                    val cross = inX * dy - inY * dx
                    if (abs(cross) <= PARALLEL) return@forEach
                    val towards = dx * offsetX + dy * offsetY
                    listOf(1.0, -1.0).forEach { face ->
                        // Corte de la línea de cara con cada cara del otro muro.
                        val px = -dy * face * other.thicknessMm / 2.0 - offsetX
                        val py = dx * face * other.thicknessMm / 2.0 - offsetY
                        val along = (px * dy - py * dx) / cross
                        if (towards > PARALLEL) onSide.add(along) else across.add(along)
                    }
                }
            // Contra muros del mismo lado vale la cara cercana; en una esquina exterior, la lejana.
            return when {
                onSide.isNotEmpty() -> onSide.groupedMax()
                across.isNotEmpty() -> across.min()
                else -> 0.0
            }
        }

        val start = inset(run.startNodeId, a, ux, uy)
        val end = inset(run.endNodeId, b, -ux, -uy)
        return BimWallSpan(
            BimPoint2(a.xMm + offsetX + ux * start, a.yMm + offsetY + uy * start),
            BimPoint2(b.xMm + offsetX - ux * end, b.yMm + offsetY - uy * end),
            side
        )
    }

    /** De cada muro cuenta su cara cercana; entre varios, la que más recorta. */
    private fun List<Double>.groupedMax(): Double = chunked(2).maxOf { it.max() }
}
