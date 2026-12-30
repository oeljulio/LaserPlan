package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimSiteDrape
import kotlin.math.ceil
import kotlin.math.hypot

/** Parcela y curvas de nivel tal como se ven en 3D: solo dibujo, no cambian el modelo. */
internal object BimSiteScene {
    private const val PARCEL_LIFT_MM = 40.0
    private const val LINE_LIFT_MM = 80.0
    private const val OUTLINE_MM = 300.0
    private const val CONTOUR_MM = 100.0
    private const val STEP_MM = 1000.0
    private val INTERVALS = listOf(100.0, 250.0, 500.0, 1000.0, 2000.0, 5000.0, 10_000.0, 25_000.0)

    fun parcel(site: BimSite, terrain: List<BimPoint3>): List<BimPoint3> =
        BimSiteDrape.surface(site.parcel, terrain, if (terrain.isEmpty()) -PARCEL_LIFT_MM else PARCEL_LIFT_MM)

    /** Separación de las curvas en 3D: unas ocho en todo el desnivel. */
    fun interval(terrain: List<BimPoint3>): Double {
        val range = if (terrain.isEmpty()) 0.0 else terrain.maxOf { it.zMm } - terrain.minOf { it.zMm }
        return INTERVALS.firstOrNull { it >= range / 8.0 } ?: INTERVALS.last()
    }

    /** Contorno de la parcela y curvas de nivel, como cintas planas (triángulos). */
    fun lines(site: BimSite, surface: BimTerrainSurface): List<BimPoint3> {
        val out = ArrayList<BimPoint3>()
        if (!surface.isEmpty) {
            surface.contours(interval(surface.triangles)).forEach {
                ribbon(
                    BimPoint3(it.from.xMm, it.from.yMm, it.zMm + LINE_LIFT_MM),
                    BimPoint3(it.to.xMm, it.to.yMm, it.zMm + LINE_LIFT_MM), CONTOUR_MM, out
                )
            }
        }
        if (site.parcel.size >= 3) {
            site.parcelSides().forEach { (from, to) ->
                // El contorno sigue el terreno a tramos cortos.
                val steps = ceil(from.distanceTo(to) / STEP_MM).toInt().coerceAtLeast(1)
                val points = (0..steps).map { i ->
                    val t = i.toDouble() / steps
                    val x = from.xMm + (to.xMm - from.xMm) * t
                    val y = from.yMm + (to.yMm - from.yMm) * t
                    BimPoint3(x, y, (surface.heightAt(BimPoint2(x, y)) ?: 0.0) + LINE_LIFT_MM)
                }
                points.zipWithNext().forEach { (a, b) -> ribbon(a, b, OUTLINE_MM, out) }
            }
        }
        return out
    }

    private fun ribbon(a: BimPoint3, b: BimPoint3, width: Double, out: MutableList<BimPoint3>) {
        val length = hypot(b.xMm - a.xMm, b.yMm - a.yMm)
        if (length < 1.0) return
        val x = -(b.yMm - a.yMm) / length * width / 2.0
        val y = (b.xMm - a.xMm) / length * width / 2.0
        val right = BimPoint3(a.xMm - x, a.yMm - y, a.zMm)
        val farRight = BimPoint3(b.xMm - x, b.yMm - y, b.zMm)
        val farLeft = BimPoint3(b.xMm + x, b.yMm + y, b.zMm)
        val left = BimPoint3(a.xMm + x, a.yMm + y, a.zMm)
        out += listOf(right, farRight, farLeft, right, farLeft, left)
    }
}
