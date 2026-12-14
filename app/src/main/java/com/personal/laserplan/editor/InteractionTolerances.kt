package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryTolerances

/**
 * Tolerancias de interacción de la interfaz.
 *
 * Se expresan explícitamente y se separan de las tolerancias geométricas del
 * dominio ([GeometryTolerances]). El radio táctil de snapping son 24 dp,
 * convertidos a milímetros con la densidad y la escala del viewport para que
 * el enganche sea usable a cualquier zoom sin fusionar puntos lejanos.
 */
object InteractionTolerances {

    /** Radio táctil de snapping en dp (24 dp). */
    const val SNAP_RADIUS_DP: Double = 24.0

    /**
     * Tolerancia heredada de selección en milímetros (F0/F1).
     * La selección táctil se revisará en F2.
     */
    const val HIT_TOLERANCE_MM: Double = 10.0

    /**
     * Tolerancia de snap en milímetros derivada de la escala del viewport y la
     * densidad de pantalla (px por dp). Nunca baja de la tolerancia de
     * identidad geométrica de vértices.
     */
    fun snapToleranceMm(
        scalePxPerMm: Double,
        densityPxPerDp: Double = 1.0
    ): Double {
        val safeScale = scalePxPerMm.coerceAtLeast(Viewport.MIN_SCALE)
        val safeDensity = if (densityPxPerDp.isFinite() && densityPxPerDp > 0.0) {
            densityPxPerDp
        } else {
            1.0
        }
        return maxOf(
            GeometryTolerances.VERTEX_IDENTITY_MM,
            SNAP_RADIUS_DP * safeDensity / safeScale
        )
    }
}
