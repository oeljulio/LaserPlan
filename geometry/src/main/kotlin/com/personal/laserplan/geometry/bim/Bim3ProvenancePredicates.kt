package com.personal.laserplan.geometry.bim

import java.math.BigDecimal

/**
 * Predicados para atribuir procedencia a coordenadas producidas por overlays.
 *
 * El overlay puede redondear a Double un punto matematicamente perteneciente
 * a un segmento fuente. Se admite exclusivamente el error de representacion
 * acotado por ULP de las coordenadas del punto derivado. Esta cota:
 * - no mueve ni redondea coordenadas;
 * - no crea conectividad ni comparte IDs;
 * - no sustituye tolerancias geometricas ni radios de snap;
 * - solo permite atribuir un segmento cuando la procedencia resultante es unica
 *   o existe una relacion BIM explicita que autoriza compartirla.
 */
internal object Bim3ProvenancePredicates {
    fun pointOnSourceSegment(
        pointX: Double,
        pointY: Double,
        startX: Double,
        startY: Double,
        endX: Double,
        endY: Double
    ): Boolean {
        if (listOf(pointX, pointY, startX, startY, endX, endY).any { !it.isFinite() }) return false

        val ax = BigDecimal.valueOf(startX)
        val ay = BigDecimal.valueOf(startY)
        val bx = BigDecimal.valueOf(endX)
        val by = BigDecimal.valueOf(endY)
        val px = BigDecimal.valueOf(pointX)
        val py = BigDecimal.valueOf(pointY)
        val dx = bx.subtract(ax)
        val dy = by.subtract(ay)
        val qx = px.subtract(ax)
        val qy = py.subtract(ay)
        val cross = dx.multiply(qy).subtract(dy.multiply(qx)).abs()

        // Error maximo de primer orden al representar el punto de overlay en Double.
        val xUlp = BigDecimal.valueOf(Math.ulp(pointX))
        val yUlp = BigDecimal.valueOf(Math.ulp(pointY))
        val crossBound = dx.abs().multiply(yUlp).add(dy.abs().multiply(xUlp))
        if (cross > crossBound) return false

        val xMin = ax.min(bx)
        val xMax = ax.max(bx)
        val yMin = ay.min(by)
        val yMax = ay.max(by)
        return px >= xMin.subtract(xUlp) && px <= xMax.add(xUlp) &&
            py >= yMin.subtract(yUlp) && py <= yMax.add(yUlp)
    }
}
