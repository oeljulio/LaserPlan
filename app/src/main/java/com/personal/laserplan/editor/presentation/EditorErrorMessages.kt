package com.personal.laserplan.editor.presentation

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMessage

/**
 * Texto de error listo para presentación y detalle técnico conservado para
 * diagnóstico. El mensaje visible es breve, comprensible y localizable
 * ([EditorMessage]); el detalle conserva el mensaje original o el contexto
 * técnico sin mostrarlo de forma prominente.
 */
data class EditorErrorContent(
    val message: EditorMessage,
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
    val WALL_TOO_SHORT = EditorMessage(R.string.error_wall_too_short)
    val WALL_CLOSE_MIN_THREE = EditorMessage(R.string.error_wall_close_min_three)
    val WALL_OVERLAP = EditorMessage(R.string.error_wall_overlap)
    val WALL_DUPLICATE = EditorMessage(R.string.error_wall_duplicate)
    val WALL_THICKNESS_MISMATCH = EditorMessage(R.string.error_wall_thickness_mismatch)
    val WALL_CROSSES_OPENING = EditorMessage(R.string.error_wall_crosses_opening)
    val WALL_SPLIT_POINT = EditorMessage(R.string.error_wall_split_point)
    val WALL_REVERSE = EditorMessage(R.string.error_wall_reverse)
    val WALL_INTERSECTION = EditorMessage(R.string.error_wall_intersection)
    val WALL_GENERIC = EditorMessage(R.string.error_wall_generic)
    val GENERIC = EditorMessage(R.string.error_generic)
    val INVALID_THICKNESS = EditorMessage(R.string.error_invalid_thickness_positive)
    val INVALID_OPENING_FIT = EditorMessage(R.string.error_invalid_opening_fit)
    val INVALID_WIDTH = EditorMessage(R.string.error_invalid_width_value)
    val INVALID_HEIGHT = EditorMessage(R.string.error_invalid_height_value)
    val INVALID_RADIUS = EditorMessage(R.string.error_invalid_radius_value)
    val INVALID_LENGTH = EditorMessage(R.string.error_invalid_length_value)
    val INVALID_ANGLE = EditorMessage(R.string.error_invalid_angle_value)
    val INVALID_POSITION = EditorMessage(R.string.error_invalid_position_value)
    val DIMENSION_DUPLICATE = EditorMessage(R.string.error_dimension_duplicate)
    val DIMENSION_DEGENERATE = EditorMessage(R.string.error_dimension_degenerate)
    val DIMENSION_ANCHOR = EditorMessage(R.string.error_dimension_anchor)
    val DIMENSION_EXTERIOR = EditorMessage(R.string.error_dimension_exterior)
    val DIMENSION_GENERIC = EditorMessage(R.string.error_dimension_generic)
    val LEVEL_NAME_REQUIRED = EditorMessage(R.string.error_level_name_required)
    val LEVEL_ELEVATION_INVALID = EditorMessage(R.string.error_level_elevation_invalid)
    val LEVEL_HEIGHT_INVALID = EditorMessage(R.string.error_level_height_invalid)
    val LEVEL_DELETE_NOT_EMPTY = EditorMessage(R.string.error_level_delete_not_empty)
    val LEVEL_DELETE_LAST = EditorMessage(R.string.error_level_delete_last)
    val LEVEL_GENERIC = EditorMessage(R.string.error_level_generic)
    val LAYER_NAME_REQUIRED = EditorMessage(R.string.error_layer_name_required)
    val LAYER_COLOR_INVALID = EditorMessage(R.string.error_layer_color_invalid)
    val LAYER_LINE_WIDTH_INVALID = EditorMessage(R.string.error_layer_line_width_invalid)
    val LAYER_DELETE_DEFAULT = EditorMessage(R.string.error_layer_delete_default)
    val LAYER_DELETE_NOT_EMPTY = EditorMessage(R.string.error_layer_delete_not_empty)
    val LAYER_GENERIC = EditorMessage(R.string.error_layer_generic)
    val MATERIAL_NAME_REQUIRED = EditorMessage(R.string.error_material_name_required)
    val MATERIAL_CATEGORY_REQUIRED = EditorMessage(R.string.error_material_category_required)
    val MATERIAL_COLOR_INVALID = EditorMessage(R.string.error_material_color_invalid)
    val MATERIAL_DELETE_NOT_EMPTY = EditorMessage(R.string.error_material_delete_not_empty)
    val MATERIAL_GENERIC = EditorMessage(R.string.error_material_generic)
    val LAYER_LOCKED = EditorMessage(R.string.error_layer_locked)
    val ELEMENT_STYLE_GENERIC = EditorMessage(R.string.error_element_style_generic)
    val OVERLAPPING_OPENINGS = EditorMessage(R.string.error_overlapping_openings)
    val INVALID_FRAME_DEPTH = EditorMessage(R.string.error_invalid_frame_depth)
    val INVALID_DOOR_CONFIG = EditorMessage(R.string.error_invalid_door_config)

    fun fromThrowable(
        error: Throwable,
        fallbackMessage: EditorMessage = GENERIC
    ): EditorErrorContent {
        val raw = error.message.orEmpty()
        val detail = raw.takeIf { it.isNotBlank() }
            ?: error::class.simpleName
        val lower = raw.lowercase()
        val message = when {
            lower.contains("hueco") &&
                (lower.contains("solapa") || lower.contains("contigu")) ->
                OVERLAPPING_OPENINGS
            lower.contains("bisagra") ||
                lower.contains("configuración de puerta") ||
                lower.contains("sentido de giro") ->
                INVALID_DOOR_CONFIG
            lower.contains("profundidad de marco") ||
                lower.contains("marco válido") ||
                lower.contains("marco (framedepthmm") ||
                (lower.contains("marco") && (lower.contains("ventana") || lower.contains("inválid"))) ->
                INVALID_FRAME_DEPTH
            lower.contains("capa") -> when {
                lower.contains("nombre de la capa") && lower.contains("vac") -> LAYER_NAME_REQUIRED
                lower.contains("color de la capa") -> LAYER_COLOR_INVALID
                lower.contains("grosor de la capa") -> LAYER_LINE_WIDTH_INVALID
                lower.contains("capa predeterminada") -> LAYER_DELETE_DEFAULT
                lower.contains("bloqueada") -> LAYER_LOCKED
                lower.contains("eliminar la capa") && lower.contains("elementos") ->
                    LAYER_DELETE_NOT_EMPTY
                else -> LAYER_GENERIC
            }
            lower.contains("material") -> when {
                lower.contains("nombre del material") && lower.contains("vac") ->
                    MATERIAL_NAME_REQUIRED
                lower.contains("categoría del material") -> MATERIAL_CATEGORY_REQUIRED
                lower.contains("color del material") -> MATERIAL_COLOR_INVALID
                lower.contains("eliminar el material") -> MATERIAL_DELETE_NOT_EMPTY
                lower.contains("solo puede asignarse a paredes") -> ELEMENT_STYLE_GENERIC
                else -> MATERIAL_GENERIC
            }
            lower.contains("nivel") -> when {
                lower.contains("nombre del nivel") && lower.contains("vac") -> LEVEL_NAME_REQUIRED
                lower.contains("elevaci") -> LEVEL_ELEVATION_INVALID
                lower.contains("altura del nivel") -> LEVEL_HEIGHT_INVALID
                lower.contains("único nivel") -> LEVEL_DELETE_LAST
                lower.contains("contiene") && lower.contains("elementos") -> LEVEL_DELETE_NOT_EMPTY
                else -> LEVEL_GENERIC
            }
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
