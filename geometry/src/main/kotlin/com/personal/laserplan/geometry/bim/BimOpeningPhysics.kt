package com.personal.laserplan.geometry.bim

/**
 * Marco con su transmitancia en posición vertical y su fila de la tabla 10 del
 * DA DB-HE/1. Valores U del Catálogo de Elementos Constructivos del CTE.
 * [psiDouble] y [psiLowE] son los de separador convencional, en W/(m·K).
 */
enum class BimFrameMaterial(val label: String, val uValue: Double, val psiDouble: Double, val psiLowE: Double) {
    METAL("Metálico sin rotura de puente térmico", 5.7, 0.02, 0.05),
    METAL_BREAK_4("Metálico con rotura 4-12 mm", 4.0, 0.08, 0.11),
    METAL_BREAK_12("Metálico con rotura > 12 mm", 3.2, 0.08, 0.11),
    WOOD_DENSE("Madera 700 kg/m³", 2.2, 0.06, 0.08),
    WOOD_LIGHT("Madera 500 kg/m³", 2.0, 0.06, 0.08),
    PVC_2("PVC dos cámaras", 2.2, 0.06, 0.08),
    PVC_3("PVC tres cámaras", 1.8, 0.06, 0.08)
}

/** Clase de acristalamiento a efectos del puente térmico del borde. */
enum class BimGlazingKind { SINGLE, DOUBLE, LOW_EMISSIVITY }

/** Vidrio vertical del Catálogo de Elementos Constructivos: U y factor solar. */
enum class BimGlazing(val label: String, val uValue: Double, val solarFactor: Double, val kind: BimGlazingKind) {
    SINGLE_4("Sencillo 4 mm", 5.7, 0.85, BimGlazingKind.SINGLE),
    DOUBLE_6("Doble 4-6-4", 3.3, 0.76, BimGlazingKind.DOUBLE),
    DOUBLE_12("Doble 4-12-4", 2.8, 0.76, BimGlazingKind.DOUBLE),
    DOUBLE_15("Doble 4-15-4", 2.7, 0.76, BimGlazingKind.DOUBLE),
    LOW_E_6("Bajo emisivo 4-6-4", 2.6, 0.63, BimGlazingKind.LOW_EMISSIVITY),
    LOW_E_12("Bajo emisivo 4-12-4", 1.8, 0.63, BimGlazingKind.LOW_EMISSIVITY),
    LOW_E_15("Bajo emisivo 4-15-4", 1.6, 0.63, BimGlazingKind.LOW_EMISSIVITY)
}

/** Superficies, borde del vidrio y transmitancia calculada de una ventana. */
data class BimOpeningThermal(
    val glassAreaM2: Double,
    val frameAreaM2: Double,
    val glassPerimeterM: Double,
    val uValue: Double
)

/** Cálculo del hueco conforme al apartado 2.1.4 del DA DB-HE/1, sin capialzado. */
object BimOpeningPhysics {
    /** Límite de U de huecos del DB-HE1 por zona climática de invierno, en W/(m²·K). */
    val openingLimits: Map<String, Double> =
        linkedMapOf("α" to 3.2, "A" to 2.7, "B" to 2.3, "C" to 2.1, "D" to 1.8, "E" to 1.8)

    /** Vidrios de una ventana como ancho y alto, en mm. */
    private fun panes(style: BimOpeningStyle): List<Pair<Double, Double>> {
        val width = style.holeWidthMm - 2 * style.frameWidthMm
        val height = style.holeHeightMm - 2 * style.frameWidthMm
        val sash = style.sashWidthMm
        val pane = when {
            style.operation == BimOpeningOperation.FIXED -> return listOf(width to height)
            style.operation == BimOpeningOperation.SLIDING && style.leaves == 2 -> (width + sash) / 2.0
            else -> width / style.leaves
        }
        return List(style.leaves) { pane - 2 * sash to height - 2 * sash }
    }

    /** Nulo si no es una ventana con marco y vidrio elegidos. */
    fun analyze(style: BimOpeningStyle): BimOpeningThermal? {
        if (style.category != BimOpeningType.WINDOW) return null
        val frame = style.frameMaterial ?: return null
        val glazing = style.glazing ?: return null
        val panes = panes(style)
        if (panes.any { it.first <= 0.0 || it.second <= 0.0 }) return null
        val total = style.holeWidthMm * style.holeHeightMm / 1e6
        val glass = panes.sumOf { it.first * it.second } / 1e6
        val perimeter = panes.sumOf { 2 * (it.first + it.second) } / 1000.0
        val psi = when (glazing.kind) {
            BimGlazingKind.SINGLE -> 0.0
            BimGlazingKind.DOUBLE -> frame.psiDouble
            BimGlazingKind.LOW_EMISSIVITY -> frame.psiLowE
        }
        val u = (glass * glazing.uValue + (total - glass) * frame.uValue + perimeter * psi) / total
        return BimOpeningThermal(glass, total - glass, perimeter, u)
    }

    /** El valor declarado por el fabricante manda sobre el calculado. */
    fun uValue(style: BimOpeningStyle): Double? = style.declaredUValue ?: analyze(style)?.uValue
}

/** Avisos normativos de un hueco; nunca impiden guardar. */
object BimOpeningWarnings {
    /**
     * El límite térmico solo se comprueba en muros de tipo fachada; la
     * accesibilidad y la evacuación, solo en puertas marcadas como tales.
     */
    fun of(document: BimDocument, opening: BimOpening, climateZone: String?): List<String> {
        val style = opening.styleId?.let(document::openingStyle)
        val result = ArrayList<String>()
        val wall = document.wall(opening.hostWallId) ?: return result
        val facade = wall.typeId?.let(document::wallType)?.function == BimWallFunction.FACADE
        val limit = climateZone?.let { BimOpeningPhysics.openingLimits[it] }
        val u = style?.let(BimOpeningPhysics::uValue)
        if (facade && limit != null && u != null && u > limit + 1e-9) {
            result += "U del hueco por encima del límite del DB-HE1 en zona $climateZone ($limit W/m²K)."
        }
        if (opening.type == BimOpeningType.WINDOW) return result

        // Paso libre de una sola hoja, medido en el cerco.
        val clear = when {
            style != null -> style.widthMm
            else -> opening.widthMm
        }
        if (opening.accessible) {
            val swings = style != null && style.operation == BimOpeningOperation.SWING
            if (clear < 800.0 - 1e-9) {
                result += "Accesibilidad: el paso libre en el marco es menor de 800 mm (DB-SUA)."
            } else if (swings && clear - style!!.leafThicknessMm < 780.0 - 1e-9) {
                result += "Accesibilidad: con la hoja abierta el paso es menor de 780 mm (DB-SUA)."
            }
        }
        if (opening.evacuation && opening.type == BimOpeningType.DOOR && (clear < 600.0 - 1e-9 || clear > 1230.0 + 1e-9)) {
            result += "Evacuación: la hoja debe medir entre 600 y 1230 mm (DB-SI)."
        }
        return result
    }
}
