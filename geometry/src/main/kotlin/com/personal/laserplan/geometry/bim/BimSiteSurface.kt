package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimTriangulation
import kotlin.math.ceil
import kotlin.math.floor

/** Tramo de una curva de nivel; [zMm] respecto a la cota 0,00. */
data class BimContourSegment(val zMm: Double, val from: BimPoint2, val to: BimPoint2)

/**
 * Superficie del terreno derivada de sus puntos (triangulación de Delaunay). Cubre la
 * envolvente convexa de los puntos; fuera de ella no hay terreno y no se inventa.
 */
class BimTerrainSurface private constructor(
    /** Vértices de tres en tres, en sentido antihorario visto desde arriba. */
    val triangles: List<BimPoint3>
) {
    val isEmpty: Boolean get() = triangles.isEmpty()

    /** Altura del terreno en planta, o nulo fuera de él. */
    fun heightAt(point: BimPoint2): Double? {
        triangles.chunked(3).forEach { (a, b, c) ->
            val det = (b.yMm - c.yMm) * (a.xMm - c.xMm) + (c.xMm - b.xMm) * (a.yMm - c.yMm)
            val u = ((b.yMm - c.yMm) * (point.xMm - c.xMm) + (c.xMm - b.xMm) * (point.yMm - c.yMm)) / det
            val v = ((c.yMm - a.yMm) * (point.xMm - c.xMm) + (a.xMm - c.xMm) * (point.yMm - c.yMm)) / det
            val w = 1.0 - u - v
            if (u >= -1e-9 && v >= -1e-9 && w >= -1e-9) return u * a.zMm + v * b.zMm + w * c.zMm
        }
        return null
    }

    /** Curvas de nivel cada [intervalMm]. */
    fun contours(intervalMm: Double): List<BimContourSegment> {
        require(intervalMm > 0.0) { "El intervalo debe ser positivo." }
        val out = ArrayList<BimContourSegment>()
        triangles.chunked(3).forEach { corners ->
            val low = corners.minOf { it.zMm }
            val high = corners.maxOf { it.zMm }
            var step = ceil(low / intervalMm).toLong()
            val last = floor(high / intervalMm).toLong()
            while (step <= last) {
                val z = step * intervalMm
                val crossing = ArrayList<BimPoint2>(2)
                for (i in 0 until 3) {
                    val a = corners[i]
                    val b = corners[(i + 1) % 3]
                    // Semiabierto: un vértice a la altura exacta cuenta una sola vez.
                    if ((a.zMm >= z) == (b.zMm >= z)) continue
                    val t = (z - a.zMm) / (b.zMm - a.zMm)
                    crossing += BimPoint2(a.xMm + (b.xMm - a.xMm) * t, a.yMm + (b.yMm - a.yMm) * t)
                }
                if (crossing.size == 2 && crossing[0].distanceTo(crossing[1]) > 0.5) {
                    out += BimContourSegment(z, crossing[0], crossing[1])
                }
                step++
            }
        }
        return out
    }

    /** Ver [BimTerrainSurface.Companion.profile]. */
    fun profile(from: BimPoint2, to: BimPoint2): List<Pair<BimPoint2, BimPoint2>> = profile(triangles, from, to)

    companion object {
        /**
         * Perfil del terreno bajo el segmento [from]-[to]: tramos (distancia desde [from],
         * altura). Donde no hay terreno no hay tramo.
         */
        fun profile(triangles: List<BimPoint3>, from: BimPoint2, to: BimPoint2): List<Pair<BimPoint2, BimPoint2>> {
            val length = from.distanceTo(to)
            if (length < 1.0) return emptyList()
            val dx = to.xMm - from.xMm
            val dy = to.yMm - from.yMm
            val out = ArrayList<Pair<BimPoint2, BimPoint2>>()
            triangles.chunked(3).forEach { corners ->
                var enter = 0.0
                var leave = 1.0
                for (i in 0 until 3) {
                    val a = corners[i]
                    val b = corners[(i + 1) % 3]
                    // Positivo a la izquierda del lado, que es el interior.
                    fun side(x: Double, y: Double) = (b.xMm - a.xMm) * (y - a.yMm) - (b.yMm - a.yMm) * (x - a.xMm)
                    val s0 = side(from.xMm, from.yMm)
                    val s1 = side(to.xMm, to.yMm)
                    if (s0 < 0.0 && s1 < 0.0) return@forEach
                    if (s0 < 0.0) enter = maxOf(enter, s0 / (s0 - s1))
                    if (s1 < 0.0) leave = minOf(leave, s0 / (s0 - s1))
                }
                if ((leave - enter) * length < 0.5) return@forEach
                val (a, b, c) = corners
                val det = (b.yMm - c.yMm) * (a.xMm - c.xMm) + (c.xMm - b.xMm) * (a.yMm - c.yMm)
                fun at(t: Double): BimPoint2 {
                    val x = from.xMm + dx * t
                    val y = from.yMm + dy * t
                    val u = ((b.yMm - c.yMm) * (x - c.xMm) + (c.xMm - b.xMm) * (y - c.yMm)) / det
                    val v = ((c.yMm - a.yMm) * (x - c.xMm) + (a.xMm - c.xMm) * (y - c.yMm)) / det
                    return BimPoint2(t * length, u * a.zMm + v * b.zMm + (1.0 - u - v) * c.zMm)
                }
                out += at(enter) to at(leave)
            }
            return out.sortedBy { it.first.xMm }
        }

        fun of(points: List<BimTerrainPoint>): BimTerrainSurface {
            // Cada cambio del edificio vuelve a pedir el mismo terreno; se triangula una vez.
            last?.let { (source, surface) -> if (source === points) return surface }
            val surface = BimTerrainSurface(
                if (points.size < 3) emptyList()
                else BimTriangulation.delaunay(points.map { BimPoint3(it.xMm, it.yMm, it.zMm) })
            )
            last = points to surface
            return surface
        }

        @Volatile
        private var last: Pair<List<BimTerrainPoint>, BimTerrainSurface>? = null
    }
}
