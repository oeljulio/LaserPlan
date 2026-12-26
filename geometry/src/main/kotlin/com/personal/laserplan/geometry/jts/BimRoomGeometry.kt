package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimPlanRegion
import com.personal.laserplan.geometry.bim.BimPoint2
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.operation.buffer.BufferOp
import org.locationtech.jts.operation.buffer.BufferParameters
import org.locationtech.jts.operation.union.UnaryUnionOp

/** Zona cerrada por caras de muro. Es derivada: no se guarda. */
data class BimRoomFace(
    val outerRing: List<BimPoint2>,
    val holes: List<List<BimPoint2>>,
    val areaMm2: Double,
    val perimeterMm: Double,
    /** Punto seguro dentro de la zona, para anclar el recinto y su etiqueta. */
    val interiorPoint: BimPoint2
)

/** Zonas interiores que dejan los muros unidos de una planta. */
object BimRoomGeometry {
    private val factory = GeometryFactory()

    /** Huecos menores que esto son restos de encuentros, no recintos. */
    private const val MINIMUM_AREA_MM2 = 1.0e5

    /** Sella las grietas de redondeo entre regiones contiguas; no cambia el modelo. */
    private const val SEAM_MM = 0.01

    fun faces(regions: List<BimPlanRegion>): List<BimRoomFace> {
        if (regions.isEmpty()) return emptyList()
        val parameters = BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        val walls = BufferOp.bufferOp(
            UnaryUnionOp.union(regions.map { polygon(it.outerRing, it.holes) }), SEAM_MM, parameters
        )
        val bounds = walls.envelopeInternal.apply { expandBy(1000.0) }
        val free = factory.toGeometry(bounds).difference(walls)
        return (0 until free.numGeometries)
            .mapNotNull { free.getGeometryN(it) as? Polygon }
            // La zona que toca el marco es el exterior.
            .filter { it.envelopeInternal.minX > bounds.minX && it.area >= MINIMUM_AREA_MM2 }
            .map { face ->
                val inside = face.interiorPoint.coordinate
                BimRoomFace(
                    ring(face.exteriorRing.coordinates),
                    (0 until face.numInteriorRing).map { ring(face.getInteriorRingN(it).coordinates) },
                    face.area,
                    face.length,
                    BimPoint2(inside.x, inside.y)
                )
            }
    }

    /** Zona que contiene [point]; nulo si está fuera o sobre un muro. */
    fun faceAt(faces: List<BimRoomFace>, point: BimPoint2): BimRoomFace? {
        val target = factory.createPoint(Coordinate(point.xMm, point.yMm))
        return faces.firstOrNull { polygon(it.outerRing, it.holes).contains(target) }
    }

    private fun ring(coordinates: Array<Coordinate>) = coordinates.dropLast(1).map { BimPoint2(it.x, it.y) }

    private fun polygon(outer: List<BimPoint2>, holes: List<List<BimPoint2>>): Geometry {
        fun closed(points: List<BimPoint2>) = factory.createLinearRing(
            (points + points.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
        )
        return factory.createPolygon(closed(outer), holes.map(::closed).toTypedArray())
    }
}
