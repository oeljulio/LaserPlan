package com.personal.laserplan.geometry.bim

/** Símbolo en planta de un elemento: contornos cerrados y líneas sueltas. */
data class BimPlanShape(
    val id: BimBuildingId,
    val outlines: List<List<BimPoint2>>,
    val lines: List<Pair<BimPoint2, BimPoint2>>,
    /** Sección cortada: se rellena. */
    val filled: Boolean,
    /** Está por encima del corte: se traza a rayas. */
    val dashed: Boolean = false
)

/** Pilares, escaleras y huecos vistos en planta. La cubierta no se dibuja. */
object BimPlanShapes {
    fun of(document: BimDocument, levelId: BimLevelId): List<BimPlanShape> {
        val columns = BimStoreys.columnsOn(document, levelId).map {
            BimPlanShape(it.column.id, listOf(it.footprint), emptyList(), true)
        }
        return columns + document.elements().filter { it.levelId == levelId }.mapNotNull { element ->
            when (element) {
                is BimColumn -> null
                is BimStair -> {
                    val steps = BimBuildingGeometry.steps(element)
                    fun centre(ring: List<BimPoint2>) =
                        BimPoint2(ring.sumOf { it.xMm } / ring.size, ring.sumOf { it.yMm } / ring.size)
                    // Línea de marcha, de abajo arriba.
                    val walk = steps.map { centre(it.ring) }
                    BimPlanShape(element.id, steps.map { it.ring }, walk.zipWithNext(), false)
                }
                is BimSlabHole -> {
                    val ring = BimBuildingGeometry.footprint(element)
                    BimPlanShape(element.id, listOf(ring), listOf(ring[0] to ring[2], ring[1] to ring[3]), false)
                }
                is BimRoof -> null
                is BimBeam -> BimPlanShape(
                    element.id, listOf(BimBeams.footprint(document, element)), emptyList(), false, true
                )
            }
        }
    }
}
