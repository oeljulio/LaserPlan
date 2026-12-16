package com.personal.laserplan.geometry

import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Cálculo puro de la posición de la etiqueta de una habitación.
 *
 * Usa el centro de la mayor esfera inscrita (pole of inaccessibility,
 * algoritmo polylabel) para que el número quede visualmente centrado y
 * siempre dentro del polígono, también en formas cóncavas, en U o estrechas.
 * El resultado se deriva del contorno y se recalcula cuando este cambia.
 */
object RoomLabelPlacement {

    private val EPS = GeometryTolerances.GEOMETRIC_EPSILON
    private const val MAX_ITERATIONS = 60_000

    private data class Cell(
        val x: Double,
        val y: Double,
        val h: Double,
        val d: Double,
        val max: Double
    )

    /**
     * Devuelve un punto estrictamente interior del polígono, lo más alejado
     * posible de sus bordes según la precisión de búsqueda.
     *
     * @throws InvalidGeometryException si el contorno no es un polígono simple
     *         con área positiva.
     */
    fun labelPointMm(outline: List<Point2D>): Point2D {
        if (outline.size < 3) {
            throw InvalidGeometryException("Un contorno de habitación necesita al menos 3 puntos")
        }
        if (!PlanGeometry.isSimplePolygon(outline)) {
            throw InvalidGeometryException("El contorno de la habitación no es simple")
        }
        val area = PlanGeometry.polygonAreaMm2(outline)
        if (area <= EPS) {
            throw InvalidGeometryException("El contorno de la habitación tiene área cero")
        }

        val minX = outline.minOf { it.x }
        val maxX = outline.maxOf { it.x }
        val minY = outline.minOf { it.y }
        val maxY = outline.maxOf { it.y }
        val width = maxX - minX
        val height = maxY - minY
        if (width <= EPS || height <= EPS) {
            return fallbackInterior(outline)
        }

        val precision = maxOf(1.0, min(width, height) / 500.0)
        val queue = PriorityQueue<Cell>(
            compareByDescending<Cell> { it.max }
                .thenBy { it.x }
                .thenBy { it.y }
        )

        fun addCell(cx: Double, cy: Double, h: Double) {
            val d = signedDistance(outline, cx, cy)
            queue.add(Cell(cx, cy, h, d, d + h * sqrt(2.0)))
        }

        val cellSize = min(width, height)
        val halfCell = cellSize / 2.0
        var x = minX
        while (x < maxX) {
            var y = minY
            while (y < maxY) {
                addCell(x + halfCell, y + halfCell, halfCell)
                y += cellSize
            }
            x += cellSize
        }

        val centroid = polygonCentroid(outline)
        val centroidD = signedDistance(outline, centroid.x, centroid.y)
        queue.add(Cell(centroid.x, centroid.y, 0.0, centroidD, centroidD))
        var best = Cell(centroid.x, centroid.y, 0.0, centroidD, centroidD)

        var iterations = 0
        while (queue.isNotEmpty() && iterations < MAX_ITERATIONS) {
            iterations++
            val cell = queue.poll()
            if (cell.d > best.d) best = cell
            if (cell.max - best.d <= precision) continue
            val h = cell.h / 2.0
            if (h <= 0.0) continue
            addCell(cell.x - h, cell.y - h, h)
            addCell(cell.x + h, cell.y - h, h)
            addCell(cell.x - h, cell.y + h, h)
            addCell(cell.x + h, cell.y + h, h)
        }

        if (best.d > EPS) {
            return Point2D(best.x, best.y)
        }
        return fallbackInterior(outline)
    }

    private fun signedDistance(outline: List<Point2D>, x: Double, y: Double): Double {
        var minDistanceSq = Double.POSITIVE_INFINITY
        var inside = false
        val n = outline.size
        var j = n - 1
        for (i in 0 until n) {
            val a = outline[i]
            val b = outline[j]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val lenSq = dx * dx + dy * dy
            val t = if (lenSq == 0.0) {
                0.0
            } else {
                (((x - a.x) * dx + (y - a.y) * dy) / lenSq).coerceIn(0.0, 1.0)
            }
            val px = a.x + t * dx
            val py = a.y + t * dy
            val ddx = x - px
            val ddy = y - py
            val distSq = ddx * ddx + ddy * ddy
            if (distSq < minDistanceSq) minDistanceSq = distSq
            val intersects = (a.y > y) != (b.y > y) &&
                x < (b.x - a.x) * (y - a.y) / (b.y - a.y) + a.x
            if (intersects) inside = !inside
            j = i
        }
        val distance = sqrt(minDistanceSq)
        return if (inside) distance else -distance
    }

    private fun polygonCentroid(outline: List<Point2D>): Point2D {
        var twiceArea = 0.0
        var cx = 0.0
        var cy = 0.0
        val n = outline.size
        for (i in 0 until n) {
            val a = outline[i]
            val b = outline[(i + 1) % n]
            val cross = a.x * b.y - b.x * a.y
            twiceArea += cross
            cx += (a.x + b.x) * cross
            cy += (a.y + b.y) * cross
        }
        if (abs(twiceArea) <= EPS) {
            return Point2D(
                outline.sumOf { it.x } / n,
                outline.sumOf { it.y } / n
            )
        }
        return Point2D(cx / (3.0 * twiceArea), cy / (3.0 * twiceArea))
    }

    private fun fallbackInterior(outline: List<Point2D>): Point2D {
        val centroid = polygonCentroid(outline)
        if (isStrictlyInside(outline, centroid)) return centroid

        var twiceArea = 0.0
        val n = outline.size
        for (i in 0 until n) {
            val a = outline[i]
            val b = outline[(i + 1) % n]
            twiceArea += a.x * b.y - b.x * a.y
        }
        val ccw = twiceArea > 0.0
        for (i in 0 until n) {
            val a = outline[i]
            val b = outline[(i + 1) % n]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = hypot(dx, dy)
            if (len <= EPS) continue
            val nx = if (ccw) -dy / len else dy / len
            val ny = if (ccw) dx / len else -dx / len
            var step = minOf(1.0, len * 0.01)
            while (step > EPS) {
                val probe = Point2D(
                    (a.x + b.x) / 2.0 + nx * step,
                    (a.y + b.y) / 2.0 + ny * step
                )
                if (isStrictlyInside(outline, probe)) return probe
                step /= 2.0
            }
        }
        throw InvalidGeometryException("No se pudo determinar un punto interior para la habitación")
    }

    private fun isStrictlyInside(outline: List<Point2D>, point: Point2D): Boolean {
        if (!PlanGeometry.polygonContains(outline, point)) return false
        val n = outline.size
        for (i in 0 until n) {
            val a = outline[i]
            val b = outline[(i + 1) % n]
            if (PlanGeometry.distancePointToSegment(point, Segment(a, b)) <= EPS) return false
        }
        return true
    }
}
