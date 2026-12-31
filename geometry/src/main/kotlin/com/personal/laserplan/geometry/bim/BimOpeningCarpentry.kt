package com.personal.laserplan.geometry.bim

/** Parte de una carpintería cortada por el plano de planta. */
enum class BimCarpentryPart { FRAME, SASH, LEAF, GLASS, SHUTTER }

/**
 * Rectángulo cortado: de [fromMm] a [toMm] a lo largo del muro, desde el inicio
 * del hueco, y de [nearMm] a [farMm] a la izquierda del eje.
 */
data class BimCarpentryPiece(
    val part: BimCarpentryPart,
    val fromMm: Double,
    val toMm: Double,
    val nearMm: Double,
    val farMm: Double
)

/**
 * Corte en planta de la carpintería cerrada, tal como está colocada en el muro.
 * No incluye símbolos de apertura.
 */
object BimOpeningCarpentry {
    /** Posición del cerco en el grosor: caras exterior e interior respecto al eje. */
    fun frameSides(style: BimOpeningStyle, wall: BimWall): Pair<Double, Double> {
        val exterior = if (wall.flipped) -1.0 else 1.0
        val half = wall.thicknessMm / 2.0
        val depth = style.frameDepthMm ?: return exterior * half to -exterior * half
        val outer = half - style.setbackMm
        return exterior * outer to exterior * (outer - depth)
    }

    /** Corte en planta: cerco, hojas y, por fuera, la contraventana. */
    fun pieces(opening: BimOpening, style: BimOpeningStyle, wall: BimWall): List<BimCarpentryPiece> {
        val shutter = style.shutter ?: return joinery(opening, style, wall)
        val (near, far) = BimShutterGeometry.across(wall)
        return joinery(opening, style, wall) + BimShutterGeometry.leafSpans(opening, shutter).map { (from, to) ->
            BimCarpentryPiece(BimCarpentryPart.SHUTTER, from, to, near, far)
        }
    }

    private fun joinery(opening: BimOpening, style: BimOpeningStyle, wall: BimWall): List<BimCarpentryPiece> {
        val (outer, inner) = frameSides(style, wall)
        val width = opening.widthMm
        val frame = style.frameWidthMm
        val result = ArrayList<BimCarpentryPiece>()
        fun piece(part: BimCarpentryPart, from: Double, to: Double, a: Double, b: Double) {
            result += BimCarpentryPiece(part, from, to, minOf(a, b), maxOf(a, b))
        }
        piece(BimCarpentryPart.FRAME, 0.0, frame, outer, inner)
        piece(BimCarpentryPart.FRAME, width - frame, width, outer, inner)

        // Cara del cerco hacia la que abre la hoja, y sentido hacia dentro del cerco.
        val openSide = if (opening.opensRight) minOf(outer, inner) else maxOf(outer, inner)
        val inward = if (opening.opensRight) 1.0 else -1.0
        val middle = (outer + inner) / 2.0
        val thickness = style.leafThicknessMm
        val clear = width - 2 * frame
        val leaf = clear / style.leaves

        if (style.category == BimOpeningType.DOOR) {
            repeat(style.leaves) { index ->
                val from = frame + index * leaf
                when (style.operation) {
                    BimOpeningOperation.SLIDING -> {
                        // Vista: cuelga por fuera del muro y solapa el cerco.
                        val face = if (opening.opensRight) -wall.thicknessMm / 2.0 else wall.thicknessMm / 2.0
                        piece(
                            BimCarpentryPart.LEAF, from - frame, from + leaf + frame,
                            face, face - inward * thickness
                        )
                    }
                    BimOpeningOperation.SLIDING_POCKET ->
                        piece(BimCarpentryPart.LEAF, from, from + leaf, -thickness / 2.0, thickness / 2.0)
                    BimOpeningOperation.FIXED ->
                        piece(
                            BimCarpentryPart.LEAF, from, from + leaf,
                            middle - thickness / 2.0, middle + thickness / 2.0
                        )
                    else -> piece(BimCarpentryPart.LEAF, from, from + leaf, openSide, openSide + inward * thickness)
                }
            }
            return result
        }

        if (style.louvred) {
            val half = BimShutterGeometry.THICKNESS_MM / 2.0
            piece(BimCarpentryPart.SHUTTER, frame, width - frame, middle - half, middle + half)
            return result
        }

        val sash = style.sashWidthMm
        val glass = style.glassThicknessMm
        fun glazed(from: Double, to: Double, center: Double, depth: Double) {
            piece(BimCarpentryPart.SASH, from, from + sash, center - depth / 2.0, center + depth / 2.0)
            piece(BimCarpentryPart.SASH, to - sash, to, center - depth / 2.0, center + depth / 2.0)
            piece(BimCarpentryPart.GLASS, from + sash, to - sash, center - glass / 2.0, center + glass / 2.0)
        }
        when {
            style.operation == BimOpeningOperation.FIXED ->
                piece(BimCarpentryPart.GLASS, frame, width - frame, middle - glass / 2.0, middle + glass / 2.0)
            style.operation == BimOpeningOperation.SLIDING && style.leaves == 2 -> {
                // Dos carriles; las hojas se cruzan el ancho de un perfil.
                val track = kotlin.math.abs(inner - outer) / 2.0
                val toOuter = if (outer > inner) 1.0 else -1.0
                val half = (clear + sash) / 2.0
                glazed(frame, frame + half, middle + toOuter * track / 2.0, track)
                glazed(width - frame - half, width - frame, middle - toOuter * track / 2.0, track)
            }
            else -> repeat(style.leaves) { index ->
                val depth = minOf(thickness, kotlin.math.abs(inner - outer))
                glazed(frame + index * leaf, frame + (index + 1) * leaf, openSide + inward * depth / 2.0, depth)
            }
        }
        return result
    }
}
