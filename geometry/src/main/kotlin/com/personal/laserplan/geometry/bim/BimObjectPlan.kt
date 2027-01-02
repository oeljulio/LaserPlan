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
        // La planta de cada pieza es la sombra de sus caras que miran arriba, ya con sus huecos.
        val shapes = BimObjects.solids(element).mapNotNull { solid ->
            val faces = solid.triangles.chunked(3).mapNotNull { (a, b, c) ->
                val up = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                if (up <= 1.0) null else factory.createPolygon(
                    arrayOf(a, b, c, a).map { Coordinate(round(it.xMm), round(it.yMm)) }.toTypedArray()
                )
            }
            if (faces.isEmpty()) null else UnaryUnionOp.union(faces) to solid.triangles.maxOf { it.zMm }
        }
        val result = LinkedHashSet<Pair<BimPoint2, BimPoint2>>()
        shapes.forEach { (area, top) ->
            var line: Geometry = area.boundary
            val above = shapes.filter { it.second > top + TOLERANCE_MM }.map { it.first }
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

    private fun round(value: Double) = Math.round(value * 100.0) / 100.0
}
