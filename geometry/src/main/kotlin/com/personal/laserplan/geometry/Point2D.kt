package com.personal.laserplan.geometry

/**
 * Punto en el plano 2D con coordenadas en milímetros.
 *
 * Clase inmutable e igualdad por valor. Rechaza coordenadas NaN o infinitas.
 */
data class Point2D(val x: Double, val y: Double) {

    init {
        require(x.isFinite()) { "La coordenada x no puede ser NaN ni infinito: $x" }
        require(y.isFinite()) { "La coordenada y no puede ser NaN ni infinito: $y" }
    }

    /**
     * Distancia euclídea a otro punto, en milímetros.
     */
    fun distanceTo(other: Point2D): Double =
        kotlin.math.hypot(x - other.x, y - other.y)
}
