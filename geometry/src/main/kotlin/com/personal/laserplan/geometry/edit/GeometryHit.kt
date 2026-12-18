package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.GeometryId

/**
 * Resultado de una prueba de golpe (hit-test) sobre el modelo geométrico.
 *
 * Es un tipo propio del dominio para que los algoritmos de selección no
 * dependan de los tipos de presentación de la aplicación.
 */
sealed interface GeometryHit {
    data object None : GeometryHit
    data class Vertex(val id: GeometryId) : GeometryHit
    data class Wall(val id: GeometryId) : GeometryHit
    data class Opening(val id: GeometryId) : GeometryHit
    data class Room(val id: GeometryId) : GeometryHit
    data class Circle(val id: GeometryId) : GeometryHit
    data class Segment(val id: GeometryId) : GeometryHit
    data class Rectangle(val id: GeometryId) : GeometryHit
    data class Dimension(val id: GeometryId) : GeometryHit
}
