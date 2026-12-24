package com.personal.laserplan.geometry.bim

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.triangulate.polygon.ConstrainedDelaunayTriangulator
import java.math.BigDecimal

/**
 * Triangulación de caras y detección conservadora de intersecciones entre
 * triángulos de caras distintas. No cambia coordenadas ni aplica tolerancias.
 *
 * JTS se usa únicamente para triangular polígonos coplanares 2D.
 * La clasificación de intersecciones coplanares usa SAT, orientación y
 * predicados de segmentos 2D con BigDecimal; los filtros espaciales y las
 * relaciones 3D también operan sobre representaciones decimales canónicas
 * de los valores Double almacenados, sin aplicar tolerancias geométricas.
 */
internal object Bim3SelfIntersectionValidator {
    private val geometryFactory = GeometryFactory()

    internal data class Triangle(
        val faceIndex: Int,
        val a: Bim3Point3,
        val b: Bim3Point3,
        val c: Bim3Point3,
        val vertexIds: List<Bim3VertexId> = emptyList(),
        val edgeIds: List<Bim3EdgeId?> = emptyList()
    ) {
        val points: List<Bim3Point3> get() = listOf(a, b, c)
    }

    private data class V3(val x: BigDecimal, val y: BigDecimal, val z: BigDecimal) {
        operator fun minus(other: V3) = V3(x - other.x, y - other.y, z - other.z)
        fun cross(other: V3) = V3(
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x
        )
        fun dot(other: V3): BigDecimal = x * other.x + y * other.y + z * other.z
        fun isZero(): Boolean = x.signum() == 0 && y.signum() == 0 && z.signum() == 0
    }

    private data class Projected(val x: Double, val y: Double)
    private data class V2(val x: BigDecimal, val y: BigDecimal) {
        operator fun minus(other: V2) = V2(x - other.x, y - other.y)
        fun dot(other: V2): BigDecimal = x * other.x + y * other.y
        fun cross(other: V2): BigDecimal = x * other.y - y * other.x
    }
    private data class Segment2(val start: V2, val end: V2)

    private fun v(point: Bim3Point3) = V3(
        BigDecimal.valueOf(point.xMm),
        BigDecimal.valueOf(point.yMm),
        BigDecimal.valueOf(point.zMm)
    )

    private fun project(point: Bim3Point3, dropAxis: Int): Projected = when (dropAxis) {
        0 -> Projected(canonical(point.yMm), canonical(point.zMm))
        1 -> Projected(canonical(point.xMm), canonical(point.zMm))
        else -> Projected(canonical(point.xMm), canonical(point.yMm))
    }

    private fun canonical(value: Double): Double = if (value == 0.0) 0.0 else value

    private fun normal(points: List<Bim3Point3>): V3 {
        val a = v(points[0])
        for (i in 1 until points.lastIndex) {
            for (j in i + 1 until points.size) {
                val candidate = (v(points[i]) - a).cross(v(points[j]) - a)
                if (!candidate.isZero()) return candidate
            }
        }
        throw IllegalArgumentException("Cara degenerada: no define un plano.")
    }

    private fun triangulateFace(
        face: Bim3SolidFace,
        faceIndex: Int,
        vertexIdsByPoint: Map<Bim3Point3, Bim3VertexId>? = null,
        edgeIdsByVertexPair: Map<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>? = null
    ): List<Triangle> {
        val loops = listOf(face.outerLoop) + face.innerLoops
        require(face.outerLoop.size >= 3 && face.innerLoops.all { it.size >= 3 }) {
            "Cara sin contorno válido."
        }
        val allPoints = loops.flatten()
        val n = normal(face.outerLoop)
        val origin = v(face.outerLoop.first())
        require(allPoints.all { n.dot(v(it) - origin).signum() == 0 }) {
            "Los vértices de una cara no son coplanares."
        }
        val dropAxis = listOf(n.x.abs(), n.y.abs(), n.z.abs())
            .withIndex().maxBy { it.value }.index

        val pointByProjection = HashMap<Projected, Bim3Point3>()
        for (point in allPoints) {
            val key = project(point, dropAxis)
            val previous = pointByProjection.put(key, point)
            require(previous == null || previous == point) {
                "La proyección de una cara no es inyectiva."
            }
        }

        fun ring(points: List<Bim3Point3>) = geometryFactory.createLinearRing(
            (points.map { point ->
                val p = project(point, dropAxis)
                Coordinate(p.x, p.y)
            } + points.first().let { point ->
                val p = project(point, dropAxis)
                Coordinate(p.x, p.y)
            }).toTypedArray()
        )

        val polygon = geometryFactory.createPolygon(
            ring(face.outerLoop),
            face.innerLoops.map(::ring).toTypedArray()
        )
        require(polygon.isValid && !polygon.isEmpty) { "Cara poligonal inválida." }

        val triangulated = ConstrainedDelaunayTriangulator.triangulate(polygon)
        val result = ArrayList<Triangle>()
        for (index in 0 until triangulated.numGeometries) {
            val trianglePolygon = triangulated.getGeometryN(index)
            require(trianglePolygon.geometryType == "Polygon") {
                "La triangulación produjo una geometría no poligonal."
            }
            val coordinates = trianglePolygon.coordinates
            require(coordinates.size == 4) { "La triangulación no produjo un triángulo." }
            val points = coordinates.take(3).map { coordinate ->
                pointByProjection[Projected(canonical(coordinate.x), canonical(coordinate.y))]
                    ?: throw IllegalArgumentException("La triangulación introdujo un vértice no declarado.")
            }
            require(points.distinct().size == 3) { "La triangulación produjo un triángulo degenerado." }
            val vertexIds = vertexIdsByPoint?.let { identities ->
                points.map { point ->
                    identities[point] ?: throw IllegalArgumentException(
                        "La triangulación perdió la identidad topológica de un vértice."
                    )
                }
            }.orEmpty()
            fun pair(first: Bim3VertexId, second: Bim3VertexId) =
                if (first.value <= second.value) first to second else second to first
            val edgeIds = if (vertexIdsByPoint != null && edgeIdsByVertexPair != null) {
                vertexIds.indices.map { index ->
                    edgeIdsByVertexPair[pair(vertexIds[index], vertexIds[(index + 1) % 3])]
                }
            } else emptyList()
            result += Triangle(faceIndex, points[0], points[1], points[2], vertexIds, edgeIds)
        }
        require(result.isNotEmpty()) { "La triangulación de una cara quedó vacía." }
        return result
    }

    internal fun triangulateFaceForTest(face: Bim3SolidFace): List<Triangle> =
        triangulateFace(face, 0)

    /** Fixture geométrico legado para pruebas de predicados; no se usa en producción. */
    fun hasSelfIntersections(faces: List<Bim3SolidFace>): Boolean =
        hasSelfIntersectionsInternal(faces, null, null)

    /** Valida contactos usando exclusivamente IDs topológicos compartidos. */
    fun hasSelfIntersections(
        faces: List<Bim3SolidFace>,
        vertexIdsByFace: List<Map<Bim3Point3, Bim3VertexId>>,
        edgeIdsByFace: List<Map<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>>
    ): Boolean {
        require(vertexIdsByFace.size == faces.size && edgeIdsByFace.size == faces.size)
        return hasSelfIntersectionsInternal(faces, vertexIdsByFace, edgeIdsByFace)
    }

    private fun hasSelfIntersectionsInternal(
        faces: List<Bim3SolidFace>,
        vertexIdsByFace: List<Map<Bim3Point3, Bim3VertexId>>?,
        edgeIdsByFace: List<Map<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>>?
    ): Boolean {
        val triangles = faces.flatMapIndexed { index, face ->
            triangulateFace(
                face, index, vertexIdsByFace?.get(index), edgeIdsByFace?.get(index)
            )
        }
        for (i in triangles.indices) {
            for (j in i + 1 until triangles.size) {
                val first = triangles[i]
                val second = triangles[j]
                if (first.faceIndex == second.faceIndex) continue
                if (!boundsOverlap(first, second)) continue
                if (intersectsBeyondSharedFeature(first, second, vertexIdsByFace != null)) return true
            }
        }
        return false
    }

    private fun boundsOverlap(a: Triangle, b: Triangle): Boolean {
        fun overlaps(axis: (Bim3Point3) -> Double): Boolean {
            val av = a.points.map(axis)
            val bv = b.points.map(axis)
            return av.maxOrNull()!! >= bv.minOrNull()!! &&
                bv.maxOrNull()!! >= av.minOrNull()!!
        }
        return overlaps { it.xMm } && overlaps { it.yMm } && overlaps { it.zMm }
    }

    private fun intersectsBeyondSharedFeature(
        a: Triangle,
        b: Triangle,
        useTopologicalIdentity: Boolean
    ): Boolean {
        val av = a.points.map(::v)
        val bv = b.points.map(::v)
        val edgesA = listOf(av[1] - av[0], av[2] - av[1], av[0] - av[2])
        val edgesB = listOf(bv[1] - bv[0], bv[2] - bv[1], bv[0] - bv[2])
        val normalA = edgesA[0].cross(av[2] - av[0])
        val normalB = edgesB[0].cross(bv[2] - bv[0])
        require(!normalA.isZero() && !normalB.isZero()) { "Triángulo degenerado." }

        val axes = ArrayList<V3>()
        axes += normalA
        axes += normalB
        for (edgeA in edgesA) for (edgeB in edgesB) axes += edgeA.cross(edgeB)
        for (axis in axes) {
            if (axis.isZero()) continue
            val pa = av.map { it.dot(axis) }
            val pb = bv.map { it.dot(axis) }
            if (pa.maxOrNull()!! < pb.minOrNull()!! ||
                pb.maxOrNull()!! < pa.minOrNull()!!) return false
        }

        val sharedVertexIds = if (useTopologicalIdentity) {
            a.vertexIds.intersect(b.vertexIds.toSet())
        } else emptySet()
        val shared = if (useTopologicalIdentity) {
            a.points.filterIndexed { index, _ -> a.vertexIds[index] in sharedVertexIds }.toSet()
        } else {
            a.points.intersect(b.points.toSet())
        }
        val sharedEdgeIds = if (useTopologicalIdentity) {
            a.edgeIds.filterNotNull().intersect(b.edgeIds.filterNotNull().toSet())
        } else emptySet()
        val planesParallel = normalA.cross(normalB).isZero()
        val coplanar = planesParallel && normalA.dot(bv[0] - av[0]).signum() == 0
        if (coplanar) {
            return coplanarIntersectionExceedsSharedFeature(
                a, b, shared, normalA,
                if (useTopologicalIdentity) sharedEdgeIds.isNotEmpty() else shared.size == 2
            )
        }

        return when (shared.size) {
            0 -> true
            1 -> {
                val direction = normalA.cross(normalB)
                val vertex = v(shared.single())
                val firstHasPositive = rayInsideTriangle(vertex, av, direction)
                val secondHasPositive = rayInsideTriangle(vertex, bv, direction)
                val firstHasNegative = rayInsideTriangle(vertex, av, negate(direction))
                val secondHasNegative = rayInsideTriangle(vertex, bv, negate(direction))
                (firstHasPositive && secondHasPositive) ||
                    (firstHasNegative && secondHasNegative)
            }
            2 -> if (useTopologicalIdentity) sharedEdgeIds.isEmpty() else false
            else -> true
        }
    }

    private fun negate(value: V3) = V3(-value.x, -value.y, -value.z)

    private fun rayInsideTriangle(vertex: V3, triangle: List<V3>, direction: V3): Boolean {
        val others = triangle.filter { it != vertex }
        if (others.size != 2) return false
        val first = others[0] - vertex
        val second = others[1] - vertex
        val n = first.cross(second)
        return first.cross(direction).dot(n).signum() >= 0 &&
            direction.cross(second).dot(n).signum() >= 0
    }

    private fun coplanarIntersectionExceedsSharedFeature(
        a: Triangle,
        b: Triangle,
        shared: Set<Bim3Point3>,
        normal: V3,
        hasSharedTopologicalEdge: Boolean
    ): Boolean {
        val dropAxis = listOf(normal.x.abs(), normal.y.abs(), normal.z.abs())
            .withIndex().maxBy { it.value }.index
        fun point(point: Bim3Point3): V2 {
            val projected = project(point, dropAxis)
            return V2(BigDecimal.valueOf(projected.x), BigDecimal.valueOf(projected.y))
        }
        val first = a.points.map(::point)
        val second = b.points.map(::point)
        if (hasPositiveAreaOverlap(first, second)) return true

        val sharedProjected = shared.map(::point)
        val firstEdges = edges(first)
        val secondEdges = edges(second)
        return when (sharedProjected.size) {
            0 -> firstEdges.any { left ->
                secondEdges.any { right -> segmentsIntersect(left, right) }
            }
            1 -> firstEdges.any { left ->
                secondEdges.any { right ->
                    segmentsIntersect(left, right) &&
                        !intersectionIsOnlySharedVertex(left, right, sharedProjected.single())
                }
            }
            2 -> !hasSharedTopologicalEdge
            else -> true
        }
    }

    /**
     * SAT exacto para triángulos coplanares: solo devuelve true si la
     * intersección tiene área estrictamente positiva. El contacto por borde
     * o punto queda para la clasificación topológica posterior.
     */
    private fun hasPositiveAreaOverlap(first: List<V2>, second: List<V2>): Boolean {
        for (triangle in listOf(first, second)) {
            for (edgeIndex in triangle.indices) {
                val start = triangle[edgeIndex]
                val end = triangle[(edgeIndex + 1) % triangle.size]
                val edge = end - start
                val axis = V2(-edge.y, edge.x)
                val firstProjection = first.map { it.dot(axis) }
                val secondProjection = second.map { it.dot(axis) }
                val firstMin = firstProjection.minOrNull()!!
                val firstMax = firstProjection.maxOrNull()!!
                val secondMin = secondProjection.minOrNull()!!
                val secondMax = secondProjection.maxOrNull()!!
                if (firstMax <= secondMin || secondMax <= firstMin) return false
            }
        }
        return true
    }

    private fun edges(points: List<V2>): List<Segment2> =
        points.indices.map { index ->
            Segment2(points[index], points[(index + 1) % points.size])
        }

    private fun orient(a: V2, b: V2, c: V2): BigDecimal =
        (b - a).cross(c - a)

    private fun onSegment(point: V2, segment: Segment2): Boolean {
        if (orient(segment.start, segment.end, point).signum() != 0) return false
        return point.x >= segment.start.x.min(segment.end.x) &&
            point.x <= segment.start.x.max(segment.end.x) &&
            point.y >= segment.start.y.min(segment.end.y) &&
            point.y <= segment.start.y.max(segment.end.y)
    }

    private fun segmentsIntersect(first: Segment2, second: Segment2): Boolean {
        val o1 = orient(first.start, first.end, second.start).signum()
        val o2 = orient(first.start, first.end, second.end).signum()
        val o3 = orient(second.start, second.end, first.start).signum()
        val o4 = orient(second.start, second.end, first.end).signum()
        if (o1 * o2 < 0 && o3 * o4 < 0) return true
        return (o1 == 0 && onSegment(second.start, first)) ||
            (o2 == 0 && onSegment(second.end, first)) ||
            (o3 == 0 && onSegment(first.start, second)) ||
            (o4 == 0 && onSegment(first.end, second))
    }

    private fun intersectionIsOnlySharedVertex(
        first: Segment2,
        second: Segment2,
        shared: V2
    ): Boolean {
        if (first.start != shared && first.end != shared) return false
        if (second.start != shared && second.end != shared) return false
        val firstOther = if (first.start == shared) first.end else first.start
        val secondOther = if (second.start == shared) second.end else second.start
        val firstDirection = firstOther - shared
        val secondDirection = secondOther - shared
        if (firstDirection.cross(secondDirection).signum() != 0) return true
        // Colineales: rayos opuestos solo se tocan en el vértice; el mismo
        // semieje comparte un tramo positivo y constituye solape indebido.
        return firstDirection.dot(secondDirection).signum() <= 0
    }
}
