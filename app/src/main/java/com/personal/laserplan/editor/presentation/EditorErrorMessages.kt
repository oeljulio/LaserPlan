package com.personal.laserplan.editor.presentation

/**
 * Texto de error listo para presentación y detalle técnico conservado para
 * diagnóstico. El mensaje visible es breve y comprensible; el detalle conserva
 * el mensaje original o el contexto técnico sin mostrarlo de forma prominente.
 */
data class EditorErrorContent(
    val message: String,
    val detail: String?
)

/**
 * Traduce excepciones de dominio/construcción a mensajes de usuario.
 *
 * No modifica el modelo ni oculta el detalle técnico: la presentación decide
 * cómo mostrarlo. Los patrones se basan en los mensajes emitidos por
 * `:geometry` (InvalidGeometryException/TransactionException) para no acoplar
 * la capa de presentación a tipos internos del motor.
 */
object EditorErrorMessages {
    const val WALL_TOO_SHORT =
        "La pared es demasiado corta. Toque un punto más alejado."
    const val WALL_CLOSE_MIN_THREE =
        "Para cerrar un contorno hacen falta al menos tres paredes."
    const val WALL_OVERLAP = "La pared se solapa con otra existente."
    const val WALL_DUPLICATE = "Ya existe una pared entre esos puntos."
    const val WALL_THICKNESS_MISMATCH = "La pared existente tiene un espesor distinto."
    const val WALL_CROSSES_OPENING = "La pared no puede atravesar un hueco existente."
    const val WALL_SPLIT_POINT =
        "El punto de división debe estar en el interior de la pared."
    const val WALL_REVERSE =
        "No se pudo invertir el eje de la pared. El plano no se modificó."
    const val WALL_INTERSECTION =
        "No se pudo resolver el encuentro con otras paredes. Ajuste el trazado."
    const val WALL_GENERIC = "No se pudo crear la pared. El plano no se modificó."
    const val GENERIC = "No se pudo completar la operación. El plano no se modificó."
    const val INVALID_THICKNESS = "El espesor debe ser mayor que cero."
    const val INVALID_OPENING_FIT = "El hueco no cabe en la pared."
    const val INVALID_WIDTH = "El ancho indicado no es válido."
    const val INVALID_HEIGHT = "La altura indicada no es válida."
    const val INVALID_RADIUS = "El radio indicado no es válido."
    const val INVALID_LENGTH = "La longitud indicada no es válida."
    const val INVALID_ANGLE = "El ángulo indicado no es válido."
    const val INVALID_POSITION = "La posición indicada no es válida."
    const val DIMENSION_DUPLICATE =
        "Ya existe una cota para ese par de anclas y orientación."
    const val DIMENSION_DEGENERATE =
        "La cota sería de longitud cero. Toque dos anclas distintas."
    const val DIMENSION_ANCHOR =
        "No se pudo acotar: el ancla seleccionada no es válida."
    const val DIMENSION_EXTERIOR =
        "No se encontró un contorno exterior cerrado simple para acotar."
    const val DIMENSION_GENERIC =
        "No se pudo completar la operación con la cota. El plano no se modificó."

    fun fromThrowable(
        error: Throwable,
        fallbackMessage: String = GENERIC
    ): EditorErrorContent {
        val raw = error.message.orEmpty()
        val detail = raw.takeIf { it.isNotBlank() }
            ?: error::class.simpleName
        val lower = raw.lowercase()
        val message = when {
            lower.contains("cota") || lower.contains("acotaci") -> when {
                lower.contains("duplicad") || lower.contains("ya existe una cota") ->
                    DIMENSION_DUPLICATE
                lower.contains("exterior") || lower.contains("contorno") ->
                    DIMENSION_EXTERIOR
                lower.contains("degenerad") || lower.contains("longitud cero") ->
                    DIMENSION_DEGENERATE
                lower.contains("ancla") ||
                    lower.contains("no válida") ||
                    lower.contains("no es resol") -> DIMENSION_ANCHOR
                else -> DIMENSION_GENERIC
            }
            lower.contains("atraviesa") && lower.contains("hueco") ->
                WALL_CROSSES_OPENING
            lower.contains("invertir la pared") ||
                lower.contains("invertir el eje") -> WALL_REVERSE
            lower.contains("punto de división") ||
                lower.contains("posición de división") ||
                lower.contains("no se puede dividir") -> WALL_SPLIT_POINT
            lower.contains("espesor incompatible") ||
                lower.contains("espesor distinto") -> WALL_THICKNESS_MISMATCH
            lower.contains("espesor debe ser positivo") -> INVALID_THICKNESS
            lower.contains("tolerancia de vértices") ||
                lower.contains("tolerancia de snap") ||
                lower.contains("longitud de la pared debe ser mayor") ||
                lower.contains("demasiado corto") ||
                lower.contains("longitud no válida") -> WALL_TOO_SHORT
            lower.contains("ya existe una pared") -> WALL_DUPLICATE
            lower.contains("solapa") -> WALL_OVERLAP
            lower.contains("intersecci") ||
                lower.contains("vértice de intersección") ||
                lower.contains("ancla") ||
                lower.contains("subdivisión") -> WALL_INTERSECTION
            lower.contains("hueco") && (
                lower.contains("excede") ||
                    lower.contains("fuera de") ||
                    lower.contains("no cabe")
                ) -> INVALID_OPENING_FIT
            lower.contains("ancho") && (
                lower.contains("positivo") ||
                    lower.contains("inválido") ||
                    lower.contains("no es válido")
                ) -> INVALID_WIDTH
            lower.contains("altura") || lower.contains("alto") -> INVALID_HEIGHT
            lower.contains("radio") -> INVALID_RADIUS
            lower.contains("longitud") -> INVALID_LENGTH
            lower.contains("ángulo") -> INVALID_ANGLE
            lower.contains("posición") || lower.contains("coordenadas") ->
                INVALID_POSITION
            else -> fallbackMessage
        }
        return EditorErrorContent(message = message, detail = detail)
    }
}
