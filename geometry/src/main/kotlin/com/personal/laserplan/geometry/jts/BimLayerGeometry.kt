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
 * reparte su huella en franjas. En una esquina de dos muros se resuelve como en
 * obra: la fábrica de uno pasa hasta la cara exterior de la fábrica del otro,
 * que se le une a tope, y los acabados y aislamientos doblan la esquina sin
 * interrumpirse. Pasa el muro elegido por el usuario; sin elección, el más
 * grueso y, a igual espesor, el más largo. En una T, la capa del muro que llega atraviesa las capas de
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
        val shapes = LinkedHashMap<BimWallId, Geometry>()
        areas.forEach { (id, parts) -> shapes[id] = UnaryUnionOp.union(parts) }
        matchCorners(document, frames, shapes)
        val pieces = LinkedHashMap<BimWallId, MutableList<Geometry>>()
        shapes.forEach { (id, area) ->
            val frame = frames.getValue(id)
            pieces[id] = frame.strips.indices
                .map { factory.buildGeometry(polygons(area.intersection(frame.strip(it)))) }.toMutableList()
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
                        val solid = factory.buildGeometry(polygons(tongue))
                        hosts.forEach { through ->
                            pieces[through.wall.id]?.let { list ->
                                list.indices.forEach {
                                    list[it] = factory.buildGeometry(polygons(list[it].difference(solid)))
                                }
                            }
                        }
                        own[index] = factory.buildGeometry(polygons(own[index].union(solid)))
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

    /**
     * Reparte de nuevo la zona de cada esquina de dos muros: la junta pasa por el
     * encuentro de las caras exteriores, los bordes del núcleo y las caras interiores.
     */
    private fun matchCorners(
        document: BimDocument,
        frames: Map<BimWallId, Frame>,
        shapes: MutableMap<BimWallId, Geometry>
    ) {
        val walls = document.walls()
        document.nodes().forEach corners@{ node ->
            val incident = walls.filter { it.startNodeId == node.id || it.endNodeId == node.id }
            if (incident.size != 2) return@corners
            fun length(wall: BimWall) = document.node(wall.startNodeId)!!.position
                .distanceTo(document.node(wall.endNodeId)!!.position)
            // El primero es el muro que pasa.
            val (a, b) = incident.sortedWith(
                compareByDescending<BimWall> { it.runId == node.throughRunId }
                    .thenByDescending { it.thicknessMm }
                    .thenByDescending { length(it) }
                    .thenBy { it.id.value }
            )
            if (a.heightMm != b.heightMm || a.baseOffsetMm != b.baseOffsetMm) return@corners
            val first = shapes[a.id] ?: return@corners
            val second = shapes[b.id] ?: return@corners
            val origin = node.position
            fun direction(wall: BimWall): Pair<Double, Double> {
                val other = document.node(
                    if (wall.startNodeId == node.id) wall.endNodeId else wall.startNodeId
                )!!.position
                val length = origin.distanceTo(other)
                return (other.xMm - origin.xMm) / length to (other.yMm - origin.yMm) / length
            }
            val ua = direction(a)
            val ub = direction(b)
            val cross = ua.first * ub.second - ua.second * ub.first
            // Casi alineados o muy agudos: se conserva la unión de la huella.
            if (abs(cross) < 1e-6 || ua.first * ub.first + ua.second * ub.second > ACUTE) return@corners

            class Leg(val frame: Frame, val u: Pair<Double, Double>, side: Double) {
                /** Normal hacia la cara exterior de la esquina. */
                val nx = -u.second * side
                val ny = u.first * side
                val layers: List<Strip> = run {
                    val probe = BimPoint2(origin.xMm + nx * 100.0, origin.yMm + ny * 100.0)
                    val outer = if (frame.offset(probe) - frame.offset(origin) >= 0.0) 1.0 else -1.0
                    frame.strips.sortedByDescending { outer * (it.from + it.to) }
                }
                val depths: List<Double> = layers.runningFold(0.0) { sum, it -> sum + abs(it.to - it.from) }
                val core: Pair<Double, Double>? = layers.indices
                    .filter { layers[it].function == BimLayerFunction.STRUCTURE }
                    .takeIf { it.isNotEmpty() }?.let { depths[it.first()] to depths[it.last() + 1] }
            }
            val side = if (cross > 0) -1.0 else 1.0
            val legA = Leg(frames.getValue(a.id), ua, side)
            val legB = Leg(frames.getValue(b.id), ub, -side)

            // Puntos de la junta: (fondo desde la cara exterior en el que pasa, en el otro).
            // Donde hay fábrica, la junta hace un escalón: la del que pasa llega hasta
            // la cara de fuera de la otra, y la otra termina en la cara de dentro.
            val anchors = ArrayList<Pair<Double, Double>>()
            if (legA.layers.map { it.function } == legB.layers.map { it.function }) {
                anchors += 0.0 to 0.0
                legA.layers.forEachIndexed { i, layer ->
                    if (layer.function == BimLayerFunction.STRUCTURE) {
                        anchors += legA.depths[i + 1] to legB.depths[i]
                    }
                    anchors += legA.depths[i + 1] to legB.depths[i + 1]
                }
            } else {
                val coreA = legA.core
                val coreB = legB.core
                anchors += 0.0 to 0.0
                if (coreA != null && coreB != null) {
                    anchors += coreA.first to coreB.first
                    anchors += coreA.second to coreB.first
                    anchors += coreA.second to coreB.second
                }
                anchors += legA.depths.last() to legB.depths.last()
            }
            fun meet(depthA: Double, depthB: Double): Coordinate {
                val oa = legA.frame.half - depthA
                val ob = legB.frame.half - depthB
                val px = origin.xMm + legA.nx * oa
                val py = origin.yMm + legA.ny * oa
                val qx = origin.xMm + legB.nx * ob
                val qy = origin.yMm + legB.ny * ob
                val t = ((qx - px) * ub.second - (qy - py) * ub.first) / cross
                return Coordinate(px + ua.first * t, py + ua.second * t)
            }
            val joint = anchors.map { meet(it.first, it.second) }
                .fold(ArrayList<Coordinate>()) { list, p ->
                    if (list.isEmpty() || list.last().distance(p) > 0.001) list.add(p)
                    list
                }
            if (joint.size < 2) return@corners
            val reach = 10.0 * (a.thicknessMm + b.thicknessMm) + 1000.0
            fun beyond(from: Coordinate, to: Coordinate): Coordinate {
                val length = from.distance(to)
                return Coordinate(to.x + (to.x - from.x) / length * reach, to.y + (to.y - from.y) / length * reach)
            }
            val line = listOf(beyond(joint[1], joint[0])) + joint +
                beyond(joint[joint.size - 2], joint[joint.size - 1])
            val far = 1000.0 * reach
            val ring = line +
                Coordinate(line.last().x + ua.first * far, line.last().y + ua.second * far) +
                Coordinate(line.first().x + ua.first * far, line.first().y + ua.second * far) +
                line.first()
            val half = factory.createPolygon(ring.toTypedArray())
            if (!half.isValid) return@corners
            val both = first.union(second)
            // El corte puede dejar además líneas sueltas donde la junta sigue un borde;
            // solo las superficies son material, y JTS no opera con la mezcla.
            fun surfaces(geometry: Geometry): Geometry = factory.buildGeometry(polygons(geometry))
            shapes[a.id] = surfaces(both.intersection(half))
            shapes[b.id] = surfaces(both.difference(half))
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
    private const val ACUTE = 0.866
    private const val MIN_AREA_MM2 = 1.0
}
