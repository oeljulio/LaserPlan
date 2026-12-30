package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimPoint3
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.triangulate.polygon.PolygonTriangulator

/** Superficie de la parcela apoyada sobre el terreno, para verla en 3D. */
internal object BimSiteDrape {
    /**
     * Triángulos antihorarios (de tres en tres) de [ring] sobre [terrain], [liftMm] por
     * encima. Sin terreno queda plana en [liftMm]. Lo que caiga fuera del terreno no se rellena.
     */
    fun surface(ring: List<BimPoint2>, terrain: List<BimPoint3>, liftMm: Double): List<BimPoint3> {
        if (ring.size < 3) return emptyList()
        val factory = GeometryFactory()
        val closed = (ring + ring.first()).map { Coordinate(it.xMm, it.yMm) }
        val parcel = factory.createPolygon(closed.toTypedArray())
        val out = ArrayList<BimPoint3>()
        fun add(shape: Geometry, height: (Coordinate) -> Double) {
            for (index in 0 until shape.numGeometries) {
                val part = shape.getGeometryN(index) as? Polygon ?: continue
                if (part.isEmpty || part.area < 1.0) continue
                val triangles = PolygonTriangulator.triangulate(part)
                for (t in 0 until triangles.numGeometries) {
                    val corners = (triangles.getGeometryN(t) as Polygon).exteriorRing.coordinates.take(3)
                        .map { BimPoint3(it.x, it.y, height(it) + liftMm) }
                    val (a, b, c) = corners
                    val turn = (b.xMm - a.xMm) * (c.yMm - a.yMm) - (b.yMm - a.yMm) * (c.xMm - a.xMm)
                    if (turn > 0.0) out += corners else if (turn < 0.0) out += listOf(a, c, b)
                }
            }
        }
        if (terrain.isEmpty()) {
            add(parcel) { 0.0 }
            return out
        }
        terrain.chunked(3).forEach { (a, b, c) ->
            val face = factory.createPolygon(
                arrayOf(
                    Coordinate(a.xMm, a.yMm), Coordinate(b.xMm, b.yMm), Coordinate(c.xMm, c.yMm),
                    Coordinate(a.xMm, a.yMm)
                )
            )
            if (!face.envelopeInternal.intersects(parcel.envelopeInternal)) return@forEach
            val det = (b.yMm - c.yMm) * (a.xMm - c.xMm) + (c.xMm - b.xMm) * (a.yMm - c.yMm)
            if (det == 0.0) return@forEach
            add(parcel.intersection(face)) { p ->
                val u = ((b.yMm - c.yMm) * (p.x - c.xMm) + (c.xMm - b.xMm) * (p.y - c.yMm)) / det
                val v = ((c.yMm - a.yMm) * (p.x - c.xMm) + (a.xMm - c.xMm) * (p.y - c.yMm)) / det
                u * a.zMm + v * b.zMm + (1.0 - u - v) * c.zMm
            }
        }
        return out
    }
}
