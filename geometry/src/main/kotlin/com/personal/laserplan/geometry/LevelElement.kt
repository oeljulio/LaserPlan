package com.personal.laserplan.geometry

/**
 * Nivel arquitectónico del proyecto.
 *
 * Datos persistibles y fuente de verdad:
 * - [id]: identidad estable e inmutable.
 * - [name]: nombre visible no vacío.
 * - [elevationMm]: elevación de la planta en milímetros (puede ser negativa,
 *   p. ej. sótanos).
 * - [heightMm]: altura por defecto del nivel en milímetros (> 0).
 * - [order]: posición determinista dentro del proyecto (0 = inferior).
 *
 * No almacena geometría. Cada entidad geométrica referencia su nivel mediante
 * [LevelId] y la topología se valida de forma independiente en cada nivel.
 */
data class LevelElement(
    val id: LevelId,
    val name: String,
    val elevationMm: Double,
    val heightMm: Double = DEFAULT_LEVEL_HEIGHT_MM,
    val order: Int
) {
    init {
        require(id.value.isNotBlank()) {
            "El identificador del nivel no puede estar vacío"
        }
        require(name.isNotBlank()) {
            "El nombre del nivel no puede estar vacío"
        }
        require(elevationMm.isFinite()) {
            "La elevación del nivel debe ser finita: $elevationMm mm"
        }
        require(heightMm > 0.0 && heightMm.isFinite()) {
            "La altura del nivel debe ser positiva y finita: $heightMm mm"
        }
        require(order >= 0) {
            "El orden del nivel debe ser >= 0: $order"
        }
    }

    companion object {
        const val DEFAULT_LEVEL_HEIGHT_MM: Double = WallElement.DEFAULT_WALL_HEIGHT_MM
        const val DEFAULT_LEVEL_NAME: String = "Nivel 1"

        /** Nivel por defecto determinista (mismo resultado en migración v1→v2). */
        val DEFAULT: LevelElement = LevelElement(
            id = LevelId.DEFAULT,
            name = DEFAULT_LEVEL_NAME,
            elevationMm = 0.0,
            heightMm = DEFAULT_LEVEL_HEIGHT_MM,
            order = 0
        )
    }
}
