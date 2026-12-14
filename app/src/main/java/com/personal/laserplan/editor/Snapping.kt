package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D

/**
 * Utilidades para snapping (encaje) de puntos en el plano.
 */
object Snapping {

    /**
     * Alinea un punto a la cuadrícula.
     */
    fun snapToGrid(point: Point2D, gridMm: Double): Point2D {
        if (gridMm <= 0) return point
        val snappedX = (point.x / gridMm).roundToNearest() * gridMm
        val snappedY = (point.y / gridMm).roundToNearest() * gridMm
        return Point2D(snappedX, snappedY)
    }

    /**
     * Busca un vértice cercano al punto dado.
     * Devuelve el vértice más cercano dentro de la tolerancia.
     * En caso de empate, se elige el de ID menor (determinismo).
     */
    fun snapToVertex(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): Point2D? {
        val snapshot = model.snapshot()
        val vertices = snapshot.values
            .filterIsInstance<com.personal.laserplan.geometry.VertexElement>()

        val candidates = vertices.filter { 
            it.position.distanceTo(point) <= toleranceMm 
        }

        val nearest = candidates.minWithOrNull(
            compareBy<com.personal.laserplan.geometry.VertexElement>(
                { it.position.distanceTo(point) },
                { it.id.value }
            )
        ) ?: return null

        return nearest.position
    }

    /**
     * Aplica snapping: prioridad vértice > rejilla > punto original.
     */
    fun snap(
        model: GeometryModel,
        point: Point2D,
        gridMm: Double,
        gridEnabled: Boolean,
        vertexToleranceMm: Double
    ): Point2D {
        // Prioridad vértice
        val vertexSnap = snapToVertex(model, point, vertexToleranceMm)
        if (vertexSnap != null) return vertexSnap

        // Prioridad rejilla
        if (gridEnabled) return snapToGrid(point, gridMm)

        // Sin snapping
        return point
    }

    /**
     * Redondea al entero más cercano.
     */
    private fun Double.roundToNearest(): Double {
        return kotlin.math.round(this)
    }
}