package com.personal.laserplan.geometry

/**
 * Segmento de línea definido por dos puntos finales en milímetros.
 *
 * Permite segmentos degenerados de longitud cero (puntos finales coincidentes).
 * Inmutable; no duplica cálculos geométricos de Point2D.
 */
data class Segment(val start: Point2D, val end: Point2D) {

    /**
     * Longitud del segmento en milímetros.
     */
    val length: Double get() = start.distanceTo(end)

    /**
     * Punto medio del segmento en milímetros.
     */
    val midpoint: Point2D get() =
        Point2D((start.x + end.x) / 2.0, (start.y + end.y) / 2.0)
}
