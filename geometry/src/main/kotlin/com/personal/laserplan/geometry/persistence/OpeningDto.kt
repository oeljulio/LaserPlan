package com.personal.laserplan.geometry.persistence

/**
 * DTO para un hueco en una pared.
 *
 * Un hueco atraviesa todo el espesor de la pared y está anclado a una cara.
 * El placement se recalcula durante la deserialización usando PlanGeometry.openingSpan().
 */
data class OpeningDto(
    val id: String,
    val wallId: String,
    val type: String,           // Nombre exacto del enum OpeningType: DOOR, WINDOW, PASSAGE
    val offsetFromStartMm: Double,
    val widthMm: Double,
    val heightMm: Double,
    val referenceFace: String,  // Nombre exacto de WallFace: LEFT, RIGHT
    val layerId: String? = null,
    val visible: Boolean = true,
    val levelId: String = "default",
    val materialId: String? = null,
    /** v4: profundidad de marco de ventana en mm; null para ventanas legacy. */
    val frameDepthMm: Double? = null,
    /** v5: bisagra de puerta (START/END); ambos campos nulos si no es DOOR. */
    val doorHinge: String? = null,
    /** v5: sentido de giro de puerta (LEFT/RIGHT); ambos campos nulos si no es DOOR. */
    val doorSwing: String? = null
)