package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry

/**
 * Relación entre plantas. La cota de una planta es la cara superior de su
 * forjado, que crece hacia abajo. Un muro o pilar sin altura fija llega hasta
 * la planta superior cuando queda debajo de ella; si no, conserva su altura.
 */
object BimStoreys {
    /** Espesor máximo de acabado que se descuenta para hallar la cara resistente. */
    private const val FINISH_REACH_MM = 600.0

    /**
     * Pilar con su base y remate absolutos. Las capas resistentes que cruza se
     * le descuentan al dibujarlo: ahí el forjado pasa continuo.
     */
    data class ColumnSpan(
        val column: BimColumn, val footprint: List<BimPoint2>, val base: Double, val top: Double,
        /** Cara inferior de lo que lo cubre: los zunchos que llegan hasta ella pasan por encima. */
        val under: Double = top
    )

    /** Forjado o cubierta que remata un pilar: cara inferior, cara resistente y acabado. */
    /** [untyped]: forjado sin tipo, que para una viga es resistente en todo su canto. */
    private data class Cover(
        val bottom: Double, val structure: Double, val top: Double, val untyped: Boolean = false
    )

    /**
     * Cotas, desde la cara inferior, entre las que está la parte resistente. Sin
     * tipo o sin capa resistente, todo el espesor.
     */
    fun resistantRange(document: BimDocument, typeId: BimSlabTypeId?, thickness: Double): Pair<Double, Double> {
        val layers = typeId?.let(document::slabType)?.layers ?: return 0.0 to thickness
        val first = layers.indexOfFirst { it.isResistant }
        if (first < 0) return 0.0 to thickness
        val last = layers.indexOfLast { it.isResistant }
        val high = thickness - layers.take(first).sumOf { it.thicknessMm }
        val low = thickness - layers.take(last + 1).sumOf { it.thicknessMm }
        return low.coerceIn(0.0, thickness) to high.coerceIn(0.0, thickness)
    }

    /** Altura sobre la cara inferior a la que se ancla un pilar que termina. */
    private fun structuralDepth(document: BimDocument, typeId: BimSlabTypeId?, thickness: Double): Double {
        if (typeId?.let(document::slabType)?.layers?.none { it.isResistant } != false) return 0.0
        return resistantRange(document, typeId, thickness).second
    }

    /** Lo que cubre la cabeza del pilar; nulo si encima sigue otro pilar o no hay nada. */
    private fun coverOf(
        document: BimDocument, level: BimLevel, column: BimColumn, shellsOf: (BimLevelId) -> List<List<BimPoint2>>
    ): Cover? {
        val at = column.location
        val next = next(document, level)
        if (next != null) {
            if (stacked(document, next, column)) return null
            val slab = document.slabs().filter { it.levelId == next.id }.firstOrNull { slab ->
                val ring = slab.outline.ifEmpty {
                    BimRoomGeometry.shellAt(shellsOf(next.id), slab.location).orEmpty()
                }
                ring.isNotEmpty() && BimRoomGeometry.shellAt(listOf(ring), at) != null
            }
            if (slab != null) {
                val top = next.elevationMm + slab.topOffsetMm
                val bottom = top - slab.thicknessMm
                return Cover(
                    bottom, bottom + structuralDepth(document, slab.typeId, slab.thicknessMm), top, slab.typeId == null
                )
            }
        }
        val roof = document.elements().filterIsInstance<BimRoof>().filter { it.levelId == level.id }
            .firstOrNull { roof ->
                val ring = roof.outline.ifEmpty {
                    BimRoomGeometry.shellAt(shellsOf(level.id), roof.location).orEmpty()
                }
                ring.isNotEmpty() && BimRoomGeometry.shellAt(listOf(ring), at) != null
            } ?: return null
        val support = level.elevationMm + roof.baseOffsetMm
        val depth = if (roof.form != BimRoofForm.FLAT) 0.0
            else structuralDepth(document, roof.typeId, roof.thicknessMm)
        return Cover(support, support + depth, support + roof.thicknessMm)
    }

    /** Cara inferior del forjado con tipo de [level] bajo [at]; nulo si no lo hay. */
    private fun floorSoffit(
        document: BimDocument, level: BimLevel, at: BimPoint2, shellsOf: (BimLevelId) -> List<List<BimPoint2>>
    ): Double? = document.slabs().filter { it.levelId == level.id && it.typeId != null }.firstOrNull { slab ->
        val ring = slab.outline.ifEmpty { BimRoomGeometry.shellAt(shellsOf(level.id), slab.location).orEmpty() }
        ring.isNotEmpty() && BimRoomGeometry.shellAt(listOf(ring), at) != null
    }?.let { level.elevationMm + it.topOffsetMm - it.thicknessMm }

    /**
     * Cara superior resistente del forjado de [level] bajo [at]: allí acaba un pilar y
     * arranca el siguiente, y el acabado los rodea. Nulo si no hay forjado con tipo.
     */
    private fun floorStructure(
        document: BimDocument, level: BimLevel, at: BimPoint2, shellsOf: (BimLevelId) -> List<List<BimPoint2>>
    ): Double? {
        val slab = document.slabs().filter { it.levelId == level.id && it.typeId != null }.firstOrNull { slab ->
            val ring = slab.outline.ifEmpty { BimRoomGeometry.shellAt(shellsOf(level.id), slab.location).orEmpty() }
            ring.isNotEmpty() && BimRoomGeometry.shellAt(listOf(ring), at) != null
        } ?: return level.foundation?.sanitary
            // El forjado sanitario no es un forjado dibujado: su losa queda bajo el suelo.
            ?.takeIf { BimRoomGeometry.shellAt(shellsOf(level.id), at) != null }
            ?.let { level.elevationMm - it.finishMm }
        val bottom = level.elevationMm + slab.topOffsetMm - slab.thicknessMm
        val top = bottom + structuralDepth(document, slab.typeId, slab.thicknessMm)
        // Un forjado lejos de su cota (un altillo) no mueve el arranque.
        return top.takeIf { it >= level.elevationMm - FINISH_REACH_MM && it <= level.elevationMm + 1.0 }
    }

    /** Si [level] tiene un pilar apoyado sobre [column]. */
    private fun stacked(document: BimDocument, level: BimLevel, column: BimColumn): Boolean {
        val reach = maxOf(column.widthMm, column.depthMm) / 2.0
        return document.elements().any {
            it is BimColumn && it.levelId == level.id && it.location.distanceTo(column.location) <= reach
        }
    }

    /** Cara superior de la capa resistente que cubre [at] desde [level]; nulo si no hay nada. */
    fun structureTopAt(document: BimDocument, level: BimLevel, at: BimPoint2): Double? {
        // Un pilar imaginario en ese punto, sin nada apoyado encima.
        val probe = BimColumn(
            BimBuildingId("probe"), "probe", level.id, at, false, 1.0, 1.0, 0.0, 1.0, BimMaterialId("probe")
        )
        // Los pilares siguen acabando bajo un forjado sin tipo; una viga se embebe en él.
        val cover = coverOf(document, level, probe) { shells(document, it) } ?: return null
        return if (cover.untyped) cover.top else cover.structure
    }

    fun next(document: BimDocument, level: BimLevel): BimLevel? =
        document.levels().filter { it.elevationMm > level.elevationMm + 1.0 }.minByOrNull { it.elevationMm }

    /** Contornos exteriores del edificio en una planta. */
    fun shells(document: BimDocument, levelId: BimLevelId): List<List<BimPoint2>> =
        BimLevelGeometry.of(document, levelId).shells

    /** Contornos de la planta que hay encima de [level]; vacío si no hay. */
    fun shellsAbove(document: BimDocument, level: BimLevel): List<List<BimPoint2>> =
        next(document, level)?.let { shells(document, it.id) }.orEmpty()

    /**
     * Cara inferior de lo que cubre [point] desde la planta superior: su forjado
     * o, si no lo tiene, su cota. Nulo si encima no hay edificio.
     */
    private fun above(
        document: BimDocument, level: BimLevel, point: BimPoint2, upper: List<List<BimPoint2>>
    ): Pair<BimLevel, BimSlab?>? {
        val next = next(document, level) ?: return null
        val ring = BimRoomGeometry.shellAt(upper, point) ?: return null
        return next to BimSlabCommands.slabIn(document, next.id, ring)
    }

    /** Remate absoluto de un muro; queda bajo el forjado superior. */
    fun wallTop(document: BimDocument, wall: BimWall, upper: List<List<BimPoint2>>): Double {
        val level = document.level(wall.levelId) ?: return wall.baseOffsetMm + wall.heightMm
        val base = level.elevationMm + wall.baseOffsetMm
        val nominal = base + wall.heightMm
        wall.topLink?.let { return linkedWallTop(document, wall, it, level, upper, nominal) }
        if (wall.fixedHeight) return coveredTop(document, wall, level, upper, nominal) ?: nominal
        val a = document.node(wall.startNodeId)?.position ?: return nominal
        val b = document.node(wall.endNodeId)?.position ?: return nominal
        val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
        val (next, slab) = above(document, level, middle, upper) ?: return nominal
        var top = next.elevationMm + (slab?.let { it.topOffsetMm - it.thicknessMm } ?: 0.0)
        if (slab == null) {
            // Bajo un casetón la cubierta sigue: el muro remata debajo de ella.
            flatRoofAt(document, level, middle)?.let { roof ->
                val support = level.elevationMm + roof.baseOffsetMm
                if (support > base + 1.0 && support < top) top = support
            }
        }
        return if (top > base + 1.0) top else nominal
    }

    /**
     * Cara inferior del forjado o de la cubierta plana que corta a un muro de altura
     * escrita; nulo si no llega a tocarlos. El modelo conserva la altura escrita.
     */
    private fun coveredTop(
        document: BimDocument, wall: BimWall, level: BimLevel, upper: List<List<BimPoint2>>, nominal: Double
    ): Double? {
        val a = document.node(wall.startNodeId)?.position ?: return null
        val b = document.node(wall.endNodeId)?.position ?: return null
        val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
        val over = above(document, level, middle, upper)
        val slab = over?.second
        val under = if (over != null && slab != null) {
            over.first.elevationMm + slab.topOffsetMm - slab.thicknessMm
        } else {
            flatRoofAt(document, level, middle)?.let { level.elevationMm + it.baseOffsetMm } ?: return null
        }
        return under.takeIf { it > level.elevationMm + wall.baseOffsetMm + 1.0 && it < nominal - 1.0 }
    }

    /** Altura a la que queda cortado un muro de altura escrita; nulo si cabe entero. */
    fun trimmedHeight(document: BimDocument, wall: BimWall): Double? {
        if (!wall.fixedHeight || wall.topLink != null) return null
        val level = document.level(wall.levelId) ?: return null
        val base = level.elevationMm + wall.baseOffsetMm
        return coveredTop(document, wall, level, shellsAbove(document, level), base + wall.heightMm)?.let { it - base }
    }

    /** Cubierta plana de [level] que cubre [point]. */
    private fun flatRoofAt(document: BimDocument, level: BimLevel, point: BimPoint2): BimRoof? {
        val roofs = document.elements().filterIsInstance<BimRoof>()
            .filter { it.levelId == level.id && it.form == BimRoofForm.FLAT }
        if (roofs.isEmpty()) return null
        val own by lazy { shells(document, level.id) }
        return roofs.firstOrNull { roof ->
            val ring = roof.outline.ifEmpty { BimRoomGeometry.shellAt(own, roof.location).orEmpty() }
            ring.isNotEmpty() && BimRoomGeometry.shellAt(listOf(ring), point) != null
        }
    }

    /**
     * Arranque absoluto de un muro. El que apoya en una cubierta sin forjado propio
     * (casetón) empieza sobre su cara superior.
     */
    fun wallBase(document: BimDocument, wall: BimWall): Double {
        val level = document.level(wall.levelId) ?: return wall.baseOffsetMm
        val base = level.elevationMm + wall.baseOffsetMm
        if (wall.baseOffsetMm != 0.0) return base
        val below = document.levels().filter { it.elevationMm < level.elevationMm - 1.0 }
            .maxByOrNull { it.elevationMm } ?: return base
        val a = document.node(wall.startNodeId)?.position ?: return base
        val b = document.node(wall.endNodeId)?.position ?: return base
        val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
        val roof = flatRoofAt(document, below, middle) ?: return base
        if (document.slabs().any { it.levelId == level.id }) {
            val ring = BimRoomGeometry.shellAt(shells(document, level.id), middle)
            if (ring != null && BimSlabCommands.slabIn(document, level.id, ring) != null) return base
        }
        val roofTop = below.elevationMm + roof.baseOffsetMm + roof.thicknessMm
        return if (kotlin.math.abs(roofTop - level.elevationMm) <= 600.0) roofTop else base
    }

    /** Remate absoluto de un pilar; llega a la cota superior y atraviesa su forjado. */
    /** Unido sin desfase, el muro para bajo el forjado de ese nivel en vez de atravesarlo. */
    private fun linkedWallTop(
        document: BimDocument, wall: BimWall, link: BimTopLink, level: BimLevel,
        upper: List<List<BimPoint2>>, nominal: Double
    ): Double {
        if (link.offsetMm != 0.0) return nominal
        val target = document.level(link.levelId) ?: return nominal
        val a = document.node(wall.startNodeId)?.position ?: return nominal
        val b = document.node(wall.endNodeId)?.position ?: return nominal
        val middle = BimPoint2((a.xMm + b.xMm) / 2.0, (a.yMm + b.yMm) / 2.0)
        val rings = if (next(document, level)?.id == target.id) upper else shells(document, target.id)
        val ring = BimRoomGeometry.shellAt(rings, middle) ?: return nominal
        val slab = BimSlabCommands.slabIn(document, target.id, ring) ?: return nominal
        val under = target.elevationMm + slab.topOffsetMm - slab.thicknessMm
        return if (under > level.elevationMm + wall.baseOffsetMm + 1.0) under else nominal
    }

    fun columnTop(document: BimDocument, column: BimColumn, upper: List<List<BimPoint2>>): Double {
        val level = document.level(column.levelId) ?: return column.heightMm
        val nominal = level.elevationMm + column.heightMm
        if (column.fixedHeight || column.topLink != null) return nominal
        // Con otro pilar encima llega hasta su arranque, haya o no muros en esa planta.
        val over = next(document, level)
        if (over != null && stacked(document, over, column)) return over.elevationMm
        val (next, _) = above(document, level, column.location, upper) ?: return nominal
        return next.elevationMm
    }

    fun columns(document: BimDocument): List<ColumnSpan> {
        val cache = HashMap<BimLevelId, List<List<BimPoint2>>>()
        val own = HashMap<BimLevelId, List<List<BimPoint2>>>()
        return document.elements().filterIsInstance<BimColumn>().mapNotNull { column ->
            val level = document.level(column.levelId) ?: return@mapNotNull null
            val upper = cache.getOrPut(level.id) { shellsAbove(document, level) }
            val nominal = columnTop(document, column, upper)
            val automatic = !column.fixedHeight && column.topLink == null
            // Nunca sobresale: acaba en la capa resistente de lo que lo cubre.
            val cover = coverOf(document, level, column) { id -> own.getOrPut(id) { shells(document, id) } }
                ?.takeIf { automatic || (nominal >= it.bottom - 1.0 && nominal <= it.top + 50.0) }
            val floorOf = { id: BimLevelId -> own.getOrPut(id) { shells(document, id) } }
            // Con otro pilar encima, acaba donde ese arranca: en la estructura, no en el piso terminado.
            val over = next(document, level)?.takeIf { automatic && stacked(document, it, column) }
            val joint = over?.let { floorStructure(document, it, column.location, floorOf) }
            val soffit = over?.let { floorSoffit(document, it, column.location, floorOf) } ?: cover?.bottom
            val top = joint ?: cover?.structure ?: nominal
            ColumnSpan(
                column, BimBuildingGeometry.footprint(column),
                // Sobre cimentación el pilar baja hasta la cara superior de la zapata.
                level.foundation?.let { data ->
                    val strip = data.strips.firstOrNull { strip ->
                        val ring = strip.ring(document) ?: return@firstOrNull false
                        BimRoomGeometry.shellAt(listOf(ring), column.location) != null
                    }
                    level.elevationMm - (strip?.topMm ?: data.footingTopMm ?: data.underMm)
                }
                    ?: floorStructure(document, level, column.location, floorOf) ?: level.elevationMm,
                top, minOf(soffit ?: top, top)
            )
        }
    }

    /** Forjados y cubiertas sin contorno cerrado que los dibuje, por identidad. */
    fun uncovered(document: BimDocument): Map<String, String> {
        val cache = HashMap<BimLevelId, List<List<BimPoint2>>>()
        fun lost(level: BimLevelId, at: BimPoint2) =
            BimRoomGeometry.shellAt(cache.getOrPut(level) { shells(document, level) }, at) == null
        val slabs = document.slabs().filter { it.outline.isEmpty() && lost(it.levelId, it.location) }.map { it.id.value to it.name }
        val roofs = document.elements().filterIsInstance<BimRoof>()
            .filter { it.outline.isEmpty() && lost(it.levelId, it.location) }.map { it.id.value to it.name }
        return (slabs + roofs).toMap()
    }

    /** Pilares que se ven en una planta: los suyos y los que suben desde abajo. */
    fun columnsOn(document: BimDocument, levelId: BimLevelId): List<ColumnSpan> {
        val level = document.level(levelId) ?: return emptyList()
        return columns(document).filter {
            it.column.levelId == levelId || (it.base < level.elevationMm && it.top > level.elevationMm + 100.0)
        }
    }
}
