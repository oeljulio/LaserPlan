package com.personal.laserplan.geometry

import java.util.UUID

/**
 * Identificador estable de un nivel del proyecto.
 *
 * Es independiente de la posición, elevación o nombre visibles: renombrar o
 * reordenar un nivel conserva su identidad. Las relaciones futuras entre
 * niveles (escaleras, conexiones verticales) referenciarán niveles por este ID.
 */
@JvmInline
value class LevelId(val value: String) {
    companion object {
        /** Identificador estable del nivel por defecto y de proyectos migrados. */
        const val DEFAULT_VALUE: String = "default"

        /** Nivel por defecto usado por proyectos sin niveles explícitos. */
        val DEFAULT: LevelId = LevelId(DEFAULT_VALUE)

        fun generate(): LevelId = LevelId(UUID.randomUUID().toString())
    }
}
