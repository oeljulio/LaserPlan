package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.Bim3ExactGeometry.V2
import com.personal.laserplan.geometry.bim.Bim3ExactGeometry.V3

/**
 * Triangulación de caras y detección conservadora de intersecciones entre
 * triángulos de caras distintas. No cambia coordenadas ni aplica tolerancias.
 *
 * Todos los predicados usan las posiciones exactas de los vértices; las
 * coordenadas Double solo sirven de filtro espacial, cuyo redondeo monótono no
 * descarta solapes reales.
 */
internal object Bim3SelfIntersectionValidator {
    internal data class Triangle(
        val faceIndex: Int,
        val a: Bim3Point3,
        val b: Bim3Point3,
        val c: Bim3Point3,
        val vertexIds: List<Bim3VertexId>,
        val edgeIds: List<Bim3EdgeId?>
    ) {
        val points: List<Bim3Point3> get() = listOf(a, b, c)
    }

    private fun normal(points: List<V3>): V3 {
        val a = points[0]
        for (i in 1 until points.lastIndex) {
            for (j in i + 1 until points.size) {
                val candidate = (points[i] - a).cross(points[j] - a)
                if (!candidate.isZero()) return candidate
            }
        }
        throw IllegalArgumentException("Cara degenerada: no define un plano.")
    }

    private fun dominantAxis(normal: V3): Int = listOf(normal.x.abs(), normal.y.abs(), normal.z.abs())
        .withIndex().maxBy { it.value }.index

    private fun project(point: V3, dropAxis: Int): V2 = when (dropAxis) {
        0 -> V2(point.y, point.z)
        1 -> V2(point.x, point.z)
        else -> V2(point.x, point.y)
    }

    /** Vértice de un bucle: su identidad y su posición, nunca una deducida de la otra. */
    private data class Corner(val id: Bim3VertexId, val point: Bim3Point3)

    /**
     * Triangula una cara registrada. Devuelve null si la propia cara contiene un
     * contacto sin identidad compartida: un ID repetido, dos IDs en la misma
     * posición o un vértice apoyado en una arista a la que no pertenece.
     */
    private fun triangulateFace(
        registry: Bim3TopologyRegistry,
        face: Bim3TopologicalFace,
        faceIndex: Int
    ): List<Triangle>? {
        val edgeByPair = HashMap<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>()
        fun pair(first: Bim3VertexId, second: Bim3VertexId) =
            if (first.value <= second.value) first to second else second to first
        val cornerLoops = face.loops.map { loop ->
            loop.uses.map { use ->
                val edge = requireNotNull(registry.edge(use.edgeId)) { "Cara con arista no registrada." }
                edgeByPair[pair(edge.startVertexId, edge.endVertexId)] = edge.id
                val id = if (use.forward) edge.startVertexId else edge.endVertexId
                Corner(id, requireNotNull(registry.vertex(id)) { "Vértice no registrado." }.point)
            }
        }
        val corners = cornerLoops.flatten()
        if (corners.map { it.id }.distinct().size != corners.size) return null
        val scaled = Bim3ExactGeometry.scaled(corners.map { it.point })
        val n = normal(scaled.take(cornerLoops.first().size))
        require(scaled.all { n.dot(it - scaled.first()).signum() == 0 }) {
            "Los vértices de una cara no son coplanares."
        }
        val dropAxis = dominantAxis(n)
        val projected = scaled.map { project(it, dropAxis) }
        if (projected.distinct().size != projected.size) return null

        var offset = 0
        val loops = cornerLoops.map { loop ->
            (offset until offset + loop.size).toList().also { offset += loop.size }
        }
        for (loop in loops) {
            for (index in loop.indices) {
                val start = loop[index]
                val end = loop[(index + 1) % loop.size]
                if (projected.indices.any {
                        it != start && it != end &&
                            Bim3ExactGeometry.onSegment(projected[it], projected[start], projected[end])
                    }
                ) return null
            }
        }

        val result = ArrayList<Triangle>()
        for (indices in Bim3ExactGeometry.triangulate(projected, loops)) {
            val triangle = indices.map { corners[it] }
            require(triangle.map { it.id }.distinct().size == 3) {
                "La triangulación produjo un triángulo degenerado."
            }
            val edgeIds = (0 until 3).map { corner ->
                edgeByPair[pair(triangle[corner].id, triangle[(corner + 1) % 3].id)]
            }
            result += Triangle(
                faceIndex, triangle[0].point, triangle[1].point, triangle[2].point,
                triangle.map { it.id }, edgeIds
            )
        }
        require(result.isNotEmpty()) { "La triangulación de una cara quedó vacía." }
        return result
    }

    internal fun triangulateFaceForTest(
        registry: Bim3TopologyRegistry,
        face: Bim3TopologicalFace
    ): List<Triangle> = requireNotNull(triangulateFace(registry, face, 0))

    /**
     * Devuelve true si la superficie se toca o se cruza fuera de las características
     * que comparte por ID. La conectividad se lee solo del registro; las coordenadas
     * alimentan únicamente los predicados geométricos.
     */
    fun hasSelfIntersections(registry: Bim3TopologyRegistry): Boolean {
        if (registry.hasUnsharedCoincidentVertices()) return true
        val triangles = ArrayList<Triangle>()
        registry.faces().forEachIndexed { index, face ->
            triangles += triangulateFace(registry, face, index) ?: return true
        }
        return anyPairOverlapping(triangles)
    }

    /** Barrido por cajas: el redondeo a Double es monótono y no descarta contactos reales. */
    private class Bounds(val triangle: Triangle) {
        val minX = minOf(triangle.a.xMm, triangle.b.xMm, triangle.c.xMm)
        val maxX = maxOf(triangle.a.xMm, triangle.b.xMm, triangle.c.xMm)
        val minY = minOf(triangle.a.yMm, triangle.b.yMm, triangle.c.yMm)
        val maxY = maxOf(triangle.a.yMm, triangle.b.yMm, triangle.c.yMm)
        val minZ = minOf(triangle.a.zMm, triangle.b.zMm, triangle.c.zMm)
        val maxZ = maxOf(triangle.a.zMm, triangle.b.zMm, triangle.c.zMm)
    }

    private fun anyPairOverlapping(triangles: List<Triangle>): Boolean {
        val bounds = triangles.map(::Bounds).sortedBy { it.minX }
        for (i in bounds.indices) {
            val first = bounds[i]
            for (j in i + 1 until bounds.size) {
                val second = bounds[j]
                if (second.minX > first.maxX) break
                if (second.triangle.faceIndex == first.triangle.faceIndex) continue
                if (first.minY > second.maxY || second.minY > first.maxY ||
                    first.minZ > second.maxZ || second.minZ > first.maxZ
                ) continue
                if (intersectsBeyondSharedFeature(first.triangle, second.triangle)) return true
            }
        }
        return false
    }

    private fun intersectsBeyondSharedFeature(a: Triangle, b: Triangle): Boolean {
        val scaled = Bim3ExactGeometry.scaled(a.points + b.points)
        val av = scaled.take(3)
        val bv = scaled.drop(3)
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

        val sharedVertexIds = a.vertexIds.intersect(b.vertexIds.toSet())
        val shared = av.filterIndexed { index, _ -> a.vertexIds[index] in sharedVertexIds }.toSet()
        val sharedEdgeIds = a.edgeIds.filterNotNull().intersect(b.edgeIds.filterNotNull().toSet())
        val planesParallel = normalA.cross(normalB).isZero()
        val coplanar = planesParallel && normalA.dot(bv[0] - av[0]).signum() == 0
        if (coplanar) {
            return coplanarIntersectionExceedsSharedFeature(
                av, bv, shared, normalA, sharedEdgeIds.isNotEmpty()
            )
        }

        return when (shared.size) {
            0 -> true
            1 -> {
                val direction = normalA.cross(normalB)
                val vertex = shared.single()
                val firstHasPositive = rayInsideTriangle(vertex, av, direction)
                val secondHasPositive = rayInsideTriangle(vertex, bv, direction)
                val firstHasNegative = rayInsideTriangle(vertex, av, -direction)
                val secondHasNegative = rayInsideTriangle(vertex, bv, -direction)
                (firstHasPositive && secondHasPositive) ||
                    (firstHasNegative && secondHasNegative)
            }
            2 -> sharedEdgeIds.isEmpty()
            else -> true
        }
    }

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
        a: List<V3>,
        b: List<V3>,
        shared: Set<V3>,
        normal: V3,
        hasSharedTopologicalEdge: Boolean
    ): Boolean {
        val dropAxis = dominantAxis(normal)
        val first = a.map { project(it, dropAxis) }
        val second = b.map { project(it, dropAxis) }
        if (Bim3ExactGeometry.hasPositiveAreaOverlap(first, second)) return true

        val sharedProjected = shared.map { project(it, dropAxis) }
        fun edges(points: List<V2>) = points.indices.map { points[it] to points[(it + 1) % points.size] }
        fun intersect(left: Pair<V2, V2>, right: Pair<V2, V2>) =
            Bim3ExactGeometry.segmentsIntersect(left.first, left.second, right.first, right.second)
        val firstEdges = edges(first)
        val secondEdges = edges(second)
        return when (sharedProjected.size) {
            0 -> firstEdges.any { left -> secondEdges.any { intersect(left, it) } }
            1 -> firstEdges.any { left ->
                secondEdges.any { right ->
                    intersect(left, right) &&
                        !intersectionIsOnlySharedVertex(left, right, sharedProjected.single())
                }
            }
            2 -> !hasSharedTopologicalEdge
            else -> true
        }
    }

    private fun intersectionIsOnlySharedVertex(
        first: Pair<V2, V2>,
        second: Pair<V2, V2>,
        shared: V2
    ): Boolean {
        if (first.first != shared && first.second != shared) return false
        if (second.first != shared && second.second != shared) return false
        val firstOther = if (first.first == shared) first.second else first.first
        val secondOther = if (second.first == shared) second.second else second.first
        val firstDirection = firstOther - shared
        val secondDirection = secondOther - shared
        if (firstDirection.cross(secondDirection).signum() != 0) return true
        // Colineales: rayos opuestos solo se tocan en el vértice; el mismo
        // semieje comparte un tramo positivo y constituye solape indebido.
        return firstDirection.dot(secondDirection).signum() <= 0
    }
}
