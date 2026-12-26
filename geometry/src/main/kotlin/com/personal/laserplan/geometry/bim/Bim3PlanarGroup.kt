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
    val openings: List<Triple<String, Double, Double>>,
    /** Tramos de todos los huecos sobre el eje, con o sin corte; limitan el inglete. */
    val openingExtents: List<Pair<Double, Double>> = emptyList(),
    val runId: String = wallId.value,
    /** Muro entero elegido para mandar en cada extremo. */
    val startThroughRunId: String? = null,
    val endThroughRunId: String? = null
)

/** Caras del arreglo que ocupa una celda; referencia opaca para el kernel sólido. */
class Bim3PlanarFaces internal constructor(
    internal val group: Bim3PlanarGroup,
    internal val faces: Set<Int>,
    /**
     * Doble del área de la unión de todo el grupo en la banda, calculada por
     * recorte convexo sin usar el arreglo. Referencia de volumen independiente.
     */
    internal val bandUnionDoubleArea: Bim3ExactGeometry.Rational
)

/**
 * Fuente 2D única de un grupo topológico: todos sus muros y huecos, de todas las
 * bandas Z, en un solo [Bim3PlanarArrangement]. Cada banda selecciona caras.
 *
 * El contorno de cada muro es el rectángulo del eje ± medio espesor, sumado de
 * forma exacta, y recortado en las uniones ([Bim3WallJoins]). Las jambas se definen sobre las caras del muro y el nodo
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
        val corners = HashMap<BimWallId, Array<Bim3ExactPoint>>()
        val arms = ArrayList<Bim3WallJoins.Arm>()
        for (wall in walls) {
            val (nx, ny) = halfThicknessNormal(wall, axis(wall))
            val sx = decimal(wall.start.xMm)
            val sy = decimal(wall.start.yMm)
            val ex = decimal(wall.end.xMm)
            val ey = decimal(wall.end.yMm)
            // Orden antihorario: inicio derecha, fin derecha, fin izquierda, inicio izquierda.
            val footprint = arrayOf(
                Bim3ExactPoint.of(sx - nx, sy - ny), Bim3ExactPoint.of(ex - nx, ey - ny),
                Bim3ExactPoint.of(ex + nx, ey + ny), Bim3ExactPoint.of(sx + nx, sy + ny)
            )
            corners[wall.wallId] = footprint
            arms += Bim3WallJoins.Arm(wall, true, footprint)
            arms += Bim3WallJoins.Arm(wall, false, footprint)
        }
        Bim3WallJoins.miter(arms)
        // Contorno antihorario; el anillo 2 es la cara derecha, 1 el testero final,
        // 0 la cara izquierda y 3 el testero inicial.
        val polygons = corners.mapValuesTo(HashMap()) { (_, four) ->
            four.zip(listOf(2, 1, 0, 3)).map { Bim3WallJoins.Corner(it.first, it.second) }
        }
        Bim3WallJoins.trim(arms, polygons)
        for (wall in walls.sortedBy { it.wallId.value }) {
            val length = wall.start.distanceTo(wall.end)
            val axis = axis(wall)
            val (nx, ny) = halfThicknessNormal(wall, axis)
            val sx = decimal(wall.start.xMm)
            val sy = decimal(wall.start.yMm)
            val ex = decimal(wall.end.xMm)
            val ey = decimal(wall.end.yMm)
            val polygon = polygons.getValue(wall.wallId)
            footprints[wall.wallId] = polygon.map { it.point }

            fun add(ring: String, vararg chain: Bim3ExactPoint) {
                val key = "${wall.wallId.value.length}:${wall.wallId.value}:$ring"
                featureWall[key] = wall
                chain.toList().zipWithNext().forEach { (a, b) -> segments += Bim3SourceSegment(a, b, key) }
            }
            // El nodo compartido se declara como vértice del testero que lo atraviesa.
            fun passes(from: Bim3ExactPoint, node: Bim3ExactPoint, to: Bim3ExactPoint): Boolean {
                if (node == from || node == to || Bim3ExactPoint.orientation(from, to, node) != 0) return false
                val a = from.rounded()
                val b = to.rounded()
                val n = node.rounded()
                return (a.xMm - n.xMm) * (b.xMm - n.xMm) + (a.yMm - n.yMm) * (b.yMm - n.yMm) < 0
            }
            for (ring in 0..3) {
                val nodeId = if (ring == 1) wall.endNodeId else wall.startNodeId
                val node = if (ring == 1) Bim3ExactPoint.of(ex, ey) else Bim3ExactPoint.of(sx, sy)
                val split = ring % 2 == 1 && incidentNodes.getValue(nodeId) > 1
                for (i in polygon.indices) {
                    if (polygon[i].ring != ring) continue
                    // Las features se recorren en sentido horario.
                    val from = polygon[(i + 1) % polygon.size].point
                    val to = polygon[i].point
                    if (split && passes(from, node, to)) add("outline:$ring", from, node, to)
                    else add("outline:$ring", from, to)
                }
            }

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

    /** Material de un muro en una banda: su huella menos sus huecos activos, en piezas convexas. */
    fun material(wallId: BimWallId, openings: List<String>): List<Bim3ConvexArea.Convex> =
        Bim3ConvexArea.subtract(
            listOf(Bim3ConvexArea.Convex(footprints.getValue(wallId))),
            openings.map { cutout(wallId, it) }
        )

    /** Volumen en planta que ocupa un hueco a través de su anfitrión. */
    fun cutout(wallId: BimWallId, openingId: String): Bim3ConvexArea.Convex =
        Bim3ConvexArea.Convex(cutouts.getValue(wallId to openingId))

    /**
     * Comprueba, sin usar las caras del arreglo como referencia, que las celdas
     * cubren exactamente cada muro activo y que juntas miden lo mismo que la
     * unión de todos ellos. Cada celda es (propietarios, bucles).
     *
     * @return doble del área exacta de la unión.
     * @throws IllegalStateException si falta, sobra o se repite material.
     */
    fun requireCoverage(
        cells: List<Pair<Set<BimWallId>, List<List<Int>>>>,
        activeCutouts: Map<BimWallId, List<String>>
    ): Bim3ExactGeometry.Rational {
        val areas = cells.map { it.first to arrangement.doubleArea(it.second) }
        val materials = activeCutouts.entries.sortedBy { it.key.value }
            .map { (wallId, openings) -> wallId to material(wallId, openings) }
        for ((wallId, pieces) in materials) {
            val covered = areas.filter { wallId in it.first }
                .fold(Bim3ExactGeometry.Rational.ZERO) { sum, cell -> sum + cell.second }
            check(covered == Bim3ConvexArea.doubleArea(pieces)) {
                "Las celdas no cubren exactamente el muro ${wallId.value}."
            }
        }
        val union = Bim3ConvexArea.unionDoubleArea(materials.flatMap { it.second })
        check(areas.fold(Bim3ExactGeometry.Rational.ZERO) { sum, cell -> sum + cell.second } == union) {
            "Las celdas no miden lo mismo que la unión de los muros."
        }
        return union
    }

    /**
     * Primer par de muros activos sin nodo compartido cuyo material ocupa área
     * común. Un contacto así no tiene identidad topológica que lo autorice,
     * aunque quede oculto dentro de la unión.
     */
    fun unsharedPenetration(activeCutouts: Map<BimWallId, List<String>>): Pair<BimWallId, BimWallId>? {
        val materials = activeCutouts.entries.sortedBy { it.key.value }.map { (wallId, openings) ->
            wallsById.getValue(wallId) to material(wallId, openings)
        }
        val boxes = materials.map { Box.of(footprints.getValue(it.first.wallId)) }
        for (i in materials.indices) {
            for (j in i + 1 until materials.size) {
                if (!boxes[i].touches(boxes[j])) continue
                val (first, pieces) = materials[i]
                val (second, others) = materials[j]
                val nodes = listOf(second.startNodeId, second.endNodeId)
                if (first.startNodeId in nodes || first.endNodeId in nodes) continue
                val remaining = Bim3ConvexArea.subtract(pieces, others)
                if (Bim3ConvexArea.doubleArea(remaining) != Bim3ConvexArea.doubleArea(pieces)) {
                    return first.wallId to second.wallId
                }
            }
        }
        return null
    }

    /** Se calcula una sola vez, al seleccionar la primera banda. */
    val arrangement: Bim3PlanarArrangement by lazy { Bim3PlanarArrangement(segments) }

    /**
     * Muros activos en cada cara. [activeCutouts] contiene, por muro activo, los
     * huecos que lo recortan en la banda; un hueco solo recorta a su anfitrión.
     */
    fun owners(activeCutouts: Map<BimWallId, List<String>>): Map<Int, Set<BimWallId>> {
        val result = LinkedHashMap<Int, Set<BimWallId>>()
        val footprintBoxes = activeCutouts.keys.associateWith { Box.of(footprints.getValue(it)) }
        for (face in arrangement.faces.indices) {
            val box = Box.of(arrangement.faces[face].map(arrangement::exactPoint))
            val owners = activeCutouts.entries.filter { (wallId, openings) ->
                footprintBoxes.getValue(wallId).touches(box) &&
                    arrangement.isInside(face, footprints.getValue(wallId)) &&
                    openings.none { arrangement.isInside(face, cutouts.getValue(wallId to it)) }
            }.map { it.key }.sortedBy { it.value }
            if (owners.isNotEmpty()) result[face] = owners.toSet()
        }
        return result
    }

    /** Triángulos de una cara, con posiciones exactas. */
    fun triangles(face: Int): List<List<Bim3Point3>> = faceTriangles.getOrPut(face) {
        val corners = arrangement.faces[face].map {
            val point = arrangement.points[it]
            Bim3Point3(point.xMm, point.yMm, 0.0, arrangement.exactPoint(it))
        }
        val plane = Bim3ExactGeometry.scaled(corners).map { Bim3ExactGeometry.V2(it.x, it.y) }
        Bim3ExactGeometry.triangulate(plane, listOf(corners.indices.toList()))
            .map { triangle -> triangle.map(corners::get) }
    }

    private val faceTriangles = HashMap<Int, List<List<Bim3Point3>>>()

    /** Área XY positiva entre caras de dos arreglos independientes, sin tolerancias. */
    fun overlaps(faces: Set<Int>, other: Bim3PlanarGroup, otherFaces: Set<Int>): Boolean {
        fun box(points: List<Bim3Point3>) = Box.of(points.map { it.exactXY })
        val others = otherFaces.flatMap(other::triangles).map { box(it) to it }
        if (others.isEmpty()) return false
        val bounds = Box(
            others.minOf { it.first.minX }, others.minOf { it.first.minY },
            others.maxOf { it.first.maxX }, others.maxOf { it.first.maxY }
        )
        return faces.flatMap(::triangles).any { first ->
            val own = box(first)
            own.touches(bounds) && others.any { (otherBox, second) ->
                own.touches(otherBox) && Bim3ExactGeometry.scaled(first + second)
                    .map { Bim3ExactGeometry.V2(it.x, it.y) }
                    .let { Bim3ExactGeometry.hasPositiveAreaOverlap(it.take(3), it.drop(3)) }
            }
        }
    }

    /** Nodos BIM (ordenados) del muro que aporta la feature. */
    fun nodeIds(featureKey: String): List<String> = featureWall.getValue(featureKey).let {
        listOf(it.startNodeId, it.endNodeId).sorted()
    }

    /** Indica si el muro de la feature llega a la cota [z], incluidas sus tapas. */
    fun reaches(featureKey: String, z: Double): Boolean =
        featureWall.getValue(featureKey).let { z >= it.bottomMm && z <= it.topMm }

    /** El muro de la feature pertenece a [activeWalls]. */
    fun isActive(featureKey: String, activeWalls: Set<BimWallId>): Boolean =
        featureWall.getValue(featureKey).wallId in activeWalls

    /** El muro pertenece a este grupo topológico. */
    fun contains(wallId: BimWallId): Boolean = wallId in wallsById

    /** Contorno ya recortado en sus uniones, redondeado solo para dibujarlo. */
    fun outline(wallId: BimWallId): List<BimPoint2> = footprints.getValue(wallId).map { it.rounded() }

    /** Verdadero si cada par de muros de las features comparte un nodo BIM. */
    fun explicitlyConnected(featureKeys: List<String>): Boolean {
        val nodes = featureKeys.map { nodeIds(it) }
        return nodes.indices.all { i ->
            (i + 1 until nodes.size).all { j -> nodes[i].any { it in nodes[j] } }
        }
    }
}
