package com.personal.laserplan.geometry.bim

/** Símbolo en planta de un elemento: contornos cerrados y líneas sueltas. */
data class BimPlanShape(
    val id: BimBuildingId,
    val outlines: List<List<BimPoint2>>,
    val lines: List<Pair<BimPoint2, BimPoint2>>,
    /** Sección cortada: se rellena. */
    val filled: Boolean
)

/** Símbolos del plano normativo: pilares, escaleras y huecos de forjado. */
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
                // La cubierta no se dibuja y las vigas van en el plano de estructura.
                is BimRoof, is BimBeam -> null
                is BimDrainage -> BimPlanShape(element.id, BimElementPlacement.rings(element), emptyList(), false)
                is BimRailing -> {
                    val stair = element.stairId?.let { document.element(it) as? BimStair }
                    val strips = BimMetalwork.runs(element, stair).filter { it.length >= 1.0 }
                        .map { it.box(0.0, it.length, 0.0, maxOf(element.railMm, element.barMm)) }
                    BimPlanShape(element.id, strips, emptyList(), false)
                }
                is BimGate -> BimPlanShape(
                    element.id, BimElementPlacement.rings(element), BimMetalwork.swings(element), false
                )
            }
        }
    }
}
