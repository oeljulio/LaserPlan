package com.personal.laserplan.geometry.bim

/**
 * Contraventana abatible de lamas fijas, puesta por fuera del hueco.
 *
 * [leafWidthMm] nulo reparte el ancho del hueco entre las hojas; si es mayor,
 * el sobrante solapa la fachada por igual a los dos lados. Abierta, cada hoja
 * queda abatida 180° contra la fachada, junto al hueco. Con una sola hoja la
 * bisagra la da [BimOpening.hingeAtEnd].
 */
data class BimShutter(val leaves: Int, val open: Boolean = true, val leafWidthMm: Double? = null) {
    /** Ancho de cada hoja en un hueco de [holeMm]. */
    fun leafWidth(holeMm: Double): Double = leafWidthMm ?: (holeMm / leaves)
}

/**
 * Prisma de una carpintería: de [fromMm] a [toMm] a lo largo del muro desde el
 * inicio del hueco, de [nearMm] a [farMm] a la izquierda del eje y de
 * [bottomMm] a [topMm] sobre la base del hueco.
 */
data class BimCarpentryBox(
    val fromMm: Double,
    val toMm: Double,
    val nearMm: Double,
    val farMm: Double,
    val bottomMm: Double,
    val topMm: Double
)

/** Volumen de las contraventanas y de las hojas de lamas. */
object BimShutterGeometry {
    const val FRAME_MM = 50.0
    const val THICKNESS_MM = 40.0
    const val SLAT_MM = 40.0
    const val SLAT_PITCH_MM = 80.0
    const val SLAT_THICKNESS_MM = 20.0

    /** Tramo que ocupa cada hoja de la contraventana, desde el inicio del hueco. */
    fun leafSpans(opening: BimOpening, shutter: BimShutter): List<Pair<Double, Double>> {
        val hole = opening.widthMm
        val leaf = shutter.leafWidth(hole)
        val overlap = (leaf * shutter.leaves - hole) / 2.0
        return (0 until shutter.leaves).map { index ->
            val atEnd = if (shutter.leaves == 2) index == 1 else opening.hingeAtEnd
            val hinge = if (atEnd) hole + overlap else -overlap
            val inward = if (atEnd) -1.0 else 1.0
            val reach = hinge + inward * leaf * if (shutter.open) -1.0 else 1.0
            minOf(hinge, reach) to maxOf(hinge, reach)
        }
    }

    /** Cara exterior del muro y la que queda un grosor de hoja más afuera. */
    fun across(wall: BimWall): Pair<Double, Double> {
        val exterior = if (wall.flipped) -1.0 else 1.0
        val a = exterior * wall.thicknessMm / 2.0
        val b = a + exterior * THICKNESS_MM
        return minOf(a, b) to maxOf(a, b)
    }

    /** Marco y lamas de una hoja; las lamas quedan remetidas respecto al marco. */
    fun louvredPanel(
        from: Double, to: Double, near: Double, far: Double, bottom: Double, top: Double
    ): List<BimCarpentryBox> {
        if (to - from <= 2 * FRAME_MM || top - bottom <= 2 * FRAME_MM) {
            return listOf(BimCarpentryBox(from, to, near, far, bottom, top))
        }
        val result = ArrayList<BimCarpentryBox>()
        result += BimCarpentryBox(from, from + FRAME_MM, near, far, bottom, top)
        result += BimCarpentryBox(to - FRAME_MM, to, near, far, bottom, top)
        result += BimCarpentryBox(from + FRAME_MM, to - FRAME_MM, near, far, bottom, bottom + FRAME_MM)
        result += BimCarpentryBox(from + FRAME_MM, to - FRAME_MM, near, far, top - FRAME_MM, top)
        val middle = (near + far) / 2.0
        val half = minOf(SLAT_THICKNESS_MM, far - near) / 2.0
        var z = bottom + FRAME_MM + (SLAT_PITCH_MM - SLAT_MM)
        while (z + SLAT_MM <= top - FRAME_MM - 1.0) {
            result += BimCarpentryBox(from + FRAME_MM, to - FRAME_MM, middle - half, middle + half, z, z + SLAT_MM)
            z += SLAT_PITCH_MM
        }
        return result
    }

    /** Contraventana de un hueco de alto [heightMm]; vacía si su tipo no la lleva. */
    fun shutter(opening: BimOpening, style: BimOpeningStyle, wall: BimWall, heightMm: Double): List<BimCarpentryBox> {
        val shutter = style.shutter ?: return emptyList()
        val (near, far) = across(wall)
        return leafSpans(opening, shutter).flatMap { (from, to) ->
            louvredPanel(from, to, near, far, 0.0, heightMm)
        }
    }

    /**
     * Hojas de lamas de un hueco con [BimOpeningStyle.louvred]: en puertas, cada
     * hoja cerrada; en ventanas, el paño entero centrado en el cerco.
     */
    fun infill(opening: BimOpening, style: BimOpeningStyle, wall: BimWall, heightMm: Double): List<BimCarpentryBox> {
        if (!style.louvred) return emptyList()
        if (style.category == BimOpeningType.DOOR) {
            return BimOpeningCarpentry.pieces(opening, style, wall)
                .filter { it.part == BimCarpentryPart.LEAF }
                .flatMap {
                    louvredPanel(it.fromMm, it.toMm, it.nearMm, it.farMm, 0.0, heightMm - style.frameWidthMm)
                }
        }
        val (outer, inner) = BimOpeningCarpentry.frameSides(style, wall)
        val middle = (outer + inner) / 2.0
        val half = THICKNESS_MM / 2.0
        return louvredPanel(0.0, opening.widthMm, middle - half, middle + half, 0.0, heightMm)
    }
}
