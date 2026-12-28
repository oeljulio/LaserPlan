package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimPlanRegion
import com.personal.laserplan.geometry.bim.BimPoint2
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.operation.buffer.BufferOp
import org.locationtech.jts.operation.buffer.BufferParameters
import org.locationtech.jts.operation.union.UnaryUnionOp

/** Contorno conjunto de regiones de muro contiguas, para trazar sin líneas internas. */
object BimPlanUnion {
    private val factory = GeometryFactory()

    private val unions = GeometryMemo<List<List<List<BimPoint2>>>, List<List<List<BimPoint2>>>>(512)

    /** Sella las grietas de redondeo entre regiones; solo afecta al dibujo. */
    private const val SEAM_MM = 0.01

    /** Cada elemento es un polígono: su anillo exterior seguido de sus huecos. */
    fun outlines(regions: List<BimPlanRegion>): List<List<List<BimPoint2>>> {
        if (regions.isEmpty()) return emptyList()
        // Solo cuentan los contornos: el muro del que vienen no cambia la unión.
        return unions.get(regions.map { listOf(it.outerRing) + it.holes }) { union(regions) }
    }

    /** Olvida las uniones guardadas. */
    internal fun clearCache() = unions.clear()

    private fun union(regions: List<BimPlanRegion>): List<List<List<BimPoint2>>> {
        fun closed(points: List<BimPoint2>) = factory.createLinearRing(
            (points + points.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
        )
        val union = UnaryUnionOp.union(
            regions.map { factory.createPolygon(closed(it.outerRing), it.holes.map(::closed).toTypedArray()) }
        )
        val sealed = BufferOp.bufferOp(
            union, SEAM_MM, BufferParameters().apply { joinStyle = BufferParameters.JOIN_MITRE }
        )
        fun ring(coordinates: Array<Coordinate>) = coordinates.dropLast(1).map { BimPoint2(it.x, it.y) }
        return (0 until sealed.numGeometries).mapNotNull { sealed.getGeometryN(it) as? Polygon }.map { polygon ->
            listOf(ring(polygon.exteriorRing.coordinates)) +
                (0 until polygon.numInteriorRing).map { ring(polygon.getInteriorRingN(it).coordinates) }
        }
    }
}
