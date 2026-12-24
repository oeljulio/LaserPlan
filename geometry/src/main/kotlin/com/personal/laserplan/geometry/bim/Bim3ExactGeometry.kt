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

    fun orientation(a: V2, b: V2, c: V2): Int = (b - a).cross(c - a).signum()

    /** El punto está sobre el segmento cerrado [start]–[end]. */
    fun onSegment(point: V2, start: V2, end: V2): Boolean =
        orientation(start, end, point) == 0 &&
            point.x >= start.x.min(end.x) && point.x <= start.x.max(end.x) &&
            point.y >= start.y.min(end.y) && point.y <= start.y.max(end.y)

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
     * Triangula un polígono con huecos sin añadir vértices: completa el grafo de
     * contornos con diagonales interiores que no se cruzan y toma sus caras.
     *
     * [loops] contiene índices de [points]; el primero es el contorno exterior.
     * Lanza [IllegalArgumentException] si los contornos se tocan o se cruzan.
     */
    fun triangulate(points: List<V2>, loops: List<List<Int>>): List<List<Int>> {
        val edges = loops.flatMap { loop -> loop.indices.map { loop[it] to loop[(it + 1) % loop.size] } }
        val vertices = edges.map { it.first }
        require(vertices.map { points[it] }.distinct().size == vertices.size) {
            "Los contornos de la cara repiten una posición."
        }
        fun blocked(from: Int, to: Int, segments: List<Pair<Int, Int>>): Boolean {
            val a = points[from]
            val b = points[to]
            if (vertices.any { it != from && it != to && onSegment(points[it], a, b) }) return true
            return segments.any { (c, d) ->
                c != from && c != to && d != from && d != to &&
                    segmentsIntersect(a, b, points[c], points[d])
            }
        }
        require(edges.none { blocked(it.first, it.second, edges) }) { "Cara poligonal inválida." }

        /** Regla par-impar en el punto medio, con todas las coordenadas duplicadas. */
        fun midpointInside(from: Int, to: Int): Boolean {
            val two = BigInteger.valueOf(2)
            val middle = V2(points[from].x + points[to].x, points[from].y + points[to].y)
            var inside = false
            for ((c, d) in edges) {
                val start = V2(points[c].x * two, points[c].y * two)
                val end = V2(points[d].x * two, points[d].y * two)
                val above = start.y > middle.y
                if (above == (end.y > middle.y)) continue
                if (orientation(start, end, middle) == (if (above) -1 else 1)) inside = !inside
            }
            return inside
        }

        val segments = edges.toMutableList()
        val used = edges.mapTo(HashSet()) { minOf(it.first, it.second) to maxOf(it.first, it.second) }
        for (i in vertices.indices) {
            for (j in i + 1 until vertices.size) {
                val from = vertices[i]
                val to = vertices[j]
                if ((minOf(from, to) to maxOf(from, to)) in used) continue
                if (blocked(from, to, segments) || !midpointInside(from, to)) continue
                segments += from to to
            }
        }

        fun exact(index: Int) = Bim3ExactPoint.reduced(points[index].x, points[index].y, BigInteger.ONE)
        val arrangement = Bim3PlanarArrangement(
            segments.mapIndexed { index, (from, to) ->
                Bim3SourceSegment(exact(from), exact(to), index.toString())
            }
        )
        val indexByPoint = vertices.associateBy { exact(it) }
        val holes = loops.drop(1).map { it.toSet() }
        return arrangement.faces
            .map { face -> face.map { indexByPoint.getValue(arrangement.exactPoint(it)) } }
            .filterNot { face -> face.toSet() in holes }
            .onEach { require(it.size == 3) { "La triangulación dejó una cara sin dividir." } }
    }
}
