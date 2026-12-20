package com.personal.laserplan.geometry

import java.util.UUID

/**
 * Identificador de una capa organizativa del dibujo.
 *
 * Las capas permiten agrupar elementos y controlar su visibilidad y bloqueo
 * de forma independiente de su geometría.
 */
@JvmInline
value class LayerId(val value: String) {
    companion object {
        /** Identificador estable de la capa predeterminada y de proyectos migrados. */
        const val DEFAULT_VALUE: String = "default"

        /** Capa predeterminada del proyecto. */
        val DEFAULT: LayerId = LayerId(DEFAULT_VALUE)

        fun generate(): LayerId = LayerId(UUID.randomUUID().toString())
    }
}
