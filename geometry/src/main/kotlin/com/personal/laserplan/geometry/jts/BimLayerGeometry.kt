package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimLayerFunction
import com.personal.laserplan.geometry.bim.BimMaterialId
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPlanRegion
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.operation.union.UnaryUnionOp
import kotlin.math.abs
import kotlin.math.hypot

/** Trozo de una capa en planta, listo para dibujar. Es derivado: no se guarda. */
data class BimLayerBand(
    val wallId: BimWallId,
    val materialId: BimMaterialId,
    val outerRing: List<BimPoint2>,
    val holes: List<List<BimPoint2>>
)

/**
 * Capas en planta a partir de las huellas ya unidas de la proyección: cada muro
 * reparte su huella en franjas, así que dos muros iguales en esquina se unen
 * capa con capa. En una T, la capa del muro que llega atraviesa las capas de
 * menor prioridad de la cara del muro que sigue.
 */
object BimLayerGeometry {
    private val factory = GeometryFactory()

    fun bands(document: BimDocument, regions: List<BimPlanRegion>): List<BimLayerBand> {
        val layered = document.walls().filter { wall ->
            wall.typeId?.let(document::wallType)?.layers?.isNotEmpty() == true
        }.associateBy { it.id }
        if (layered.isEmpty()) return emptyList()

        val areas = HashMap<BimWallId, MutableList<Geometry>>()
        regions.forEach { region ->
            val owner = region.contributingWallIds.sortedBy { it.value }.firstOrNull { it in layered }
                ?: return@forEach
            areas.getOrPut(owner) { ArrayList() } += polygon(region.outerRing, region.holes)
        }
        val frames = layered.mapValues { (_, wall) -> Frame(document, wall) }
        val pieces = LinkedHashMap<BimWallId, MutableList<Geometry>>()
        areas.forEach { (id, parts) ->
            val frame = frames.getValue(id)
            val area = UnaryUnionOp.union(parts)
            pieces[id] = frame.strips.indices.map { area.intersection(frame.strip(it)) }.toMutableList()
        }

        // Encuentros en T: el muro que llega atraviesa los acabados de menor prioridad.
        layered.values.forEach { branch ->
            val own = pieces[branch.id] ?: return@forEach
            val frame = frames.getValue(branch.id)
            listOf(branch.startNodeId to branch.endNodeId, branch.endNodeId to branch.startNodeId)
                .forEach ends@{ (node, other) ->
                    val hosts = through(document, node, branch).mapNotNull { frames[it.id] }
                    val host = hosts.firstOrNull() ?: return@ends
                    val away = document.node(other)!!.position
                    val side = if (host.offset(away) >= 0.0) 1.0 else -1.0
                    frame.strips.indices.forEach { index ->
                        val depth = host.depthBelow(side, frame.strips[index].function)
                        if (depth <= 0.0) return@forEach
                        val face = host.half * side
                        val zone = host.band(face, face - depth * side, host.offsetStation(document, node))
                        val tongue = frame.strip(index).intersection(zone)
                        if (tongue.isEmpty) return@forEach
                        hosts.forEach { through ->
                            pieces[through.wall.id]?.let { list ->
                                list.indices.forEach { list[it] = list[it].difference(tongue) }
                            }
                        }
                        own[index] = own[index].union(tongue)
                    }
                }
        }

        return pieces.flatMap { (id, list) ->
            val frame = frames.getValue(id)
            list.flatMapIndexed { index, geometry ->
                polygons(geometry).map { shape ->
                    BimLayerBand(
                        id, frame.strips[index].materialId,
                        points(shape.exteriorRing.coordinates),
                        (0 until shape.numInteriorRing).map { points(shape.getInteriorRingN(it).coordinates) }
                    )
                }
            }
        }
    }

    /** Los dos muros alineados que siguen de largo en [node], si [branch] llega en T. */
    private fun through(document: BimDocument, node: BimNodeId, branch: BimWall): List<BimWall> {
        val others = document.walls().filter {
            it.id != branch.id && (it.startNodeId == node || it.endNodeId == node)
        }
        val origin = document.node(node)!!.position
        fun direction(wall: BimWall): Pair<Double, Double> {
            val end = document.node(if (wall.startNodeId == node) wall.endNodeId else wall.startNodeId)!!.position
            val length = origin.distanceTo(end)
            return (end.xMm - origin.xMm) / length to (end.yMm - origin.yMm) / length
        }
        fun cosine(a: BimWall, b: BimWall): Double {
            val first = direction(a)
            val second = direction(b)
            return first.first * second.first + first.second * second.second
        }
        if (others.any { cosine(it, branch) < STRAIGHT }) return emptyList()
        others.forEach { a ->
            others.firstOrNull { it.id != a.id && cosine(a, it) < STRAIGHT }?.let { return listOf(a, it) }
        }
        return emptyList()
    }

    private class Strip(
        val materialId: BimMaterialId,
        val function: BimLayerFunction,
        val from: Double,
        val to: Double
    )

    /** Sistema local de un muro: estación a lo largo del eje y distancia a su izquierda. */
    private class Frame(document: BimDocument, val wall: BimWall) {
        private val start = document.node(wall.startNodeId)!!.position
        private val end = document.node(wall.endNodeId)!!.position
        private val length = hypot(end.xMm - start.xMm, end.yMm - start.yMm)
        private val ux = (end.xMm - start.xMm) / length
        private val uy = (end.yMm - start.yMm) / length
        val half = wall.thicknessMm / 2.0
        private val reach = 10.0 * wall.thicknessMm + 1000.0

        val strips: List<Strip> = run {
            val side = if (wall.flipped) -1.0 else 1.0
            var depth = 0.0
            wall.typeId!!.let { document.wallType(it)!! }.layers.map { layer ->
                val from = side * (half - depth)
                depth += layer.thicknessMm
                Strip(layer.materialId, layer.function, from, side * (half - depth))
            }
        }

        fun offset(p: BimPoint2): Double = -(p.xMm - start.xMm) * uy + (p.yMm - start.yMm) * ux

        fun offsetStation(document: BimDocument, node: BimNodeId): Double {
            val p = document.node(node)!!.position
            return (p.xMm - start.xMm) * ux + (p.yMm - start.yMm) * uy
        }

        /** Rectángulo entre dos distancias al eje, alrededor de la estación [center]. */
        fun band(a: Double, b: Double, center: Double, span: Double = reach): Geometry {
            fun at(s: Double, o: Double) = BimPoint2(start.xMm + ux * s - uy * o, start.yMm + uy * s + ux * o)
            return polygon(
                listOf(at(center - span, a), at(center + span, a), at(center + span, b), at(center - span, b)),
                emptyList()
            )
        }

        fun strip(index: Int): Geometry =
            band(strips[index].from, strips[index].to, length / 2.0, length / 2.0 + reach)

        /** Grosor de las capas de la cara [side] con menos prioridad que [function]. */
        fun depthBelow(side: Double, function: BimLayerFunction): Double {
            val fromFace = strips.sortedByDescending { side * (it.from + it.to) }
            return fromFace.takeWhile { it.function.priority < function.priority }
                .sumOf { abs(it.to - it.from) }
        }
    }

    private fun polygon(outer: List<BimPoint2>, holes: List<List<BimPoint2>>): Polygon {
        fun ring(points: List<BimPoint2>) = factory.createLinearRing(
            (points + points.first()).map { Coordinate(it.xMm, it.yMm) }.toTypedArray()
        )
        return factory.createPolygon(ring(outer), holes.map(::ring).toTypedArray())
    }

    private fun polygons(geometry: Geometry): List<Polygon> = (0 until geometry.numGeometries)
        .map(geometry::getGeometryN)
        .flatMap { if (it is Polygon) listOf(it) else if (it.numGeometries > 1) polygons(it) else emptyList() }
        .filter { !it.isEmpty && it.area > MIN_AREA_MM2 }

    private fun points(coordinates: Array<Coordinate>): List<BimPoint2> =
        coordinates.dropLast(1).map { BimPoint2(it.x, it.y) }

    private const val STRAIGHT = -0.999999999
    private const val MIN_AREA_MM2 = 1.0
}
