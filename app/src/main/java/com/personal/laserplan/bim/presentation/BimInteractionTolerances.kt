package com.personal.laserplan.bim.presentation

/**
 * Tolerancias de interacción del editor BIM expresadas en dp de pantalla.
 *
 * No son tolerancias geométricas ni fusionan vértices: solo permiten identificar
 * el vértice cuyo marcador ha tocado el usuario y reutilizar su identidad exacta.
 */
object BimInteractionTolerances {
    const val VERTEX_PICK_RADIUS_DP: Float = 24f
}
