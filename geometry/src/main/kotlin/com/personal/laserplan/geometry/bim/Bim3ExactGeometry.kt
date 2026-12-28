package com.personal.laserplan.geometry.bim

import java.math.BigDecimal
import java.math.BigInteger

/**
 * Predicados y triangulación exactos sobre posiciones [Bim3ExactPoint].
 *
 * Los predicados del kernel dependen solo de signos homogéneos, así que se
 * evalúan en enteros tras escalar los puntos comparados por un mismo factor
 * positivo. No hay tolerancias ni redondeo.
 */
internal object Bim3ExactGeometry {

    /** Racional exacto reducido, con denominador positivo. */
    class Rational private constructor(val numerator: BigInteger, val denominator: BigInteger) {
        operator fun plus(other: Rational) = of(
            numerator * other.denominator + other.numerator * denominator,
            denominator * other.denominator
        )
        operator fun minus(other: Rational) = this + of(other.numerator.negate(), other.denominator)
        operator fun times(other: Rational) =
            of(numerator * other.numerator, denominator * other.denominator)
        fun signum(): Int = numerator.signum()
        override fun equals(other: Any?): Boolean =
            other is Rational && numerator == other.numerator && denominator == other.denominator
        override fun hashCode(): Int = 31 * numerator.hashCode() + denominator.hashCode()

        companion object {
            val ZERO = Rational(BigInteger.ZERO, BigInteger.ONE)

            fun of(numerator: BigInteger, denominator: BigInteger = BigInteger.ONE): Rational {
                require(denominator.signum() != 0)
                var divisor = numerator.gcd(denominator)
                if (denominator.signum() < 0) divisor = divisor.negate()
                return Rational(numerator / divisor, denominator / divisor)
            }

            /** Valor decimal canónico de un Double almacenado. */
            fun of(value: Double): Rational {
                val decimal = BigDecimal.valueOf(value)
                val scale = maxOf(decimal.scale(), 0)
                return of(decimal.setScale(scale).unscaledValue(), BigInteger.TEN.pow(scale))
            }
        }
    }

    /** Doble del área orientada de un bucle de posiciones exactas (mm²). */
    fun doubleArea(loop: List<Bim3ExactPoint>): Rational = loop.indices.fold(Rational.ZERO) { sum, index ->
        val a = loop[index]
        val b = loop[(index + 1) % loop.size]
        sum + Rational.of(a.x * b.y - b.x * a.y, a.w * b.w)
    }

    /** Vector o punto entero en una escala común, válida solo dentro de una llamada a [scaled]. */
    data class V3(val x: BigInteger, val y: BigInteger, val z: BigInteger) {
        operator fun minus(other: V3) = V3(x - other.x, y - other.y, z - other.z)
        operator fun unaryMinus() = V3(x.negate(), y.negate(), z.negate())
        fun cross(other: V3) = V3(
            y * other.z - z * other.y,
            z * other.x - x * other.z,
            x * other.y - y * other.x
        )
        fun dot(other: V3): BigInteger = x * other.x + y * other.y + z * other.z
        fun isZero(): Boolean = x.signum() == 0 && y.signum() == 0 && z.signum() == 0
    }

    /** Vector o punto entero en planta, en la escala común de [scaled]. */
    data class V2(val x: BigInteger, val y: BigInteger) {
        operator fun minus(other: V2) = V2(x - other.x, y - other.y)
        fun dot(other: V2): BigInteger = x * other.x + y * other.y
        fun cross(other: V2): BigInteger = x * other.y - y * other.x
    }

    /** Lleva todos los puntos a enteros con un único factor de escala positivo. */
    fun scaled(points: List<Bim3Point3>): List<V3> {
        val z = points.map { BigDecimal.valueOf(it.zMm) }
        val scale = z.maxOfOrNull { maxOf(it.scale(), 0) } ?: 0
        val unit = BigInteger.TEN.pow(scale)
        val common = points.fold(BigInteger.ONE) { lcm, point ->
            val w = point.exactXY.w
            lcm / lcm.gcd(w) * w
        }
        return points.mapIndexed { index, point ->
            val factor = common / point.exactXY.w * unit
            V3(
                point.exactXY.x * factor,
                point.exactXY.y * factor,
                z[index].setScale(scale).unscaledValue() * common
            )
        }
    }

    /** Signo del giro a→b→c: 1 antihorario, -1 horario, 0 colineal; sin tolerancia. */
    fun orientation(a: V2, b: V2, c: V2): Int = (b - a).cross(c - a).signum()

    /** El punto está sobre el segmento cerrado [start]–[end]. */
    fun onSegment(point: V2, start: V2, end: V2): Boolean =
        orientation(start, end, point) == 0 &&
            point.x >= start.x.min(end.x) && point.x <= start.x.max(end.x) &&
            point.y >= start.y.min(end.y) && point.y <= start.y.max(end.y)

    /** Los segmentos cerrados a–b y c–d comparten al menos un punto. */
    fun segmentsIntersect(a: V2, b: V2, c: V2, d: V2): Boolean {
        val o1 = orientation(a, b, c)
        val o2 = orientation(a, b, d)
        val o3 = orientation(c, d, a)
        val o4 = orientation(c, d, b)
        if (o1 * o2 < 0 && o3 * o4 < 0) return true
        return (o1 == 0 && onSegment(c, a, b)) || (o2 == 0 && onSegment(d, a, b)) ||
            (o3 == 0 && onSegment(a, c, d)) || (o4 == 0 && onSegment(b, c, d))
    }

    /** SAT exacto: solo devuelve true si la intersección de los dos triángulos tiene área positiva. */
    fun hasPositiveAreaOverlap(first: List<V2>, second: List<V2>): Boolean {
        for (triangle in listOf(first, second)) {
            for (index in triangle.indices) {
                val edge = triangle[(index + 1) % triangle.size] - triangle[index]
                val axis = V2(edge.y.negate(), edge.x)
                val a = first.map { it.dot(axis) }
                val b = second.map { it.dot(axis) }
                if (a.max() <= b.min() || b.max() <= a.min()) return false
            }
        }
        return true
    }

    /**
     * Triangula un polígono con huecos sin añadir vértices: une cada hueco al
     * contorno con un puente visible y recorta orejas. Todos los predicados son
     * exactos; una oreja nunca contiene otro vértice ni en su borde, así que no
     * se crean uniones en T.
     *
     * [loops] contiene índices de [points]; el primero es el contorno exterior.
     * Lanza [IllegalArgumentException] si los contornos se tocan o se cruzan.
     */
    fun triangulate(points: List<V2>, loops: List<List<Int>>): List<List<Int>> {
        val vertices = loops.flatten()
        require(vertices.map { points[it] }.distinct().size == vertices.size) {
            "Los contornos de la cara repiten una posición."
        }
        requireSimpleContours(points, loops)

        fun turn(a: Int, b: Int, c: Int) = orientation(points[a], points[b], points[c])
        fun counterClockwise(loop: List<Int>): Boolean {
            var twice = BigInteger.ZERO
            for (i in loop.indices) twice += points[loop[i]].cross(points[loop[(i + 1) % loop.size]])
            require(twice.signum() != 0) { "Contorno de área nula." }
            return twice.signum() > 0
        }
        val outer = loops.first().let { if (counterClockwise(it)) it else it.reversed() }
        val holes = loops.drop(1).map { if (counterClockwise(it)) it.reversed() else it }

        /** La dirección hacia [target] entra en el interior (a la izquierda) en la posición [at]. */
        fun entersInterior(polygon: List<Int>, at: Int, target: Int): Boolean {
            val previous = polygon[(at + polygon.size - 1) % polygon.size]
            val current = polygon[at]
            val next = polygon[(at + 1) % polygon.size]
            val afterNext = turn(current, next, target) > 0
            val beforePrevious = turn(previous, current, target) > 0
            return if (turn(previous, current, next) > 0) afterNext && beforePrevious
            else afterNext || beforePrevious
        }
        fun crosses(from: Int, to: Int, loop: List<Int>): Boolean = loop.indices.any {
            val c = loop[it]
            val d = loop[(it + 1) % loop.size]
            c != from && c != to && d != from && d != to &&
                segmentsIntersect(points[from], points[to], points[c], points[d])
        }

        var polygon = outer
        val pending = holes.sortedWith { a, b -> compare(points[rightmost(points, b)], points[rightmost(points, a)]) }
            .toMutableList()
        while (pending.isNotEmpty()) {
            val hole = pending.removeAt(0)
            val start = hole.indexOf(rightmost(points, hole))
            val from = hole[start]
            val candidates = polygon.indices.sortedBy {
                val delta = points[polygon[it]] - points[from]
                delta.dot(delta)
            }
            val at = candidates.firstOrNull { index ->
                val to = polygon[index]
                entersInterior(polygon, index, from) && entersInterior(hole, start, to) &&
                    (vertices.none { it != from && it != to && onSegment(points[it], points[from], points[to]) }) &&
                    !crosses(from, to, polygon) && !crosses(from, to, hole) &&
                    pending.none { crosses(from, to, it) }
            }
            requireNotNull(at) { "Un hueco de la cara no es visible desde su contorno." }
            val cycle = hole.subList(start, hole.size) + hole.subList(0, start)
            polygon = polygon.subList(0, at + 1) + cycle + from + polygon.subList(at, polygon.size)
        }

        val ring = ArrayList(polygon)
        val result = ArrayList<List<Int>>(ring.size)
        fun isEar(at: Int): Boolean {
            val before = (at + ring.size - 1) % ring.size
            val after = (at + 1) % ring.size
            val a = ring[before]
            val b = ring[at]
            val c = ring[after]
            if (a == c || turn(a, b, c) <= 0) return false
            if (ring.any { it != a && it != b && it != c &&
                    turn(a, b, it) >= 0 && turn(b, c, it) >= 0 && turn(c, a, it) >= 0 }
            ) return false
            return entersInterior(ring, before, c) && entersInterior(ring, after, a) && !crosses(a, c, ring)
        }
        var at = 0
        var rejected = 0
        while (ring.size > 3) {
            if (at >= ring.size) at = 0
            if (isEar(at)) {
                result += listOf(ring[(at + ring.size - 1) % ring.size], ring[at], ring[(at + 1) % ring.size])
                ring.removeAt(at)
                rejected = 0
                if (at > 0) at--
            } else {
                at++
                require(++rejected <= ring.size) { "La triangulación dejó una cara sin dividir." }
            }
        }
        require(ring.size == 3 && turn(ring[0], ring[1], ring[2]) > 0) {
            "La triangulación dejó una cara sin dividir."
        }
        result += ring.toList()
        return result
    }

    private fun compare(a: V2, b: V2): Int = a.x.compareTo(b.x).let { if (it != 0) it else a.y.compareTo(b.y) }

    private fun rightmost(points: List<V2>, loop: List<Int>): Int =
        loop.maxWith { a, b -> compare(points[a], points[b]) }

    /** Ningún vértice toca una arista ajena y no hay aristas no adyacentes que se corten. */
    private fun requireSimpleContours(points: List<V2>, loops: List<List<Int>>) {
        val edges = loops.flatMap { loop -> loop.indices.map { loop[it] to loop[(it + 1) % loop.size] } }
        val low = edges.map { (a, b) -> points[a].x.min(points[b].x) }
        val high = edges.map { (a, b) -> points[a].x.max(points[b].x) }
        val order = edges.indices.sortedBy { low[it] }
        for (i in order.indices) {
            val first = order[i]
            val (a, b) = edges[first]
            for (j in i + 1 until order.size) {
                val second = order[j]
                if (low[second] > high[first]) break
                val (c, d) = edges[second]
                val touching = when {
                    a == c || a == d || b == c || b == d -> {
                        val shared = if (a == c || a == d) a else b
                        val own = if (shared == a) b else a
                        val other = if (shared == c) d else c
                        onSegment(points[own], points[shared], points[other]) ||
                            onSegment(points[other], points[shared], points[own])
                    }
                    else -> segmentsIntersect(points[a], points[b], points[c], points[d])
                }
                require(!touching) { "Cara poligonal inválida." }
            }
        }
    }
}

/** Vértice 3D del resultado derivado; las coordenadas permanecen en milímetros. */
data class Bim3Point3(
    val xMm: Double,
    val yMm: Double,
    val zMm: Double,
    /**
     * Posición XY exacta, usada por todos los predicados. [xMm] e [yMm] son su
     * proyección redondeada: dos vértices distintos pueden compartirla.
     */
    val exactXY: Bim3ExactPoint = Bim3ExactPoint.of(
        java.math.BigDecimal.valueOf(xMm), java.math.BigDecimal.valueOf(yMm)
    )
) {
    init { require(xMm.isFinite() && yMm.isFinite() && zMm.isFinite()) }
}
