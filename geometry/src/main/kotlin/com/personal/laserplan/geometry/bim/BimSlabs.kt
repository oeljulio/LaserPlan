package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry

/** Forjados definidos por un punto: su contorno se deduce de los muros. */
object BimSlabCommands {
    const val DEFAULT_THICKNESS_MM = 300.0

    /** Forjado existente cuyo punto está dentro de [ring]. */
    fun slabIn(document: BimDocument, levelId: BimLevelId, ring: List<BimPoint2>): BimSlab? =
        document.slabs().firstOrNull {
            it.levelId == levelId && BimRoomGeometry.shellAt(listOf(ring), it.location) != null
        }

    /** Crea un forjado bajo el edificio que contiene [point]. */
    fun create(
        document: BimDocument, levelId: BimLevelId, shells: List<List<BimPoint2>>, point: BimPoint2,
        thicknessMm: Double
    ): BimSlab {
        val ring = BimRoomGeometry.shellAt(shells, point)
            ?: throw BimModelException("Toca dentro de un espacio cerrado por muros.")
        slabIn(document, levelId, ring)?.let { throw BimModelException("Ahí ya está «" + it.name + "».") }
        val used = document.slabs().map { it.name }.toSet()
        val name = generateSequence(1) { it + 1 }.map { "Forjado $it" }.first { it !in used }
        return BimSlab(BimSlabId.generate(), name, levelId, point, thicknessMm)
    }
}
