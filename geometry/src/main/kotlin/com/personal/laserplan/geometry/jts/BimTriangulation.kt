package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimPoint3
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.triangulate.DelaunayTriangulationBuilder

/** Triangulación de Delaunay en planta que conserva la altura de cada punto. */
internal object BimTriangulation {
    /** Triángulos (de tres en tres) antihorarios; vacío si todos los puntos están alineados. */
    fun delaunay(points: List<BimPoint3>): List<BimPoint3> {
        val heights = points.associate { (it.xMm to it.yMm) to it.zMm }
        val builder = DelaunayTriangulationBuilder()
        builder.setSites(points.map { Coordinate(it.xMm, it.yMm) })
        val result = builder.getTriangles(GeometryFactory())
        val out = ArrayList<BimPoint3>(result.numGeometries * 3)
        for (index in 0 until result.numGeometries) {
            val ring = (result.getGeometryN(index) as Polygon).exteriorRing.coordinates
            val corners = ring.take(3).map { BimPoint3(it.x, it.y, heights.getValue(it.x to it.y)) }
            val (a, b, c) = corners
            val turn = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
            if (turn > 0.0) out += corners else if (turn < 0.0) out += listOf(a, c, b)
        }
        return out
    }
}
