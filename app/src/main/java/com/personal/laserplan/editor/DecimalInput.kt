package com.personal.laserplan.editor

/**
 * Parser de entrada numérica del editor.
 *
 * Acepta coma o punto como separador decimal y descarta valores no finitos.
 * Devuelve null para texto vacío o inválido.
 */
object DecimalInput {

    fun parse(text: String): Double? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        val normalized = trimmed.replace(',', '.')
        val value = normalized.toDoubleOrNull() ?: return null
        if (!value.isFinite()) return null
        return value
    }
}
