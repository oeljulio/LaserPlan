package com.personal.laserplan.geometry

import java.util.UUID

/**
 * Identificador estable de un material del proyecto.
 */
@JvmInline
value class MaterialId(val value: String) {
    companion object {
        fun generate(): MaterialId = MaterialId(UUID.randomUUID().toString())
    }
}

/**
 * Trama básica de representación de un material.
 */
enum class MaterialPattern {
    NONE,
    SOLID,
    DIAGONAL_HATCH,
    CROSS_HATCH,
    DOTS
}

/**
 * Material arquitectónico de alcance práctico.
 *
 * - [id]: identidad estable e inmutable.
 * - [name]: nombre visible no vacío.
 * - [category]: etiqueta práctica de agrupación no vacía (no es una
 *   clasificación BIM normalizada).
 * - [colorArgb]: color de representación ARGB de 32 bits.
 * - [pattern]: trama básica de representación.
 *
 * No contiene cálculos estructurales, térmicos ni cantidades derivadas.
 */
data class MaterialElement(
    val id: MaterialId,
    val name: String,
    val category: String,
    val colorArgb: Long = DEFAULT_COLOR_ARGB,
    val pattern: MaterialPattern = MaterialPattern.NONE
) {
    init {
        require(id.value.isNotBlank()) {
            "El identificador del material no puede estar vacío"
        }
        require(name.isNotBlank()) {
            "El nombre del material no puede estar vacío"
        }
        require(category.isNotBlank()) {
            "La categoría del material no puede estar vacía"
        }
        require(colorArgb in 0L..0xFFFF_FFFFL) {
            "El color del material debe ser ARGB de 32 bits: $colorArgb"
        }
    }

    companion object {
        const val DEFAULT_COLOR_ARGB: Long = 0xFF8D6E63L
        const val DEFAULT_CATEGORY: String = "General"
    }
}
