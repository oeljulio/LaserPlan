package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry

/**
 * Cotas de obra. La cota de una planta es su piso terminado; la de estructura se
 * deduce de las capas que el tipo de forjado tiene por encima de su primera capa
 * resistente y no se guarda.
 */
object BimFloors {
    /** Descenso máximo admitido de un muro hasta su forjado. */
    private const val MAX_DROP_MM = 600.0

    /** Espesor de acabados de [slab]; 0 si su tipo no tiene capas o ninguna es resistente. */
    fun finishMm(document: BimDocument, slab: BimSlab): Double =
        slab.thicknessMm - BimStoreys.resistantRange(document, slab.typeId, slab.thicknessMm).second

    /** Cota de la cara superior resistente de [slab]. */
    fun structureTopMm(document: BimDocument, slab: BimSlab): Double =
        document.level(slab.levelId)!!.elevationMm + slab.topOffsetMm - finishMm(document, slab)

    /**
     * Cuánto baja [wall] desde su base hasta la estructura del forjado que tiene
     * debajo. Es 0 si arranca del piso terminado, si tiene desfase de base propio
     * o si no hay forjado. [shells] son los contornos de su planta.
     */
    fun wallDropMm(document: BimDocument, wall: BimWall, shells: List<List<BimPoint2>>): Double {
        if (!wall.onStructure || wall.baseOffsetMm != 0.0) return 0.0
        val level = document.level(wall.levelId) ?: return 0.0
        // Un casetón apoya en la cubierta, no en un forjado.
        if (BimStoreys.wallBase(document, wall) != level.elevationMm) return 0.0
        val a = document.node(wall.startNodeId)?.position ?: return 0.0
        val b = document.node(wall.endNodeId)?.position ?: return 0.0
        val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
        val slab = document.slabs().filter { it.levelId == wall.levelId }.firstOrNull { slab ->
            val ring = slab.outline.ifEmpty { BimRoomGeometry.shellAt(shells, slab.location).orEmpty() }
            ring.isNotEmpty() && BimRoomGeometry.shellAt(listOf(ring), middle) != null
        } ?: return level.foundation?.sanitary
            ?.takeIf { sanitary ->
                BimRoomGeometry.shellAt(shells, middle) != null &&
                    level.foundation.strips.none { it.wallId == wall.id } && sanitary.finishMm <= MAX_DROP_MM
            }?.finishMm ?: 0.0
        val drop = finishMm(document, slab) - slab.topOffsetMm
        return if (drop > 0.0 && drop <= MAX_DROP_MM) drop else 0.0
    }

    /** Una fila del cuadro de niveles; las de cubierta no tienen [levelId] y no se editan. */
    data class Row(
        val name: String,
        val finishedMm: Double,
        /** Cotas de estructura distintas de la planta, de mayor a menor. */
        val structureMm: List<Double>,
        val levelId: BimLevelId? = null,
        /** De piso terminado a piso terminado de la planta superior. */
        val storeyMm: Double? = null,
        /** Hasta la cara inferior del forjado superior, sin falso techo. */
        val clearMm: Double? = null,
        /** Si ningún forjado de la planta tiene capas de acabado. */
        val bare: Boolean = false
    )

    /** Plantas y cotas de cubierta, de arriba abajo. */
    fun table(document: BimDocument): List<Row> {
        val rows = ArrayList<Row>()
        val levels = document.levels().sortedBy { it.elevationMm }
        levels.forEachIndexed { index, level ->
            val slabs = document.slabs().filter { it.levelId == level.id }
            val structure = slabs.map { structureTopMm(document, it) }.distinct().sortedDescending()
            val next = levels.getOrNull(index + 1)
            val ceiling = next?.let { upper ->
                document.slabs().filter { it.levelId == upper.id }
                    .minOfOrNull { upper.elevationMm + it.topOffsetMm - it.thicknessMm } ?: upper.elevationMm
            }
            rows += Row(
                level.name, level.elevationMm, structure.ifEmpty { listOf(level.elevationMm) }, level.id,
                next?.let { it.elevationMm - level.elevationMm }, ceiling?.let { it - level.elevationMm },
                slabs.none { finishMm(document, it) > 0.0 }
            )
        }
        document.elements().filterIsInstance<BimRoof>().forEach { roof ->
            val level = document.level(roof.levelId) ?: return@forEach
            val support = level.elevationMm + roof.baseOffsetMm
            val vertical = roof.thicknessMm * BimBuildingGeometry.verticalFactor(roof)
            if (roof.form == BimRoofForm.FLAT) {
                val depth = BimStoreys.resistantRange(document, roof.typeId, vertical).second
                rows += Row("Azotea · " + roof.name, support + vertical, listOf(support + depth))
            } else {
                rows += Row("Alero · " + roof.name, support, listOf(support))
                val ring = roof.outline.ifEmpty {
                    BimRoomGeometry.shellAt(BimStoreys.shells(document, level.id), roof.location).orEmpty()
                }
                if (ring.isEmpty()) return@forEach
                val rise = runCatching { BimBuildingGeometry.faces(roof, ring) }.getOrNull()
                    ?.flatMap { face -> face.ring.map(face.heightAt) }?.maxOrNull() ?: return@forEach
                rows += Row("Cumbrera · " + roof.name, support + rise + vertical, listOf(support + rise))
            }
        }
        return rows.sortedByDescending { it.finishedMm }
    }

    /** Cota con signo en metros, como en un plano: +3,00, ±0,00, −0,10. */
    fun label(mm: Double): String {
        val value = Math.round(kotlin.math.abs(mm) / 10.0)
        val sign = if (value == 0L) "±" else if (mm > 0) "+" else "−"
        return sign + (value / 100) + "," + (value % 100).toString().padStart(2, '0')
    }
}
