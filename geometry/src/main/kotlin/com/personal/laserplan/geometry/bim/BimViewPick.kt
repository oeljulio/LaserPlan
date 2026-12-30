package com.personal.laserplan.geometry.bim

import kotlin.math.hypot

/** Qué elemento de una planta está bajo un punto, para elegirlo en una vista. */
object BimViewPick {
    /** Primero lo pequeño: huecos, pilares y escaleras, muros y, al final, forjados con contorno. */
    fun element(
        document: BimDocument, levelId: BimLevelId, point: BimPoint2, toleranceMm: Double, hidden: Set<String>
    ): String? {
        val walls = document.walls().filter { it.levelId == levelId && it.id.value !in hidden }
        fun ends(wall: BimWall) = document.node(wall.startNodeId)!!.position to document.node(wall.endNodeId)!!.position
        for (wall in walls) {
            val (a, b) = ends(wall)
            val length = a.distanceTo(b)
            if (length <= 0.0) continue
            val ux = (b.xMm - a.xMm) / length
            val uy = (b.yMm - a.yMm) / length
            val station = (point.xMm - a.xMm) * ux + (point.yMm - a.yMm) * uy
            val side = (point.yMm - a.yMm) * ux - (point.xMm - a.xMm) * uy
            if (kotlin.math.abs(side) > wall.thicknessMm / 2 + toleranceMm) continue
            document.openings().firstOrNull {
                it.hostWallId == wall.id && it.id.value !in hidden &&
                    station >= it.offsetFromStartMm && station <= it.offsetFromStartMm + it.widthMm
            }?.let { return it.id.value }
        }
        BimPlanShapes.of(document, levelId).filter { it.id.value !in hidden }.forEach { shape ->
            if (shape.outlines.any { inside(it, point) }) return shape.id.value
        }
        walls.map { wall -> ends(wall).let { (a, b) -> wall to distance(point, a, b) - wall.thicknessMm / 2 } }
            .filter { it.second <= toleranceMm }.minByOrNull { it.second }?.let { return it.first.id.value }
        return document.slabs().firstOrNull {
            it.levelId == levelId && it.id.value !in hidden && it.outline.isNotEmpty() && inside(it.outline, point)
        }?.id?.value
    }

    /** Si el elemento al que va sujeto [anchor] está entre los ocultos [hidden]. */
    fun anchorHidden(document: BimDocument, anchor: BimDimensionAnchor, hidden: Set<String>): Boolean {
        val target = anchor.target ?: return false
        return when (anchor.kind) {
            BimAnchorKind.FREE -> false
            // Una esquina se sigue viendo mientras quede uno de sus muros.
            BimAnchorKind.NODE -> document.walls()
                .filter { it.startNodeId.value == target || it.endNodeId.value == target }
                .let { walls -> walls.isNotEmpty() && walls.all { it.id.value in hidden } }
            BimAnchorKind.WALL_START, BimAnchorKind.WALL_END -> target in hidden
            BimAnchorKind.JAMB_START, BimAnchorKind.JAMB_CENTER, BimAnchorKind.JAMB_END -> target in hidden ||
                document.openings().any { it.id.value == target && it.hostWallId.value in hidden }
            BimAnchorKind.OBJECT, BimAnchorKind.SLAB, BimAnchorKind.EDGE, BimAnchorKind.SLAB_EDGE -> target in hidden
            BimAnchorKind.WALL_LINE -> target in hidden
            BimAnchorKind.AXIS, BimAnchorKind.AXIS_CROSS -> false
        }
    }

    /** Distancia de [point] al segmento [a]-[b]. */
    fun distance(point: BimPoint2, a: BimPoint2, b: BimPoint2): Double {
        val dx = b.xMm - a.xMm
        val dy = b.yMm - a.yMm
        val length = dx * dx + dy * dy
        val t = if (length == 0.0) 0.0
        else (((point.xMm - a.xMm) * dx + (point.yMm - a.yMm) * dy) / length).coerceIn(0.0, 1.0)
        return hypot(point.xMm - a.xMm - dx * t, point.yMm - a.yMm - dy * t)
    }

    private fun inside(ring: List<BimPoint2>, point: BimPoint2): Boolean {
        var odd = false
        ring.indices.forEach { i ->
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            if ((a.yMm > point.yMm) != (b.yMm > point.yMm) &&
                point.xMm < a.xMm + (b.xMm - a.xMm) * (point.yMm - a.yMm) / (b.yMm - a.yMm)
            ) odd = !odd
        }
        return odd
    }
}
