package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** Superficie y aristas de una pieza, con los huecos ya quitados. */
data class BimObjectSolid(
    /** Triángulos de tres en tres, en antihorario vistos desde fuera. */
    val triangles: List<BimPoint3>,
    /** Aristas, de dos en dos. */
    val edges: List<BimPoint3>,
    val finish: BimPartFinish,
    val part: String,
    /** Posición de la pieza en la definición. */
    val index: Int
)

/**
 * Volúmenes de las piezas en las coordenadas del objeto. Los huecos se restan con cortes
 * por planos entre volúmenes convexos: es exacto y no necesita bibliotecas.
 */
internal object BimPartVolumes {
    private const val EPS = 0.01
    private const val SIDES = 32
    private const val CURVE_STEPS = 8

    class Vec(val x: Double, val y: Double, val z: Double) {
        operator fun minus(o: Vec) = Vec(x - o.x, y - o.y, z - o.z)
        operator fun plus(o: Vec) = Vec(x + o.x, y + o.y, z + o.z)
        operator fun times(k: Double) = Vec(x * k, y * k, z * k)
        fun dot(o: Vec) = x * o.x + y * o.y + z * o.z
        fun cross(o: Vec) = Vec(y * o.z - z * o.y, z * o.x - x * o.z, x * o.y - y * o.x)
        fun length() = sqrt(dot(this))
        fun unit() = length().let { if (it < 1e-12) this else this * (1.0 / it) }
    }

    /** Semiespacio; dentro es `normal · p ≤ offset`. */
    class Plane(val normal: Vec, val offset: Double, val internal: Boolean = false) {
        fun distance(p: Vec) = normal.dot(p) - offset
    }

    class Face(val points: List<Vec>, val normal: Vec)

    /** Una pieza: su piel, sus aristas vivas y los trozos convexos que la llenan. */
    class Volume(val faces: List<Face>, val edges: List<Pair<Vec, Vec>>, val cells: List<List<Plane>>)

    /** Contorno de un dibujo libre ya con sus curvas, dentro del cuadrado de lado 1. */
    fun curve(points: List<BimProfilePoint>): List<Pair<Double, Double>> {
        val result = ArrayList<Pair<Double, Double>>()
        val n = points.size
        for (i in 0 until n) {
            val a = points[i]
            val b = points[(i + 1) % n]
            result += a.u to a.v
            if (!a.smooth && !b.smooth) continue
            val before = points[(i + n - 1) % n]
            val after = points[(i + 2) % n]
            // En un punto curvo la línea sigue la dirección de sus dos vecinos.
            val au = if (a.smooth) (b.u - before.u) / 2.0 else b.u - a.u
            val av = if (a.smooth) (b.v - before.v) / 2.0 else b.v - a.v
            val bu = if (b.smooth) (after.u - a.u) / 2.0 else b.u - a.u
            val bv = if (b.smooth) (after.v - a.v) / 2.0 else b.v - a.v
            for (step in 1 until CURVE_STEPS) {
                val t = step.toDouble() / CURVE_STEPS
                val t2 = t * t
                val t3 = t2 * t
                val h1 = 2 * t3 - 3 * t2 + 1
                val h2 = t3 - 2 * t2 + t
                val h3 = -2 * t3 + 3 * t2
                val h4 = t3 - t2
                result += (h1 * a.u + h2 * au + h3 * b.u + h4 * bu) to (h1 * a.v + h2 * av + h3 * b.v + h4 * bv)
            }
        }
        return result
    }

    /** [part] ya sin fórmulas, dentro de un objeto de esas medidas. */
    fun volume(part: BimObjectPart, widthMm: Double, depthMm: Double, heightMm: Double): Volume {
        val (x0, x1) = part.x.range(widthMm)
        val (y0, y1) = part.y.range(depthMm)
        val (z0, z1) = part.z.range(heightMm)
        val axis = part.shape.axis
        // Las dos direcciones del contorno y la de extrusión.
        val (p0, p1) = if (axis == 0) y0 to y1 else x0 to x1
        val (q0, q1) = if (axis == 2) y0 to y1 else z0 to z1
        val (t0, t1) = when (axis) {
            0 -> x0 to x1
            1 -> y0 to y1
            else -> z0 to z1
        }
        fun point(p: Double, q: Double, t: Double) = when (axis) {
            0 -> Vec(t, p, q)
            1 -> Vec(p, t, q)
            else -> Vec(p, q, t)
        }
        var ring: List<Pair<Double, Double>> = when {
            part.shape.round -> (0 until SIDES).map {
                val angle = it * 2.0 * Math.PI / SIDES
                (p0 + p1) / 2.0 + cos(angle) * (p1 - p0) / 2.0 to (q0 + q1) / 2.0 + sin(angle) * (q1 - q0) / 2.0
            }
            part.shape.free -> curve(part.profile).map { (u, v) -> p0 + u * (p1 - p0) to q0 + v * (q1 - q0) }
            else -> listOf(p0 to q0, p1 to q0, p1 to q1, p0 to q1)
        }
        fun area(r: List<Pair<Double, Double>>) = r.indices.sumOf {
            val a = r[it]
            val b = r[(it + 1) % r.size]
            a.first * b.second - b.first * a.second
        } / 2.0
        if (area(ring) < 0) ring = ring.asReversed()
        val n = ring.size
        fun turn(i: Int): Double {
            val a = ring[(i + n - 1) % n]
            val b = ring[i]
            val c = ring[(i + 1) % n]
            val ux = b.first - a.first
            val uy = b.second - a.second
            val vx = c.first - b.first
            val vy = c.second - b.second
            return Math.atan2(ux * vy - uy * vx, ux * vx + uy * vy)
        }
        val convex = (0 until n).all { turn(it) >= -1e-9 }
        val along = point(0.0, 0.0, 1.0)
        fun outward(a: Pair<Double, Double>, b: Pair<Double, Double>) =
            point(b.second - a.second, a.first - b.first, 0.0).unit()
        fun face(points: List<Vec>, normal: Vec): Face {
            val made = (points[1] - points[0]).cross(points[2] - points[0])
            return Face(if (made.dot(normal) < 0) points.asReversed() else points, normal)
        }
        val triangles: List<List<Pair<Double, Double>>> =
            if (convex) listOf(ring) else BimRoomGeometry.triangles(
                ring.map { BimPoint2(it.first, it.second) }, emptyList()
            ).map { (a, b, c) ->
                val t = listOf(a.xMm to a.yMm, b.xMm to b.yMm, c.xMm to c.yMm)
                if (area(t) < 0) t.asReversed() else t
            }
        val faces = ArrayList<Face>()
        triangles.forEach { t ->
            faces += face(t.map { point(it.first, it.second, t1) }, along)
            faces += face(t.map { point(it.first, it.second, t0) }, along * -1.0)
        }
        val edges = ArrayList<Pair<Vec, Vec>>()
        for (i in 0 until n) {
            val a = ring[i]
            val b = ring[(i + 1) % n]
            faces += face(
                listOf(
                    point(a.first, a.second, t0), point(b.first, b.second, t0),
                    point(b.first, b.second, t1), point(a.first, a.second, t1)
                ), outward(a, b)
            )
            edges += point(a.first, a.second, t0) to point(b.first, b.second, t0)
            edges += point(a.first, a.second, t1) to point(b.first, b.second, t1)
            // Las facetas de una curva no se rayan.
            if (abs(turn(i)) > Math.toRadians(25.0)) edges += point(a.first, a.second, t0) to point(a.first, a.second, t1)
        }
        val cells = triangles.map { t ->
            val sides = t.indices.map { i ->
                val a = t[i]
                val b = t[(i + 1) % t.size]
                val normal = outward(a, b)
                val onRing = convex || (0 until n).any { k ->
                    ring[k] == a && ring[(k + 1) % n] == b
                }
                Plane(normal, normal.dot(point(a.first, a.second, t0)), !onRing)
            }
            sides + Plane(along, along.dot(point(0.0, 0.0, t1))) +
                Plane(along * -1.0, (along * -1.0).dot(point(0.0, 0.0, t0)))
        }
        return Volume(faces, edges, cells)
    }

    /** Deja la parte con distancia no positiva; lo que está a menos de [EPS] cuenta como encima del plano. */
    private fun clip(points: List<Vec>, distance: (Vec) -> Double): List<Vec> {
        val result = ArrayList<Vec>()
        fun measured(p: Vec) = distance(p).let { if (abs(it) <= EPS) 0.0 else it }
        for (i in points.indices) {
            val a = points[i]
            val b = points[(i + 1) % points.size]
            val da = measured(a)
            val db = measured(b)
            if (da <= 0.0) result += a
            if ((da < 0.0 && db > 0.0) || (da > 0.0 && db < 0.0)) result += a + (b - a) * (da / (da - db))
        }
        return result
    }

    private fun solid(points: List<Vec>): Boolean {
        if (points.size < 3) return false
        var total = Vec(0.0, 0.0, 0.0)
        for (i in 1 until points.size - 1) total += (points[i] - points[0]).cross(points[i + 1] - points[0])
        return total.length() > 1.0
    }

    /** Lo que queda de [face] fuera del volumen convexo [cell]. */
    private fun outside(face: Face, cell: List<Plane>): List<Face> {
        val result = ArrayList<Face>()
        var rest = face.points
        for (plane in cell) {
            val flat = rest.all { abs(plane.distance(it)) <= EPS }
            // Plana sobre el hueco: si mira como él, se quita; si mira al revés, solo se toca.
            if (flat && face.normal.dot(plane.normal) < 0) {
                result += Face(rest, face.normal)
                return result
            }
            if (!flat) {
                val out = clip(rest) { -plane.distance(it) }
                if (solid(out)) result += Face(out, face.normal)
                rest = clip(rest) { plane.distance(it) }
                if (!solid(rest)) break
            }
        }
        return result
    }

    /** La parte de [face] dentro de [cell] sin contar la piel de la pieza. */
    private fun inside(face: Face, cell: List<Plane>): Face? {
        var rest = face.points
        for (plane in cell) {
            if (rest.all { abs(plane.distance(it)) <= EPS }) {
                // Entre dos trozos de la misma pieza se cuenta una sola vez.
                if (!plane.internal || face.normal.dot(plane.normal) < 0) return null
                continue
            }
            rest = clip(rest) { plane.distance(it) }
            if (!solid(rest)) return null
        }
        return Face(rest, face.normal)
    }

    /** Tramos de un segmento que quedan fuera de [cell]. */
    private fun outside(edge: Pair<Vec, Vec>, cell: List<Plane>): List<Pair<Vec, Vec>> {
        val (from, to) = within(edge, cell, EPS) ?: return listOf(edge)
        val (a, b) = edge
        val result = ArrayList<Pair<Vec, Vec>>(2)
        if (from > 1e-6) result += a to a + (b - a) * from
        if (to < 1.0 - 1e-6) result += a + (b - a) * to to b
        return result
    }

    /** Parámetros entre los que el segmento va dentro de [cell] ensanchado [grow]. */
    private fun within(edge: Pair<Vec, Vec>, cell: List<Plane>, grow: Double): Pair<Double, Double>? {
        var from = 0.0
        var to = 1.0
        for (plane in cell) {
            val da = plane.distance(edge.first) - grow
            val db = plane.distance(edge.second) - grow
            if (da > 0 && db > 0) return null
            if (da > 0) from = maxOf(from, da / (da - db))
            if (db > 0) to = minOf(to, da / (da - db))
        }
        return if (to - from <= 1e-6) null else from to to
    }

    /** Resta [holes] de [body]. Las paredes de cada hueco toman el acabado de la pieza. */
    fun cut(body: Volume, holes: List<Volume>): Pair<List<Face>, List<Pair<Vec, Vec>>> {
        if (holes.isEmpty()) return body.faces to body.edges
        var faces = body.faces
        var edges = body.edges
        holes.forEach { hole ->
            hole.cells.forEach { cell ->
                faces = faces.flatMap { outside(it, cell) }
                edges = edges.flatMap { outside(it, cell) }
            }
        }
        val allFaces = ArrayList(faces)
        val allEdges = ArrayList(edges)
        holes.forEachIndexed { number, hole ->
            val others = holes.filterIndexed { i, _ -> i != number }.flatMap { it.cells }
            val walls = ArrayList<Face>()
            val lines = ArrayList<Pair<Vec, Vec>>()
            body.cells.forEach { cell ->
                hole.faces.forEach { face ->
                    inside(face, cell)?.let { piece ->
                        walls += Face(piece.points.asReversed(), piece.normal * -1.0)
                        // Donde la pared del hueco sale a la piel de la pieza hay arista.
                        for (i in piece.points.indices) {
                            val a = piece.points[i]
                            val b = piece.points[(i + 1) % piece.points.size]
                            if (cell.any { !it.internal && abs(it.distance(a)) <= 2 * EPS && abs(it.distance(b)) <= 2 * EPS }) {
                                lines += a to b
                            }
                        }
                    }
                }
                hole.edges.forEach { edge ->
                    within(edge, cell, -2 * EPS)?.let { (from, to) ->
                        val (a, b) = edge
                        lines += a + (b - a) * from to a + (b - a) * to
                    }
                }
            }
            allFaces += others.fold(walls as List<Face>) { list, cell -> list.flatMap { outside(it, cell) } }
            allEdges += others.fold(lines as List<Pair<Vec, Vec>>) { list, cell -> list.flatMap { outside(it, cell) } }
        }
        return allFaces to allEdges
    }
}
