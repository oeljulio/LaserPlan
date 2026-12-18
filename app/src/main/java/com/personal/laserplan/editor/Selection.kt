package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.edit.GeometryHit

/**
 * Modo de edición legado de ejecución de las herramientas de lienzo.
 *
 * La navegación se define en el catálogo declarativo
 * (`editor.navigation.EditorToolCatalog`); este enum se conserva como detalle
 * de ejecución de los gestos existentes y para compatibilidad con el editor.
 *
 * - `RECTANGLE` conserva la semántica histórica de pared rectangular
 *   (crea `WallElement` reales con reutilización topológica).
 * - `GEOMETRY_RECTANGLE` es la primitiva geométrica independiente de Dibujar:
 *   nunca crea paredes.
 */
enum class EditorMode {
    SELECT, WALL, RECTANGLE, GEOMETRY_RECTANGLE, LINE, CIRCLE,
    ROOM, DOOR, WINDOW, MEASURE, DIMENSION_LINEAR, DIMENSION_ALIGNED
}

/**
 * Indica si el modo corresponde a una modalidad de acotación arquitectónica.
 */
fun EditorMode.isDimensionMode(): Boolean =
    this == EditorMode.DIMENSION_LINEAR || this == EditorMode.DIMENSION_ALIGNED

/**
 * Categorías fijas de la barra inferior, en orden funcional obligatorio.
 *
 * Es la única fuente de categorías; el catálogo de herramientas las referencia
 * y la UI no debe declarar categorías propias.
 */
enum class ToolCategory(val label: EditorMessage) {
    EDIT(EditorMessage(R.string.category_edit)),
    BUILD(EditorMessage(R.string.category_build)),
    MEASURE(EditorMessage(R.string.category_measure)),
    DRAWING(EditorMessage(R.string.category_drawing)),
    LISTINGS(EditorMessage(R.string.category_listings))
}

/**
 * Estado de selección en el editor.
 */
sealed interface Selection {
    /**
     * No hay nada seleccionado.
     */
    data object None : Selection

    /**
     * Un vértice está seleccionado.
     */
    data class Vertex(val id: GeometryId) : Selection

    /**
     * Una pared está seleccionada.
     */
    data class Wall(val id: GeometryId) : Selection

    /**
     * Un hueco está seleccionado.
     */
    data class Opening(val id: GeometryId) : Selection

    /**
     * Una habitación está seleccionada.
     */
    data class Room(val id: GeometryId) : Selection

    /**
     * Un círculo no topológico está seleccionado.
     */
    data class Circle(val id: GeometryId) : Selection

    /**
     * Un segmento geométrico independiente está seleccionado.
     */
    data class Segment(val id: GeometryId) : Selection

    /**
     * Un rectángulo geométrico independiente está seleccionado.
     */
    data class Rectangle(val id: GeometryId) : Selection

    /**
     * Una cota arquitectónica está seleccionada.
     */
    data class Dimension(val id: GeometryId) : Selection
}

/**
 * Convierte el resultado geométrico de un hit-test en selección de editor.
 */
fun GeometryHit.toSelection(): Selection = when (this) {
    GeometryHit.None -> Selection.None
    is GeometryHit.Vertex -> Selection.Vertex(id)
    is GeometryHit.Wall -> Selection.Wall(id)
    is GeometryHit.Opening -> Selection.Opening(id)
    is GeometryHit.Room -> Selection.Room(id)
    is GeometryHit.Circle -> Selection.Circle(id)
    is GeometryHit.Segment -> Selection.Segment(id)
    is GeometryHit.Rectangle -> Selection.Rectangle(id)
    is GeometryHit.Dimension -> Selection.Dimension(id)
}