package com.personal.laserplan.geometry.bim

/**
 * Las cubiertas de todo el edificio vistas desde arriba: la proyección del modelo y, encima,
 * lo que el 3D no dice (pendientes, limas, sumideros, cotas y medidas).
 */
object BimRoofView {
    /** Por encima de cualquier edificio: así no se corta nada. */
    private const val SKY_MM = 1_000_000.0

    /** Proyección desde arriba de todo, sin terreno ni cimentación. */
    fun plan(document: BimDocument, hidden: Set<String> = emptySet(), scene: BimScene? = null): BimPlanView {
        val lowest = document.levels().minByOrNull { it.elevationMm }!!
        val all = BimPlanViewBuilder.of(document, lowest.id, SKY_MM, scene, hidden + BimVisibility.TERRAIN_ID)
        // Solo lo que se ve desde arriba: ni huecos ni zapatas de la planta de referencia.
        return BimPlanView(all.below, emptyList(), emptyList())
    }

    /** Cota de la planta más baja: lo que sobresale de ella tapa lo de debajo. */
    fun floorMm(document: BimDocument): Double = document.levels().minOf { it.elevationMm }

    /** Anotaciones en mm de modelo; [unit] es lo que mide en el modelo un milímetro de papel. */
    fun notes(
        document: BimDocument, unit: Double, hidden: Set<String> = emptySet(),
        /** Añade los contornos, para cuando no hay proyección debajo. */
        outlines: Boolean = false
    ): List<BimSheetItem> {
        val roofs = document.elements().filterIsInstance<BimRoof>().filter { it.id.value !in hidden }
            .sortedBy { it.id.value }
        val plan = BimRoofPlan.of(document, roofs, null, unit, outlines)
        return plan.lines.map {
            BimSheetPath(
                listOf(it.points), it.closed, if (it.filled) -0x666667 else null, if (it.heavy) 0.25 else 0.13
            )
        } + plan.labels.map { BimSheetText(it.at, it.text, 2.2, true) }
    }
}
