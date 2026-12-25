package com.personal.laserplan.geometry.bim

import java.math.BigDecimal
import java.math.BigInteger
import java.math.MathContext
import java.math.RoundingMode

/**
 * Aritmética exacta sobre ejes de muro, en mm.
 *
 * Las coordenadas `Double` se interpretan por su decimal más corto, igual que en
 * el kernel de muros. Nada aquí redondea geometría existente: un punto, una
 * longitud o un cruce que no tengan representación exacta devuelven null y la
 * operación que los necesita se rechaza. No usa APIs de Java 9+, que faltan en
 * el `minSdk` de la app.
 */
object BimExactGeometry {
    /** Resolución decimal, en mm, con la que se capturan puntos nuevos. */
    const val CAPTURE_DECIMALS: Int = 3

    /** Cifras decimales máximas del parámetro de un punto sobre un eje oblicuo. */
    private const val PARAMETER_DECIMALS = 12

    /**
     * Separación máxima, en mm, entre un eje y un punto de corte: la resolución
     * de captura. Los ejes oblicuos rara vez tienen puntos interiores exactos.
     */
    const val AXIS_TOLERANCE_MM: Double = 0.001

    /** Cuánto puede alejarse el punto exacto del pedido antes de preferir el capturado. */
    private const val EXACT_REACH_MM = 0.01

    fun decimal(value: Double): BigDecimal = BigDecimal.valueOf(value)

    /** El `Double` cuyo decimal es exactamente [value], o null si no existe. */
    fun exactDouble(value: BigDecimal): Double? {
        val result = value.toDouble()
        return result.takeIf { it.isFinite() && BigDecimal.valueOf(it).compareTo(value) == 0 }
    }

    /** Coordenada capturada de una entrada nueva, a [CAPTURE_DECIMALS] decimales. */
    fun capture(value: Double): Double =
        decimal(value).setScale(CAPTURE_DECIMALS, RoundingMode.HALF_EVEN).toDouble()

    fun lengthSquared(a: BimPoint2, b: BimPoint2): BigDecimal {
        val dx = decimal(b.xMm) - decimal(a.xMm)
        val dy = decimal(b.yMm) - decimal(a.yMm)
        return dx * dx + dy * dy
    }

    /** Longitud del segmento, o null si es irracional. */
    fun exactLength(a: BimPoint2, b: BimPoint2): BigDecimal? = exactSqrt(lengthSquared(a, b))

    /** Raíz exacta de un decimal no negativo, o null. */
    fun exactSqrt(value: BigDecimal): BigDecimal? {
        require(value.signum() >= 0)
        var exact = value.stripTrailingZeros()
        if (exact.scale() < 0) exact = exact.setScale(0)
        if (exact.scale() % 2 != 0) exact = exact.setScale(exact.scale() + 1)
        val unscaled = exact.unscaledValue()
        val root = integerSqrt(unscaled)
        return if (root * root == unscaled) BigDecimal(root, exact.scale() / 2) else null
    }

    private fun integerSqrt(value: BigInteger): BigInteger {
        if (value.signum() == 0) return BigInteger.ZERO
        var guess = BigInteger.ONE.shiftLeft((value.bitLength() + 1) / 2)
        while (true) {
            val next = (guess + value / guess).shiftRight(1)
            if (next >= guess) return guess
            guess = next
        }
    }

    /** [point] está exactamente sobre el eje y estrictamente entre sus extremos. */
    fun isStrictlyInside(start: BimPoint2, end: BimPoint2, point: BimPoint2): Boolean {
        val dx = decimal(end.xMm) - decimal(start.xMm)
        val dy = decimal(end.yMm) - decimal(start.yMm)
        val px = decimal(point.xMm) - decimal(start.xMm)
        val py = decimal(point.yMm) - decimal(start.yMm)
        if ((dx * py - dy * px).signum() != 0) return false
        val dot = dx * px + dy * py
        return dot.signum() > 0 && dot < dx * dx + dy * dy
    }

    /** [point] está entre los extremos y a no más de [AXIS_TOLERANCE_MM] del eje. */
    fun isOnAxis(start: BimPoint2, end: BimPoint2, point: BimPoint2): Boolean {
        val dx = decimal(end.xMm) - decimal(start.xMm)
        val dy = decimal(end.yMm) - decimal(start.yMm)
        val px = decimal(point.xMm) - decimal(start.xMm)
        val py = decimal(point.yMm) - decimal(start.yMm)
        val lengthSquared = dx * dx + dy * dy
        val dot = dx * px + dy * py
        if (dot.signum() <= 0 || dot >= lengthSquared) return false
        val cross = dx * py - dy * px
        val tolerance = decimal(AXIS_TOLERANCE_MM)
        return cross * cross <= tolerance * tolerance * lengthSquared
    }

    /**
     * Punto interior del eje, exactamente sobre él, elegido junto a la proyección
     * de [near]: es la estación que pide el puntero, no geometría existente. En
     * ejes alineados toma la coordenada de [near] a la resolución de captura; en
     * oblicuos, el parámetro decimal más fino cuyo punto sea representable.
     * Si no hay ninguno junto a [near], devuelve la proyección capturada, a no
     * más de [AXIS_TOLERANCE_MM] del eje, o null si no es interior.
     */
    fun pointOnAxis(start: BimPoint2, end: BimPoint2, near: BimPoint2): BimPoint2? {
        fun inside(point: BimPoint2) = point.takeIf { isStrictlyInside(start, end, it) }
        if (start.yMm == end.yMm) return inside(BimPoint2(capture(near.xMm), start.yMm))
        if (start.xMm == end.xMm) return inside(BimPoint2(start.xMm, capture(near.yMm)))
        val sx = decimal(start.xMm)
        val sy = decimal(start.yMm)
        val dx = decimal(end.xMm) - sx
        val dy = decimal(end.yMm) - sy
        val parameter = ((decimal(near.xMm) - sx) * dx + (decimal(near.yMm) - sy) * dy)
            .divide(dx * dx + dy * dy, MathContext.DECIMAL128)
        val wantedX = (sx + parameter * dx).toDouble()
        val wantedY = (sy + parameter * dy).toDouble()
        for (decimals in PARAMETER_DECIMALS downTo 1) {
            val t = parameter.setScale(decimals, RoundingMode.HALF_EVEN)
            if (t.signum() <= 0 || t >= BigDecimal.ONE) continue
            val x = exactDouble(sx + t * dx) ?: continue
            val y = exactDouble(sy + t * dy) ?: continue
            if (BimPoint2(x, y).distanceTo(BimPoint2(wantedX, wantedY)) > EXACT_REACH_MM) break
            return BimPoint2(x, y)
        }
        val captured = BimPoint2(capture(wantedX), capture(wantedY))
        return captured.takeIf { isOnAxis(start, end, it) }
    }

    /** Relación exacta entre dos segmentos cerrados. */
    sealed interface Intersection {
        data object None : Intersection
        data class Point(val point: BimPoint2) : Intersection
        /** Se cortan en un punto que no tiene coordenadas `Double` exactas. */
        data class NotRepresentable(val approximate: BimPoint2) : Intersection
        /** Colineales que comparten longitud positiva. */
        data object Overlap : Intersection
    }

    fun intersection(a: BimPoint2, b: BimPoint2, c: BimPoint2, d: BimPoint2): Intersection {
        val ax = decimal(a.xMm)
        val ay = decimal(a.yMm)
        val rx = decimal(b.xMm) - ax
        val ry = decimal(b.yMm) - ay
        val sx = decimal(d.xMm) - decimal(c.xMm)
        val sy = decimal(d.yMm) - decimal(c.yMm)
        val qx = decimal(c.xMm) - ax
        val qy = decimal(c.yMm) - ay
        var denominator = rx * sy - ry * sx
        if (denominator.signum() == 0) {
            if ((qx * ry - qy * rx).signum() != 0) return Intersection.None
            val length = rx * rx + ry * ry
            val first = qx * rx + qy * ry
            val second = first + sx * rx + sy * ry
            val overlaps = first.min(second) < length && first.max(second).signum() > 0
            return if (overlaps) Intersection.Overlap else Intersection.None
        }
        var t = qx * sy - qy * sx
        var u = qx * ry - qy * rx
        if (denominator.signum() < 0) {
            denominator = denominator.negate()
            t = t.negate()
            u = u.negate()
        }
        if (t.signum() < 0 || t > denominator || u.signum() < 0 || u > denominator) return Intersection.None
        val numeratorX = ax * denominator + rx * t
        val numeratorY = ay * denominator + ry * t
        fun exact(numerator: BigDecimal): Double? = try {
            exactDouble(numerator.divide(denominator))
        } catch (_: ArithmeticException) {
            null
        }
        val x = exact(numeratorX)
        val y = exact(numeratorY)
        return if (x != null && y != null) Intersection.Point(BimPoint2(x, y)) else {
            Intersection.NotRepresentable(
                BimPoint2(
                    numeratorX.divide(denominator, MathContext.DECIMAL64).toDouble(),
                    numeratorY.divide(denominator, MathContext.DECIMAL64).toDouble()
                )
            )
        }
    }
}
