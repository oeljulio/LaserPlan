package com.personal.laserplan.geometry.bim

import java.math.BigDecimal
import java.math.BigInteger

/** Datos de un muro del grupo que necesita el arreglo planar común. */
internal class Bim3PlanarWall(
    val wallId: BimWallId,
    val start: BimPoint2,
    val end: BimPoint2,
    val thicknessMm: Double,
    val startNodeId: String,
    val endNodeId: String,
    val bottomMm: Double,
    val topMm: Double,
    /** Huecos con alféizar definido: ID, inicio y fin medidos sobre el eje. */
    val openings: List<Triple<String, Double, Double>>
)

/** Caras del arreglo que ocupa una celda; referencia opaca para el kernel sólido. */
class Bim3PlanarFaces internal constructor(
    internal val group: Bim3PlanarGroup,
    internal val faces: Set<Int>
)

/**
 * Fuente 2D única de un grupo topológico: todos sus muros y huecos, de todas las
 * bandas Z, en un solo [Bim3PlanarArrangement]. Cada banda selecciona caras.
 *
 * El contorno de cada muro es el rectángulo del eje ± medio espesor, sumado de
 * forma exacta. Las jambas se definen sobre las caras del muro y el nodo
 * compartido sobre sus testeros, por construcción y no por búsqueda geométrica.
 */
internal class Bim3PlanarGroup(walls: List<Bim3PlanarWall>) {
    private val wallsById = walls.associateBy { it.wallId }
    private val featureWall = HashMap<String, Bim3PlanarWall>()
    private val footprints = HashMap<BimWallId, List<Bim3ExactPoint>>()
    private val cutouts = HashMap<Pair<BimWallId, String>, List<Bim3ExactPoint>>()
    private val segments = ArrayList<Bim3SourceSegment>()

    init {
        val incidentNodes = walls.flatMap { listOf(it.startNodeId, it.endNodeId) }
            .groupingBy { it }.eachCount()
        fun decimal(value: Double) = BigDecimal.valueOf(value)
        for (wall in walls.sortedBy { it.wallId.value }) {
            val length = wall.start.distanceTo(wall.end)
            val axis = axis(wall)
            val (nx, ny) = halfThicknessNormal(wall, axis)
            val sx = decimal(wall.start.xMm)
            val sy = decimal(wall.start.yMm)
            val ex = decimal(wall.end.xMm)
            val ey = decimal(wall.end.yMm)
            val startLeft = Bim3ExactPoint.of(sx + nx, sy + ny)
            val endLeft = Bim3ExactPoint.of(ex + nx, ey + ny)
            val endRight = Bim3ExactPoint.of(ex - nx, ey - ny)
            val startRight = Bim3ExactPoint.of(sx - nx, sy - ny)
            footprints[wall.wallId] = listOf(startRight, endRight, endLeft, startLeft)

            fun add(ring: String, vararg chain: Bim3ExactPoint) {
                val key = "${wall.wallId.value.length}:${wall.wallId.value}:$ring"
                featureWall[key] = wall
                chain.toList().zipWithNext().forEach { (a, b) -> segments += Bim3SourceSegment(a, b, key) }
            }
            fun cap(ring: String, nodeId: String, from: Bim3ExactPoint, to: Bim3ExactPoint, x: BigDecimal, y: BigDecimal) {
                if (incidentNodes.getValue(nodeId) > 1) add(ring, from, Bim3ExactPoint.of(x, y), to)
                else add(ring, from, to)
            }
            add("outline:0", startLeft, endLeft)
            cap("outline:1", wall.endNodeId, endLeft, endRight, ex, ey)
            add("outline:2", endRight, startRight)
            cap("outline:3", wall.startNodeId, startRight, startLeft, sx, sy)

            for ((openingId, from, to) in wall.openings) {
                fun jamb(offset: Double): Pair<Bim3ExactPoint, Bim3ExactPoint> {
                    // Un único escalar Double sobre la dirección exacta; el extremo es exacto.
                    val along = if (offset >= length) axis.span
                        else decimal(offset / axis.primitiveLength).min(axis.span)
                    val dx = BigDecimal(axis.px) * along
                    val dy = BigDecimal(axis.py) * along
                    return Bim3ExactPoint.of(sx + nx + dx, sy + ny + dy) to
                        Bim3ExactPoint.of(sx - nx + dx, sy - ny + dy)
                }
                val first = jamb(from)
                val second = jamb(to)
                cutouts[wall.wallId to openingId] =
                    listOf(first.second, second.second, second.first, first.first)
                add("cutout:${openingId.length}:$openingId:0", first.first, first.second)
                add("cutout:${openingId.length}:$openingId:1", second.first, second.second)
            }
        }
    }

    /** Eje como dirección entera primitiva: fin - inicio = (px, py) · [span], en exacto. */
    private class Axis(val px: BigInteger, val py: BigInteger, val span: BigDecimal) {
        val primitiveLength: Double = kotlin.math.hypot(px.toDouble(), py.toDouble())
    }

    private fun axis(wall: Bim3PlanarWall): Axis {
        val dx = BigDecimal.valueOf(wall.end.xMm) - BigDecimal.valueOf(wall.start.xMm)
        val dy = BigDecimal.valueOf(wall.end.yMm) - BigDecimal.valueOf(wall.start.yMm)
        val scale = maxOf(dx.scale(), dy.scale(), 0)
        val x = dx.setScale(scale).unscaledValue()
        val y = dy.setScale(scale).unscaledValue()
        val divisor = x.gcd(y)
        return Axis(x / divisor, y / divisor, BigDecimal(divisor, scale))
    }

    /**
     * Normal izquierda de medio espesor: la dirección primitiva girada se
     * multiplica en exacto por un único escalar Double, porque la longitud es
     * irracional. Es exactamente perpendicular al eje, y las de muros colineales
     * son exactamente paralelas sea cual sea su espesor.
     */
    private fun halfThicknessNormal(wall: Bim3PlanarWall, axis: Axis): Pair<BigDecimal, BigDecimal> {
        val factor = BigDecimal.valueOf(wall.thicknessMm / 2.0 / axis.primitiveLength)
        return BigDecimal(axis.py.negate()) * factor to BigDecimal(axis.px) * factor
    }

    /**
     * Comprueba, sin usar las caras del arreglo como referencia, que las celdas
     * cubren exactamente cada muro activo: su área es la de su huella menos la
     * de sus huecos. Cada celda es (propietarios, bucles).
     */
    fun requireCoverage(
        cells: List<Pair<Set<BimWallId>, List<List<Int>>>>,
        activeCutouts: Map<BimWallId, List<String>>
    ) {
        val areas = cells.map { it.first to arrangement.doubleArea(it.second) }
        for ((wallId, openings) in activeCutouts) {
            val expected = openings.fold(Bim3ExactGeometry.doubleArea(footprints.getValue(wallId))) { rest, id ->
                rest - Bim3ExactGeometry.doubleArea(cutouts.getValue(wallId to id))
            }
            val covered = areas.filter { wallId in it.first }
                .fold(Bim3ExactGeometry.Rational.ZERO) { sum, cell -> sum + cell.second }
            check(covered == expected) {
                "Las celdas no cubren exactamente el muro ${wallId.value}."
            }
        }
    }

    /** Se calcula una sola vez, al seleccionar la primera banda. */
    val arrangement: Bim3PlanarArrangement by lazy { Bim3PlanarArrangement(segments) }

    /**
     * Muros activos en cada cara. [activeCutouts] contiene, por muro activo, los
     * huecos que lo recortan en la banda; un hueco solo recorta a su anfitrión.
     */
    fun owners(activeCutouts: Map<BimWallId, List<String>>): Map<Int, Set<BimWallId>> {
        val result = LinkedHashMap<Int, Set<BimWallId>>()
        for (face in arrangement.faces.indices) {
            val owners = activeCutouts.entries.filter { (wallId, openings) ->
                arrangement.isInside(face, footprints.getValue(wallId)) &&
                    openings.none { arrangement.isInside(face, cutouts.getValue(wallId to it)) }
            }.map { it.key }.sortedBy { it.value }
            if (owners.isNotEmpty()) result[face] = owners.toSet()
        }
        return result
    }

    /** Triángulos de una cara, con posiciones exactas. */
    fun triangles(face: Int): List<List<Bim3Point3>> {
        val corners = arrangement.faces[face].map {
            val point = arrangement.points[it]
            Bim3Point3(point.xMm, point.yMm, 0.0, arrangement.exactPoint(it))
        }
        val plane = Bim3ExactGeometry.scaled(corners).map { Bim3ExactGeometry.V2(it.x, it.y) }
        return Bim3ExactGeometry.triangulate(plane, listOf(corners.indices.toList()))
            .map { triangle -> triangle.map(corners::get) }
    }

    /** Área XY positiva entre caras de dos arreglos independientes, sin tolerancias. */
    fun overlaps(faces: Set<Int>, other: Bim3PlanarGroup, otherFaces: Set<Int>): Boolean {
        val others = otherFaces.flatMap(other::triangles)
        return faces.flatMap(::triangles).any { first ->
            others.any { second ->
                val points = Bim3ExactGeometry.scaled(first + second)
                    .map { Bim3ExactGeometry.V2(it.x, it.y) }
                Bim3ExactGeometry.hasPositiveAreaOverlap(points.take(3), points.drop(3))
            }
        }
    }

    fun nodeIds(featureKey: String): List<String> = featureWall.getValue(featureKey).let {
        listOf(it.startNodeId, it.endNodeId).sorted()
    }

    /** Indica si el muro de la feature llega a la cota [z], incluidas sus tapas. */
    fun reaches(featureKey: String, z: Double): Boolean =
        featureWall.getValue(featureKey).let { z >= it.bottomMm && z <= it.topMm }

    fun isActive(featureKey: String, activeWalls: Set<BimWallId>): Boolean =
        featureWall.getValue(featureKey).wallId in activeWalls

    fun contains(wallId: BimWallId): Boolean = wallId in wallsById

    /** Verdadero si cada par de muros de las features comparte un nodo BIM. */
    fun explicitlyConnected(featureKeys: List<String>): Boolean {
        val nodes = featureKeys.map { nodeIds(it) }
        return nodes.indices.all { i ->
            (i + 1 until nodes.size).all { j -> nodes[i].any { it in nodes[j] } }
        }
    }
}
