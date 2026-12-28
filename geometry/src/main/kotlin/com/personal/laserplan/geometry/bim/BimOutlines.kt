package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Línea (o punto, si los extremos coinciden) a la que puede engancharse un contorno. */
data class BimSnapReference(val start: BimPoint2, val end: BimPoint2, val label: String) {
    /** Punto del tramo más cercano a [p]. */
    fun closest(p: BimPoint2): BimPoint2 {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val length = dx * dx + dy * dy
        if (length < 1e-9) return start
        val t = (((p.xMm - start.xMm) * dx + (p.yMm - start.yMm) * dy) / length).coerceIn(0.0, 1.0)
        return BimPoint2(start.xMm + dx * t, start.yMm + dy * t)
    }
}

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

    /** Distancia a mover el borde y la referencia paralela a la que engancha; sin ella, de 10 en 10 mm. */
    fun snappedDistance(
        references: List<BimSnapReference>, ring: List<BimPoint2>, edge: Int,
        distanceMm: Double, toleranceMm: Double
    ): Pair<Double, BimSnapReference?> {
        val n = outward(ring, edge)
        fun along(p: BimPoint2) = (p.xMm - ring[edge].xMm) * n.first + (p.yMm - ring[edge].yMm) * n.second
        val target = references.filter { abs(along(it.start) - along(it.end)) < 1.0 }
            .filter { abs(along(it.start) - distanceMm) <= toleranceMm }
            .minByOrNull { abs(along(it.start) - distanceMm) }
        return if (target != null) along(target.start) to target
        else (Math.round(distanceMm / 10.0) * 10.0) to null
    }

    /**
     * Esquina arrastrada. Por orden: un vértice de referencia; cada coordenada (en los ejes de la
     * rejilla) alineada con caras, ejes o las otras esquinas; y el punto más cercano de una
     * referencia inclinada.
     */
    fun snappedVertex(
        references: List<BimSnapReference>, ring: List<BimPoint2>, vertex: Int,
        at: BimPoint2, toleranceMm: Double, angleDeg: Double
    ): Pair<BimPoint2, List<BimSnapReference>> {
        references.flatMap { listOf(it.start to it, it.end to it) }
            .filter { it.first.distanceTo(at) <= toleranceMm }
            .minByOrNull { it.first.distanceTo(at) }
            ?.let { return it.first to listOf(it.second) }
        val angle = Math.toRadians(angleDeg)
        val c = cos(angle)
        val s = sin(angle)
        fun u(p: BimPoint2) = p.xMm * c + p.yMm * s
        fun v(p: BimPoint2) = -p.xMm * s + p.yMm * c
        val corners = ring.filterIndexed { i, _ -> i != vertex }.map { BimSnapReference(it, it, "esquina") }
        val lines = references + corners
        fun snap(value: Double, of: (BimPoint2) -> Double): BimSnapReference? =
            lines.filter { abs(of(it.start) - of(it.end)) < 1.0 && abs(of(it.start) - value) <= toleranceMm }
                .minByOrNull { abs(of(it.start) - value) }
        val alongU = snap(u(at), ::u)
        val alongV = snap(v(at), ::v)
        if (alongU == null && alongV == null) {
            val nearest = references.map { it to it.closest(at) }.filter { it.second.distanceTo(at) <= toleranceMm }
                .minByOrNull { it.second.distanceTo(at) }
            if (nearest != null) {
                return BimPoint2(clean(nearest.second.xMm), clean(nearest.second.yMm)) to listOf(nearest.first)
            }
        }
        val x = alongU?.let { u(it.start) } ?: (Math.round(u(at) / 10.0) * 10.0)
        val y = alongV?.let { v(it.start) } ?: (Math.round(v(at) / 10.0) * 10.0)
        return BimPoint2(clean(x * c - y * s), clean(x * s + y * c)) to listOfNotNull(alongU, alongV)
    }

    /** Los lados de [ring] como referencias de enganche. */
    fun edges(ring: List<BimPoint2>, label: String): List<BimSnapReference> =
        ring.indices.map { BimSnapReference(ring[it], ring[(it + 1) % ring.size], label) }

    /** Muros, ejes, pilares, escaleras y contornos de la planta y de la inmediata inferior. */
    fun references(document: BimDocument, levelId: BimLevelId): List<BimSnapReference> {
        val level = document.level(levelId) ?: return emptyList()
        val below = document.levels().filter { it.elevationMm < level.elevationMm - 1.0 }
            .maxByOrNull { it.elevationMm }
        val result = ArrayList<BimSnapReference>()
        for ((id, suffix) in listOfNotNull(levelId to "", below?.let { it.id to " de abajo" })) {
            for (wall in document.walls().filter { it.levelId == id }) {
                result += edges(document.wallFootprint(wall.id), "cara de muro" + suffix)
                val start = document.node(wall.startNodeId)?.position ?: continue
                val end = document.node(wall.endNodeId)?.position ?: continue
                result += BimSnapReference(start, end, "eje de muro" + suffix)
            }
            for (element in document.elements().filter { it.levelId == id }) {
                if (element is BimStair) {
                    val rings = BimBuildingGeometry.steps(element).map { it.ring }
                    result += edges(clean(BimRoomGeometry.merged(rings)), "escalera" + suffix)
                }
                if (element is BimRoof && suffix.isNotEmpty() && element.outline.isNotEmpty()) {
                    result += edges(element.outline, "cubierta" + suffix)
                }
            }
            if (suffix.isNotEmpty()) {
                document.slabs().filter { it.levelId == id && it.outline.isNotEmpty() }
                    .forEach { result += edges(it.outline, "forjado" + suffix) }
            }
        }
        BimStoreys.columns(document)
            .filter { it.base <= level.elevationMm + 1.0 && it.top >= level.elevationMm - 500.0 }
            .forEach { result += edges(it.footprint, "pilar") }
        BimGridCommands.lines(document).forEach { result += BimSnapReference(it.start, it.end, "eje " + it.label) }
        return result
    }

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
