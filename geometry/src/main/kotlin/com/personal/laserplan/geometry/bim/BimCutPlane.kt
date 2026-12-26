package com.personal.laserplan.geometry.bim

/** Posición de un elemento respecto al plano de corte horizontal de una planta. */
enum class BimCutRelation {
    /** El plano lo atraviesa: se dibuja cortado. */
    CUT,
    /** Queda entero por encima: se indica en discontinuo. */
    ABOVE,
    /** Queda entero por debajo: se ve desde arriba. */
    BELOW
}

/**
 * Plano de corte de la planta. Es un ajuste de la vista: la altura se mide desde
 * el suelo del nivel y no cambia el modelo.
 */
object BimCutPlane {
    /** Altura inicial habitual de una planta de arquitectura. */
    const val DEFAULT_HEIGHT_MM = 1200.0

    private fun relation(bottomMm: Double, topMm: Double, cutMm: Double) = when {
        topMm <= cutMm -> BimCutRelation.BELOW
        bottomMm > cutMm -> BimCutRelation.ABOVE
        else -> BimCutRelation.CUT
    }

    fun of(wall: BimWall, cutMm: Double): BimCutRelation =
        relation(wall.baseOffsetMm, wall.baseOffsetMm + wall.heightMm, cutMm)

    /** El alféizar se mide desde la base del muro; sin definir cuenta como cero. */
    fun of(opening: BimOpening, wall: BimWall, cutMm: Double): BimCutRelation {
        val bottom = wall.baseOffsetMm + ((opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0)
        return relation(bottom, bottom + opening.heightMm, cutMm)
    }
}
