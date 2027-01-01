package com.personal.laserplan.geometry.bim

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.LineString
import org.locationtech.jts.operation.union.UnaryUnionOp

/** Dibujo en planta de un objeto, sacado de sus piezas: no se dibuja un símbolo aparte. */
object BimObjectPlan {
    private val factory = GeometryFactory()
    private const val TOLERANCE_MM = 0.5

    /** Aristas vistas desde arriba: las de cada pieza menos lo que tapan las que están más altas. */
    fun lines(element: BimObject): List<Pair<BimPoint2, BimPoint2>> {
        val solids = BimObjects.solids(element)
        fun coordinates(ring: List<BimPoint2>) =
            (ring + ring.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
        val areas = solids.map { factory.createPolygon(coordinates(it.ring)) }
        val result = LinkedHashSet<Pair<BimPoint2, BimPoint2>>()
        solids.forEachIndexed { index, solid ->
            var line: Geometry = factory.createLineString(coordinates(solid.ring))
            val above = areas.filterIndexed { other, _ -> solids[other].topMm > solid.topMm + TOLERANCE_MM }
            if (above.isNotEmpty()) {
                // Un poco mayor, para tapar también las aristas que coinciden.
                line = line.difference(UnaryUnionOp.union(above).buffer(TOLERANCE_MM))
            }
            for (part in 0 until line.numGeometries) {
                val points = (line.getGeometryN(part) as? LineString)?.coordinates ?: continue
                for (i in 0 until points.size - 1) {
                    val a = BimPoint2(points[i].x, points[i].y)
                    val b = BimPoint2(points[i + 1].x, points[i + 1].y)
                    if (a.distanceTo(b) > 2 * TOLERANCE_MM && (b to a) !in result) result += a to b
                }
            }
        }
        return result.toList()
    }
}
