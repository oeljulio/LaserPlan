package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Edición del contorno propio de forjados y cubiertas. Los contornos son antihorarios y sin
 * repetir el primer punto; todas las operaciones devuelven uno nuevo.
 */
object BimOutlines {
    private const val MIN_EDGE_MM = 10.0
    private const val MIN_AREA_MM2 = 10_000.0

    /** Antihorario, sin puntos repetidos ni alineados: lo que se edita son las esquinas reales. */
    fun clean(ring: List<BimPoint2>): List<BimPoint2> {
        var points = ring
        var changed = true
        while (changed && points.size > 3) {
            changed = false
            for (i in points.indices) {
                val a = points[(i + points.size - 1) % points.size]
                val b = points[i]
                val c = points[(i + 1) % points.size]
                val length = a.distanceTo(c)
                val off = if (length < 1.0) 0.0 else abs(cross(a, c, b)) / length
                if (b.distanceTo(a) < 1.0 || (off < 0.5 && between(a, c, b))) {
                    points = points.filterIndexed { index, _ -> index != i }
                    changed = true
                    break
                }
            }
        }
        return if (area(points) < 0.0) points.reversed() else points
    }

    /** Punto del modelo en los ejes de un elemento situado en [origin] y girado [degrees]. */
    fun toLocal(origin: BimPoint2, degrees: Double, p: BimPoint2): BimPoint2 {
        val a = Math.toRadians(degrees)
        val dx = p.xMm - origin.xMm
        val dy = p.yMm - origin.yMm
        return BimPoint2(clean(dx * cos(a) + dy * sin(a)), clean(-dx * sin(a) + dy * cos(a)))
    }

    /** Inversa de [toLocal]. */
    fun toModel(origin: BimPoint2, degrees: Double, p: BimPoint2): BimPoint2 {
        val a = Math.toRadians(degrees)
        return BimPoint2(
            origin.xMm + p.xMm * cos(a) - p.yMm * sin(a), origin.yMm + p.xMm * sin(a) + p.yMm * cos(a)
        )
    }

    /** Explica por qué [ring] no sirve como contorno; nulo si sirve. */
    fun problem(ring: List<BimPoint2>): String? {
        if (ring.size < 3) return "El contorno necesita al menos tres esquinas."
        if (ring.any { !it.xMm.isFinite() || !it.yMm.isFinite() }) return "El contorno tiene puntos no válidos."
        val n = ring.size
        if ((0 until n).any { ring[it].distanceTo(ring[(it + 1) % n]) < MIN_EDGE_MM }) {
            return "Hay dos esquinas demasiado juntas."
        }
        for (i in 0 until n) for (j in i + 2 until n) {
            if (i == 0 && j == n - 1) continue
            if (touch(ring[i], ring[(i + 1) % n], ring[j], ring[(j + 1) % n])) return "Los bordes no se pueden cruzar."
        }
        if (area(ring) < MIN_AREA_MM2) return "El contorno se ha quedado sin superficie."
        return null
    }

    /** Vector unitario hacia fuera del borde [edge]. */
    fun outward(ring: List<BimPoint2>, edge: Int): Pair<Double, Double> {
        val a = ring[edge]
        val b = ring[(edge + 1) % ring.size]
        val length = a.distanceTo(b)
        return (b.yMm - a.yMm) / length to -(b.xMm - a.xMm) / length
    }

    /**
     * Desplaza el borde [edge] [distanceMm] hacia fuera. Los bordes vecinos se alargan; si uno
     * continúa en línea recta, se crea un escalón (así salen balcones y retranqueos).
     */
    fun moveEdge(ring: List<BimPoint2>, edge: Int, distanceMm: Double): List<BimPoint2> {
        if (distanceMm == 0.0) return ring
        val n = ring.size
        val a = ring[edge]
        val b = ring[(edge + 1) % n]
        val normal = outward(ring, edge)
        fun shifted(p: BimPoint2) =
            BimPoint2(clean(p.xMm + normal.first * distanceMm), clean(p.yMm + normal.second * distanceMm))
        /** Nuevo extremo en [corner], cuyo vecino es [other]; dos puntos si hace falta escalón. */
        fun end(corner: BimPoint2, other: BimPoint2): List<BimPoint2> {
            val dx = corner.xMm - other.xMm
            val dy = corner.yMm - other.yMm
            val lean = dx * normal.first + dy * normal.second
            // Vecino casi en línea con el borde: se conserva la esquina y se añade el escalón.
            if (abs(lean) < 0.01 * hypot(dx, dy)) return listOf(corner, shifted(corner))
            val t = distanceMm / lean
            return listOf(BimPoint2(clean(corner.xMm + dx * t), clean(corner.yMm + dy * t)))
        }
        val first = end(a, ring[(edge + n - 1) % n])
        val last = end(b, ring[(edge + 2) % n]).reversed()
        val result = ArrayList<BimPoint2>()
        var i = 0
        while (i < n) {
            when (i) {
                edge -> result += first
                (edge + 1) % n -> result += last
                else -> result += ring[i]
            }
            i++
        }
        return result
    }

    fun moveVertex(ring: List<BimPoint2>, vertex: Int, to: BimPoint2): List<BimPoint2> =
        ring.mapIndexed { i, p -> if (i == vertex) to else p }

    /** Añade una esquina en el punto del borde [edge] más próximo a [at]. */
    fun insert(ring: List<BimPoint2>, edge: Int, at: BimPoint2): List<BimPoint2> {
        val a = ring[edge]
        val b = ring[(edge + 1) % ring.size]
        val dx = b.xMm - a.xMm
        val dy = b.yMm - a.yMm
        val t = (((at.xMm - a.xMm) * dx + (at.yMm - a.yMm) * dy) / (dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        // A lo largo del borde, en múltiplos de 10 mm desde la esquina.
        val length = a.distanceTo(b)
        val along = (Math.round(t * length / 10.0) * 10.0).coerceIn(0.0, length) / length
        val point = BimPoint2(clean(a.xMm + dx * along), clean(a.yMm + dy * along))
        return ring.subList(0, edge + 1) + point + ring.subList(edge + 1, ring.size)
    }

    fun remove(ring: List<BimPoint2>, vertex: Int): List<BimPoint2> = ring.filterIndexed { i, _ -> i != vertex }

    /** Borde más cercano a [at] y su distancia. */
    fun nearestEdge(ring: List<BimPoint2>, at: BimPoint2): Pair<Int, Double> = ring.indices.map { i ->
        val a = ring[i]
        val b = ring[(i + 1) % ring.size]
        val dx = b.xMm - a.xMm
        val dy = b.yMm - a.yMm
        val t = (((at.xMm - a.xMm) * dx + (at.yMm - a.yMm) * dy) / maxOf(1e-9, dx * dx + dy * dy)).coerceIn(0.0, 1.0)
        i to hypot(at.xMm - a.xMm - dx * t, at.yMm - a.yMm - dy * t)
    }.minByOrNull { it.second }!!

    /** Distancia a mover el borde, enganchada a ejes y caras de muro paralelos; si no, de 10 en 10 mm. */
    fun snappedDistance(
        document: BimDocument, levelId: BimLevelId, ring: List<BimPoint2>, edge: Int,
        distanceMm: Double, toleranceMm: Double
    ): Double {
        val n = outward(ring, edge)
        fun along(p: BimPoint2) = (p.xMm - ring[edge].xMm) * n.first + (p.yMm - ring[edge].yMm) * n.second
        val targets = references(document, levelId).filter { (a, b) -> abs(along(a) - along(b)) < 1.0 }
            .map { along(it.first) }
        return targets.filter { abs(it - distanceMm) <= toleranceMm }.minByOrNull { abs(it - distanceMm) }
            ?: (Math.round(distanceMm / 10.0) * 10.0)
    }

    /** Esquina arrastrada: cada coordenada se engancha a ejes, caras de muro y demás esquinas. */
    fun snappedVertex(
        document: BimDocument, levelId: BimLevelId, ring: List<BimPoint2>, vertex: Int,
        at: BimPoint2, toleranceMm: Double
    ): BimPoint2 {
        val angle = Math.toRadians(BimGridCommands.spec(document)?.angleDeg ?: 0.0)
        val c = cos(angle)
        val s = sin(angle)
        fun u(p: BimPoint2) = p.xMm * c + p.yMm * s
        fun v(p: BimPoint2) = -p.xMm * s + p.yMm * c
        val others = ring.filterIndexed { i, _ -> i != vertex }.map { it to it }
        val lines = references(document, levelId) + others
        fun snap(value: Double, of: (BimPoint2) -> Double): Double =
            lines.filter { (a, b) -> abs(of(a) - of(b)) < 1.0 }.map { of(it.first) }
                .filter { abs(it - value) <= toleranceMm }.minByOrNull { abs(it - value) }
                ?: (Math.round(value / 10.0) * 10.0)
        val x = snap(u(at), ::u)
        val y = snap(v(at), ::v)
        return BimPoint2(clean(x * c - y * s), clean(x * s + y * c))
    }

    private fun references(document: BimDocument, levelId: BimLevelId): List<Pair<BimPoint2, BimPoint2>> =
        document.walls().filter { it.levelId == levelId }.flatMap { wall ->
            val ring = document.wallFootprint(wall.id)
            ring.indices.map { ring[it] to ring[(it + 1) % ring.size] }
        } + BimGridCommands.lines(document).map { it.start to it.end }

    private fun clean(value: Double) = Math.round(value * 1000.0) / 1000.0

    private fun area(ring: List<BimPoint2>): Double = ring.indices.sumOf { i ->
        val a = ring[i]
        val b = ring[(i + 1) % ring.size]
        a.xMm * b.yMm - b.xMm * a.yMm
    } / 2.0

    private fun cross(a: BimPoint2, b: BimPoint2, p: BimPoint2) =
        (b.xMm - a.xMm) * (p.yMm - a.yMm) - (b.yMm - a.yMm) * (p.xMm - a.xMm)

    private fun between(a: BimPoint2, b: BimPoint2, p: BimPoint2) =
        p.xMm >= minOf(a.xMm, b.xMm) - 0.5 && p.xMm <= maxOf(a.xMm, b.xMm) + 0.5 &&
            p.yMm >= minOf(a.yMm, b.yMm) - 0.5 && p.yMm <= maxOf(a.yMm, b.yMm) + 0.5

    private fun touch(a: BimPoint2, b: BimPoint2, c: BimPoint2, d: BimPoint2): Boolean {
        val d1 = cross(a, b, c)
        val d2 = cross(a, b, d)
        val d3 = cross(c, d, a)
        val d4 = cross(c, d, b)
        if (((d1 > 0 && d2 < 0) || (d1 < 0 && d2 > 0)) && ((d3 > 0 && d4 < 0) || (d3 < 0 && d4 > 0))) return true
        return (abs(d1) < 1e-6 && between(a, b, c)) || (abs(d2) < 1e-6 && between(a, b, d)) ||
            (abs(d3) < 1e-6 && between(c, d, a)) || (abs(d4) < 1e-6 && between(c, d, b))
    }
}
