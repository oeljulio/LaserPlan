package com.personal.laserplan.geometry

/**
 * Tolerancias geométricas del dominio, expresadas en milímetros.
 *
 * Se centralizan aquí para evitar constantes dispersas con significados
 * distintos (identidad de vértices, comparación de punto flotante y
 * comparación de contornos derivados). Las tolerancias de interacción
 * (px de pantalla) pertenecen a la capa de presentación.
 */
object GeometryTolerances {

    /**
     * Tolerancia para reutilizar la identidad de un vértice existente al
     * dibujar o buscar. No fusiona identidades ya existentes.
     */
    const val VERTEX_IDENTITY_MM: Double = 1.0

    /**
     * Epsilon para comparaciones geométricas y de pertenencia (p. ej. cuánto
     * puede sobresalir un hueco de su pared por error de coma flotante).
     */
    const val GEOMETRIC_EPSILON: Double = 1e-6

    /**
     * Epsilon para comparar contornos derivados de habitaciones y placements
     * de huecos contra su valor recalculado.
     */
    const val OUTLINE_EPSILON: Double = 1e-9

    /**
     * Tolerancia para atribuir segmentos de borde de la unión derivada a los
     * propietarios de pared (coincidencia de aristas tras el overlay).
     */
    const val JOIN_BOUNDARY_MATCH_MM: Double = 1e-4

    /**
     * Margen bajo el que la huella de un hueco se considera totalmente
     * contenida en la región propietaria de su pared.
     */
    const val JOIN_OPENING_COVERAGE_EPSILON: Double = 1e-6

    /**
     * Área mínima (mm²) de un polígono/anillo derivado del recorte de huecos.
     * Los polígonos con área menor o igual se descartan como slivers.
     */
    const val CUTOUT_SLIVER_AREA_MM2: Double = 1e-4
}
