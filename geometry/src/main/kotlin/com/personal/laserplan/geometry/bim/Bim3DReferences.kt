package com.personal.laserplan.geometry.bim

/** Línea de referencia de la vista 3D: un eje de replanteo o el contorno de un nivel. */
data class BimReferenceLine(val label: String, val points: List<BimPoint3>, val closed: Boolean)

/** Ejes y niveles que se pueden dibujar sobre la vista 3D. No son parte del edificio. */
object Bim3DReferences {
    private const val MARGIN_MM = 1000.0

    /**
     * Ejes, a la altura de la planta [levelId]; si esa planta está oculta, a la de la más baja
     * que se vea.
     */
    fun axes(document: BimDocument, levelId: BimLevelId, hiddenLevels: Set<String>): List<BimReferenceLine> {
        val level = document.level(levelId)?.takeIf { it.id.value !in hiddenLevels }
            ?: document.levels().filter { it.id.value !in hiddenLevels }.minByOrNull { it.elevationMm }
            ?: return emptyList()
        return BimGridCommands.lines(document).map {
            BimReferenceLine(
                it.label,
                listOf(
                    BimPoint3(it.start.xMm, it.start.yMm, level.elevationMm),
                    BimPoint3(it.end.xMm, it.end.yMm, level.elevationMm)
                ),
                closed = false
            )
        }
    }

    /** Un rectángulo a la cota de cada planta visible, alrededor de [minimum] y [maximum]. */
    fun levels(
        document: BimDocument, minimum: BimPoint3, maximum: BimPoint3, hiddenLevels: Set<String>
    ): List<BimReferenceLine> {
        val west = minimum.xMm - MARGIN_MM
        val east = maximum.xMm + MARGIN_MM
        val south = minimum.yMm - MARGIN_MM
        val north = maximum.yMm + MARGIN_MM
        return document.levels().filter { it.id.value !in hiddenLevels }.map { level ->
            val z = level.elevationMm
            val metres = String.format(java.util.Locale("es"), "%+.2f", z / 1000.0)
            BimReferenceLine(
                level.name + "  " + metres,
                listOf(
                    BimPoint3(west, south, z), BimPoint3(east, south, z),
                    BimPoint3(east, north, z), BimPoint3(west, north, z)
                ),
                closed = true
            )
        }
    }
}
