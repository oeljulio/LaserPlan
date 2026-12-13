package com.personal.laserplan.geometry

/**
 * Identificador de una capa organizativa del dibujo.
 *
 * Las capas permiten agrupar elementos y controlar su visibilidad de forma
 * independiente de su geometría.
 */
@JvmInline
value class LayerId(val value: String)
