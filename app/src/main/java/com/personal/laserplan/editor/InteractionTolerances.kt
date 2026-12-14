package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryTolerances

/**
 * Tolerancias de interacción de la interfaz.
 *
 * Se expresan explícitamente y se separan de las tolerancias geométricas del
 * dominio ([GeometryTolerances]). Las tolerancias de snap se derivan de píxeles
 * de pantalla para que el enganche sea usable a cualquier zoom sin fusionar
 * puntos lejanos en el mundo.
 */
object InteractionTolerances {

    /** Radio táctil (en píxeles) para enganchar un vértice al dibujar. */
    const val SNAP_RADIUS_PX: Double = 10.0

    /**
     * Tolerancia de selección en milímetros.
     *
     * Se conserva el valor heredado de Fase 7 para no alterar el
     * comportamiento en F0; su migración a tolerancia en pantalla se
     * planifica para F1 junto con el nuevo motor de snapping.
     */
    const val HIT_TOLERANCE_MM: Double = 10.0

    /**
     * Tolerancia de snap en milímetros derivada de la escala del viewport.
     * Nunca baja de la tolerancia de identidad geométrica de vértices.
     */
    fun snapToleranceMm(scalePxPerMm: Double): Double {
        val safeScale = scalePxPerMm.coerceAtLeast(Viewport.MIN_SCALE)
        return maxOf(GeometryTolerances.VERTEX_IDENTITY_MM, SNAP_RADIUS_PX / safeScale)
    }
}
