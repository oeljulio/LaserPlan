package com.personal.laserplan.geometry

/**
 * Cara de una pared, usada para anclaje de huecos y renderizado.
 *
 * LEFT: cara izquierda del eje (hacia +(-u.y, u.x), la normal izquierda del vector start→end).
 * RIGHT: cara derecha del eje (hacia la opuesta, -(−u.y, u.x) = (u.y, −u.x)).
 */
enum class WallFace {
    LEFT, RIGHT;

    /**
     * Devuelve la cara opuesta.
     */
    fun opposite(): WallFace = if (this == LEFT) RIGHT else LEFT
}