package com.personal.laserplan.geometry

/**
 * Caja delimitadora alineada a los ejes, en milímetros.
 *
 * Define la región mínima que contiene a un elemento geométrico. Útil para
 * operaciones de selección, colisión y representación 3D futura.
 */
data class BoundingBox(val min: Point2D, val max: Point2D) {

    init {
        require(min.x <= max.x) {
            "El límite mínimo x (${min.x}) no puede ser mayor que el límite máximo x (${max.x})"
        }
        require(min.y <= max.y) {
            "El límite mínimo y (${min.y}) no puede ser mayor que el límite máximo y (${max.y})"
        }
    }

    fun width(): Double = max.x - min.x

    fun height(): Double = max.y - min.y
}
