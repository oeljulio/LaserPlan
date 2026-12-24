package com.personal.laserplan.geometry.bim

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.triangulate.polygon.ConstrainedDelaunayTriangulator
import java.math.BigDecimal

/**
 * Triangulación de caras y detección conservadora de intersecciones entre
 * triángulos de caras distintas. No cambia coordenadas ni aplica tolerancias.
 *
 * JTS se usa únicamente para triangular/intersectar polígonos coplanares 2D.
 * Los filtros espaciales y las relaciones 3D usan predicados decimales exactos
 * sobre los valores Double canónicos del modelo.
 */
internal object Bim3SelfIntersectionValidator {
    private val geometryFactory = GeometryFactory()

    internal data class Triangle(
        val faceIndex: Int,
        val a: Bim3Point3,
        val b: Bim3Point3,
        val c: Bim3Point3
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

    private fun triangulateFace(face: Bim3SolidFace, faceIndex: Int): List<Triangle> {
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
            result += Triangle(faceIndex, points[0], points[1], points[2])
        }
        require(result.isNotEmpty()) { "La triangulación de una cara quedó vacía." }
        return result
    }

    internal fun triangulateFaceForTest(face: Bim3SolidFace): List<Triangle> =
        triangulateFace(face, 0)

    /** Devuelve true ante cualquier intersección que exceda la característica compartida. */
    fun hasSelfIntersections(faces: List<Bim3SolidFace>): Boolean {
        val triangles = faces.flatMapIndexed { index, face -> triangulateFace(face, index) }
        for (i in triangles.indices) {
            for (j in i + 1 until triangles.size) {
                val first = triangles[i]
                val second = triangles[j]
                if (first.faceIndex == second.faceIndex) continue
                if (!boundsOverlap(first, second)) continue
                if (intersectsBeyondSharedFeature(first, second)) return true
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

    private fun intersectsBeyondSharedFeature(a: Triangle, b: Triangle): Boolean {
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

        val shared = a.points.intersect(b.points.toSet())
        val planesParallel = normalA.cross(normalB).isZero()
        val coplanar = planesParallel && normalA.dot(bv[0] - av[0]).signum() == 0
        if (coplanar) return coplanarIntersectionExceedsSharedFeature(a, b, shared, normalA)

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
            2 -> false // Dos planos distintos se cortan exactamente en la arista común.
            else -> true // Triángulos coincidentes o duplicados.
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
        normal: V3
    ): Boolean {
        val dropAxis = listOf(normal.x.abs(), normal.y.abs(), normal.z.abs())
            .withIndex().maxBy { it.value }.index
        fun polygon(triangle: Triangle) = geometryFactory.createPolygon(
            (triangle.points + triangle.a).map { point ->
                val p = project(point, dropAxis)
                Coordinate(p.x, p.y)
            }.toTypedArray()
        )
        val intersection = polygon(a).intersection(polygon(b))
        if (intersection.isEmpty) return false
        if (intersection.dimension >= 2 && intersection.area > 0.0) return true
        if (shared.isEmpty()) return true
        val sharedProjected = shared.map { project(it, dropAxis) }
        val coordinates = intersection.coordinates
        return when (shared.size) {
            1 -> coordinates.any { it.x != sharedProjected[0].x || it.y != sharedProjected[0].y } ||
                intersection.dimension != 0
            2 -> coordinates.any { !pointOnSegment(it.x, it.y, sharedProjected[0], sharedProjected[1]) }
            else -> true
        }
    }

    private fun pointOnSegment(x: Double, y: Double, a: Projected, b: Projected): Boolean {
        val px = BigDecimal.valueOf(x)
        val py = BigDecimal.valueOf(y)
        val ax = BigDecimal.valueOf(a.x)
        val ay = BigDecimal.valueOf(a.y)
        val bx = BigDecimal.valueOf(b.x)
        val by = BigDecimal.valueOf(b.y)
        val cross = (bx - ax) * (py - ay) - (by - ay) * (px - ax)
        if (cross.signum() != 0) return false
        return px >= ax.min(bx) && px <= ax.max(bx) &&
            py >= ay.min(by) && py <= ay.max(by)
    }
}
