package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ajusta un pilar a los muros al colocarlo: toma su giro y, en los muros de
 * fachada, deja la cara del pilar enrasada con la cara exterior para que no
 * sobresalga. En muros interiores se centra en el eje.
 */
object BimColumnPlacement {
    private class Line(val mx: Double, val my: Double, val k: Double, val angle: Double)

    fun align(
        document: BimDocument, column: BimColumn, shells: List<List<BimPoint2>>, toleranceMm: Double
    ): BimColumn {
        val at = column.location
        val size = maxOf(column.widthMm, column.depthMm)
        val near = document.walls().filter { it.levelId == column.levelId }.mapNotNull { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@mapNotNull null
            val b = document.node(wall.endNodeId)?.position ?: return@mapNotNull null
            val length = a.distanceTo(b)
            if (length < 1.0) return@mapNotNull null
            val ux = (b.xMm - a.xMm) / length
            val uy = (b.yMm - a.yMm) / length
            val t = ((at.xMm - a.xMm) * ux + (at.yMm - a.yMm) * uy).coerceIn(0.0, length)
            val distance = at.distanceTo(BimPoint2(a.xMm + ux * t, a.yMm + uy * t))
            if (distance > maxOf(toleranceMm, (wall.thicknessMm + size) / 2.0)) null
            else Triple(distance, wall, a to b)
        }.sortedWith(compareBy({ it.first }, { it.second.id.value }))
        val first = near.firstOrNull() ?: return column
        fun direction(ends: Pair<BimPoint2, BimPoint2>): Pair<Double, Double> {
            val length = ends.first.distanceTo(ends.second)
            return (ends.second.xMm - ends.first.xMm) / length to (ends.second.yMm - ends.first.yMm) / length
        }
        val (ux, uy) = direction(first.third)
        var degrees = Math.toDegrees(atan2(uy, ux))
        while (degrees > 45.0) degrees -= 90.0
        while (degrees <= -45.0) degrees += 90.0
        val cosine = cos(Math.toRadians(degrees))
        val sine = sin(Math.toRadians(degrees))

        fun line(wall: BimWall, ends: Pair<BimPoint2, BimPoint2>): Line {
            val (dx, dy) = direction(ends)
            var nx = -dy
            var ny = dx
            val middle = BimPoint2((ends.first.xMm + ends.second.xMm) / 2, (ends.first.yMm + ends.second.yMm) / 2)
            val reach = wall.thicknessMm / 2.0 + 50.0
            fun outside(side: Double) = BimRoomGeometry.shellAt(
                shells, BimPoint2(middle.xMm + nx * reach * side, middle.yMm + ny * reach * side)
            ) == null
            val plus = outside(1.0)
            val minus = outside(-1.0)
            val extent = if (column.circular) column.widthMm else
                abs(nx * cosine + ny * sine) * column.widthMm + abs(-nx * sine + ny * cosine) * column.depthMm
            var shift = 0.0
            if (plus != minus) {
                if (minus) { nx = -nx; ny = -ny }
                shift = (wall.thicknessMm - extent) / 2.0
            }
            return Line(nx, ny, nx * ends.first.xMm + ny * ends.first.yMm + shift, atan2(dy, dx))
        }

        val one = line(first.second, first.third)
        val two = near.drop(1).map { line(it.second, it.third) }
            .firstOrNull { abs(sin(it.angle - one.angle)) > 0.2 }
        val centre = if (two == null) {
            val move = one.k - (one.mx * at.xMm + one.my * at.yMm)
            BimPoint2(at.xMm + one.mx * move, at.yMm + one.my * move)
        } else {
            val det = one.mx * two.my - one.my * two.mx
            BimPoint2((one.k * two.my - one.my * two.k) / det, (one.mx * two.k - one.k * two.mx) / det)
        }
        return column.copy(location = centre, rotationDeg = degrees)
    }
}
