package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.edit.GeometryHit

/**
 * Modo de edición actual.
 */
enum class EditorMode {
    SELECT, WALL, RECTANGLE, CIRCLE, ROOM, DOOR, WINDOW, MEASURE
}

/**
 * Categorías compactas de herramientas de la barra inferior (F2).
 */
enum class ToolCategory(val label: String) {
    DRAWING("Dibujo"),
    ELEMENTS("Elementos"),
    EDITING("Edición"),
    MEASUREMENT("Medición"),
    LISTINGS("Listados")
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
}