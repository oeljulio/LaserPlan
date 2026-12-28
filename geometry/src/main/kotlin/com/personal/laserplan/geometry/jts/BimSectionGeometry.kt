package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimPoint2
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.PrecisionModel
import org.locationtech.jts.operation.overlayng.UnaryUnionNG
import org.locationtech.jts.operation.polygonize.Polygonizer
import kotlin.math.abs

/**
 * Regiones para las vistas derivadas del 3D. Cada región es un contorno seguido
 * de sus huecos. Se trabaja en una rejilla de una milésima de milímetro.
 */
object BimSectionGeometry {
    private val factory = GeometryFactory()
    private val precision = PrecisionModel(1000.0)

    /** Unión de polígonos simples, por ejemplo las caras de un elemento vistas desde arriba. */
    fun union(rings: List<List<BimPoint2>>): List<List<List<BimPoint2>>> {
        val polygons = rings.filter { it.size >= 3 && abs(BimRoomGeometry.signedArea(it)) > 0.5 }.map { ring ->
            factory.createPolygon((ring + ring.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray())
        }
        if (polygons.isEmpty()) return emptyList()
        return regions(UnaryUnionNG.union(polygons, factory, precision))
    }

    /**
     * Zonas macizas de un corte. [segments] son las aristas de la sección, con el
     * macizo a su izquierda: las caras compartidas entre piezas se anulan solas.
     */
    fun section(segments: List<Pair<BimPoint2, BimPoint2>>): List<List<List<BimPoint2>>> {
        val lines = segments.filter { it.first.distanceTo(it.second) > 0.002 }.map { (a, b) ->
            factory.createLineString(arrayOf(Coordinate(a.xMm, a.yMm), Coordinate(b.xMm, b.yMm)))
        }
        if (lines.isEmpty()) return emptyList()
        val polygonizer = Polygonizer()
        polygonizer.add(UnaryUnionNG.union(lines, factory, precision))
        val faces = polygonizer.polygons.map { it as Polygon }.filter { face ->
            val inside = face.interiorPoint
            winding(segments, inside.x, inside.y) != 0
        }
        if (faces.isEmpty()) return emptyList()
        return regions(UnaryUnionNG.union(faces, factory, precision))
    }

    /** Punto seguro dentro del contorno, también si es cóncavo. */
    fun interiorPoint(ring: List<BimPoint2>): BimPoint2 {
        val point = factory.createPolygon((ring + ring.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray())
            .interiorPoint
        return BimPoint2(point.x, point.y)
    }

    private fun winding(segments: List<Pair<BimPoint2, BimPoint2>>, x: Double, y: Double): Int {
        var result = 0
        for ((a, b) in segments) {
            val side = (b.xMm - a.xMm) * (y - a.yMm) - (x - a.xMm) * (b.yMm - a.yMm)
            if (a.yMm <= y && b.yMm > y && side > 0.0) result++
            else if (b.yMm <= y && a.yMm > y && side < 0.0) result--
        }
        return result
    }

    private fun regions(geometry: Geometry): List<List<List<BimPoint2>>> =
        (0 until geometry.numGeometries).map(geometry::getGeometryN).filterIsInstance<Polygon>()
            .filterNot { it.isEmpty }.map { polygon ->
                val outer = open(polygon.exteriorRing.coordinates, true)
                listOf(outer) + (0 until polygon.numInteriorRing).map {
                    open(polygon.getInteriorRingN(it).coordinates, false)
                }
            }

    private fun open(coordinates: Array<Coordinate>, counter: Boolean): List<BimPoint2> {
        val ring = coordinates.dropLast(1).map { BimPoint2(it.x, it.y) }
        return if ((BimRoomGeometry.signedArea(ring) > 0.0) == counter) ring else ring.reversed()
    }
}
