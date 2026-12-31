package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry

/** Material visto de un falso techo. */
enum class BimCeilingFinish(val label: String) {
    PLASTERBOARD("Placa de yeso"), MOISTURE("Placa hidrófuga"), WOOD("Friso de madera")
}

/**
 * Falso techo. Sin [outline] toma el contorno de la estancia que contiene [location],
 * así que sigue a sus muros; con él, es el dibujado (techos exteriores).
 *
 * [heightMm] es la altura libre sobre el nivel. Nulo es un techo inclinado, paralelo
 * a la cubierta que hay encima y colgado [BimCeiling.DROP_MM] en vertical bajo ella.
 */
data class BimCeiling(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val heightMm: Double?,
    val finish: BimCeilingFinish = BimCeilingFinish.PLASTERBOARD,
    val boardMm: Double = BOARD_MM,
    val outline: List<BimPoint2> = emptyList(),
    /** Centros de las trampillas de registro, de [BimCeiling.TRAPDOOR_MM] de lado. */
    val trapdoors: List<BimPoint2> = emptyList(),
    /** Faldón de bloque en los lados libres del contorno, hasta el forjado de encima. */
    val fascia: Boolean = false,
    /** Tipo; si lo tiene, fija el acabado y el espesor de la placa. */
    val typeId: BimPartTypeId? = null
) : BimBuildingElement {
    companion object {
        const val BOARD_MM = 12.5
        const val DROP_MM = 70.0
        const val TRAPDOOR_MM = 300.0
        const val FASCIA_MM = 150.0
    }
}

/** Alicatado de las paredes de la estancia que contiene [location], desde el suelo hasta [heightMm]. */
data class BimTiling(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val heightMm: Double = HEIGHT_MM,
    /** Azulejo más adhesivo. */
    val thicknessMm: Double = THICKNESS_MM,
    /** Tipo; si lo tiene, fija el espesor. */
    val typeId: BimPartTypeId? = null
) : BimBuildingElement {
    companion object {
        const val HEIGHT_MM = 2300.0
        const val THICKNESS_MM = 10.0
    }
}

/** Paño de pared alicatado: [a]-[b] sobre la cara del muro y su espesor hasta [innerA]-[innerB]. */
data class BimTilePanel(
    val a: BimPoint2, val b: BimPoint2, val innerB: BimPoint2, val innerA: BimPoint2,
    /** Cotas sobre el nivel. */
    val bottomMm: Double, val topMm: Double
) {
    /** Superficie vista, medida sobre la cara del muro. */
    val areaMm2: Double get() = a.distanceTo(b) * (topMm - bottomMm)
}

/** Volumen y mediciones de falsos techos y alicatados, derivados del modelo. */
object BimFinishGeometry {
    /** Separación a la que se busca el muro detrás de un lado. */
    private const val PROBE_MM = 5.0
    private const val FACE_TOLERANCE_MM = 8.0

    /** Contorno y huecos de la estancia que contiene [at]; nulo si no está cerrada. */
    fun room(document: BimDocument, levelId: BimLevelId, at: BimPoint2): Pair<List<BimPoint2>, List<List<BimPoint2>>>? {
        val faces = BimRoomGeometry.faces(
            BimLevelGeometry.of(document, levelId).regions,
            document.draftingItems().filterIsInstance<BimRoomSeparator>().filter { it.levelId == levelId }
        )
        return BimRoomGeometry.faceAt(faces, at)?.let { it.outerRing to it.holes }
    }

    private fun columns(document: BimDocument, levelId: BimLevelId) = document.elements()
        .filterIsInstance<BimColumn>().filter { it.levelId == levelId }.map { BimBuildingGeometry.footprint(it) }

    private fun walls(document: BimDocument, levelId: BimLevelId) =
        BimLevelGeometry.of(document, levelId).regions

    private fun inWall(document: BimDocument, levelId: BimLevelId, point: BimPoint2) =
        walls(document, levelId).any { BimRoomGeometry.shellAt(listOf(it.outerRing), point) != null &&
            it.holes.none { hole -> BimRoomGeometry.shellAt(listOf(hole), point) != null } }

    private fun square(c: BimPoint2, side: Double): List<BimPoint2> {
        val h = side / 2.0
        return listOf(
            BimPoint2(c.xMm - h, c.yMm - h), BimPoint2(c.xMm + h, c.yMm - h),
            BimPoint2(c.xMm + h, c.yMm + h), BimPoint2(c.xMm - h, c.yMm + h)
        )
    }

    /** Regiones de la placa en planta, sin pilares ni trampillas; cada una con su contorno y huecos. */
    private fun boards(document: BimDocument, ceiling: BimCeiling): List<List<List<BimPoint2>>> {
        val trapdoors = ceiling.trapdoors.map { square(it, BimCeiling.TRAPDOOR_MM) }
        val columns = columns(document, ceiling.levelId)
        return if (ceiling.outline.isEmpty()) {
            val room = room(document, ceiling.levelId, ceiling.location) ?: return emptyList()
            BimRoomGeometry.minus(room.first, room.second + columns + trapdoors)
        } else {
            val walls = walls(document, ceiling.levelId).map { it.outerRing }
            BimRoomGeometry.minus(ceiling.outline, walls + columns + trapdoors)
        }
    }

    /** Cara inferior absoluta de la cubierta inclinada que cubre [ceiling], por faldones. */
    private fun slopes(document: BimDocument, ceiling: BimCeiling): List<Pair<List<BimPoint2>, (BimPoint2) -> Double>> {
        val level = document.level(ceiling.levelId) ?: return emptyList()
        for (roof in document.elements().filterIsInstance<BimRoof>()) {
            if (roof.levelId != ceiling.levelId || roof.form == BimRoofForm.FLAT) continue
            val ring = roof.outline.ifEmpty {
                BimRoomGeometry.shellAt(BimStoreys.shells(document, roof.levelId), roof.location).orEmpty()
            }
            if (ring.isEmpty() || BimRoomGeometry.shellAt(listOf(ring), ceiling.location) == null) continue
            val faces = runCatching { BimBuildingGeometry.faces(roof, ring) }.getOrNull() ?: continue
            val base = level.elevationMm + roof.baseOffsetMm
            return faces.map { face -> face.ring to { p: BimPoint2 -> base + face.heightAt(p) } }
        }
        return emptyList()
    }

    /** Verdadero si la estancia de [at] queda bajo un faldón y sin forjado encima. */
    fun underSlope(document: BimDocument, levelId: BimLevelId, at: BimPoint2): Boolean {
        val probe = BimCeiling(BimBuildingId.generate(), "-", levelId, at, null)
        return slopes(document, probe).isNotEmpty() && slabAbove(document, probe) == null
    }

    /** Superficie en proyección horizontal, en mm²; cero si no hay estancia cerrada. */
    fun ceilingAreaMm2(document: BimDocument, ceiling: BimCeiling): Double =
        boards(document, ceiling).sumOf { region ->
            kotlin.math.abs(BimRoomGeometry.signedArea(region.first())) -
                region.drop(1).sumOf { kotlin.math.abs(BimRoomGeometry.signedArea(it)) }
        }

    /** Placa y trampillas en [board]; el faldón de bloque en [fascia]. */
    internal fun ceiling(
        document: BimDocument, element: BimCeiling, board: MutableList<BimPoint3>, fascia: MutableList<BimPoint3>,
        edges: MutableList<BimPoint3>
    ) {
        val level = document.level(element.levelId) ?: return
        val pieces = boards(document, element)
        val panels = element.trapdoors.map { square(it, BimCeiling.TRAPDOOR_MM - 20.0) }
        val height = element.heightMm
        if (height != null) {
            val bottom = level.elevationMm + height
            (pieces + panels.map { listOf(it) }).forEach {
                BimSceneBuilder.solid(it, { bottom }, { bottom + element.boardMm }, board, edges)
            }
        } else {
            for ((faceRing, underside) in slopes(document, element)) {
                fun bottom(p: BimPoint2) = underside(p) - BimCeiling.DROP_MM
                for (region in pieces + panels.map { listOf(it) }) {
                    for (part in BimRoomGeometry.common(faceRing, region.first())) {
                        for (rings in BimRoomGeometry.minus(part, region.drop(1))) {
                            BimSceneBuilder.solid(rings, ::bottom, { bottom(it) + element.boardMm }, board, edges)
                        }
                    }
                }
            }
        }
        if (!element.fascia || element.outline.isEmpty() || height == null) return
        val top = slabAbove(document, element) ?: return
        val bottom = level.elevationMm + height
        if (top <= bottom + 1.0) return
        val ring = counterClockwise(element.outline)
        val inner = mitred(ring, BimCeiling.FASCIA_MM)
        val walls = walls(document, element.levelId).map { it.outerRing }
        for (i in ring.indices) {
            val a = ring[i]
            val b = ring[(i + 1) % ring.size]
            // Un lado pegado a un muro ya está cerrado por él.
            val beyond = outside(a, b)
            if (inWall(document, element.levelId, beyond) || document.elements().any {
                    it is BimCeiling && it.id != element.id && it.levelId == element.levelId &&
                        it.outline.isNotEmpty() && BimRoomGeometry.shellAt(listOf(it.outline), beyond) != null
                }
            ) continue
            val quad = listOf(a, b, inner[(i + 1) % ring.size], inner[i])
            for (rings in BimRoomGeometry.minus(quad, walls)) {
                BimSceneBuilder.solid(rings, { bottom + element.boardMm }, { top }, fascia, edges)
            }
        }
    }

    /** Cara inferior del forjado de la planta superior que cubre el techo. */
    fun slabAbove(document: BimDocument, ceiling: BimCeiling): Double? {
        val level = document.level(ceiling.levelId) ?: return null
        val next = document.levels().filter { it.elevationMm > level.elevationMm }
            .minByOrNull { it.elevationMm } ?: return null
        return document.slabs().filter { it.levelId == next.id && it.outline.isNotEmpty() }
            .filter { BimRoomGeometry.shellAt(listOf(it.outline), ceiling.location) != null }
            .minOfOrNull { next.elevationMm + it.topOffsetMm - it.thicknessMm }
    }

    /** Paños de alicatado, ya descontados los huecos de puertas y ventanas. */
    fun tilePanels(document: BimDocument, tiling: BimTiling): List<BimTilePanel> {
        val room = room(document, tiling.levelId, tiling.location) ?: return emptyList()
        val walls = document.walls().filter { it.levelId == tiling.levelId }
        val rings = listOf(counterClockwise(room.first)) + room.second.map { counterClockwise(it).reversed() }
        val panels = ArrayList<BimTilePanel>()
        for (ring in rings.map { ring -> BimOutlines.clean(ring).ifEmpty { ring } }) {
            val inner = mitred(ring, tiling.thicknessMm)
            for (i in ring.indices) {
                val a = ring[i]
                val b = ring[(i + 1) % ring.size]
                val length = a.distanceTo(b)
                // Un separador de estancias no es una pared que alicatar.
                if (length < 1.0 || !inWall(document, tiling.levelId, outside(a, b))) continue
                val ux = (b.xMm - a.xMm) / length
                val uy = (b.yMm - a.yMm) / length
                val gaps = ArrayList<DoubleArray>()
                for (wall in walls) {
                    val start = document.node(wall.startNodeId)?.position ?: continue
                    val end = document.node(wall.endNodeId)?.position ?: continue
                    val run = start.distanceTo(end)
                    if (run < 1.0) continue
                    val wx = (end.xMm - start.xMm) / run
                    val wy = (end.yMm - start.yMm) / run
                    if (kotlin.math.abs(ux * wy - uy * wx) > 1e-3) continue
                    val apart = kotlin.math.abs((a.xMm - start.xMm) * wy - (a.yMm - start.yMm) * wx)
                    if (kotlin.math.abs(apart - wall.thicknessMm / 2.0) > FACE_TOLERANCE_MM) continue
                    for (opening in document.openings().filter { it.hostWallId == wall.id }) {
                        fun station(s: Double) =
                            (start.xMm + wx * s - a.xMm) * ux + (start.yMm + wy * s - a.yMm) * uy
                        val s0 = station(opening.offsetFromStartMm)
                        val s1 = station(opening.offsetFromStartMm + opening.widthMm)
                        val from = minOf(s0, s1).coerceIn(0.0, length)
                        val to = maxOf(s0, s1).coerceIn(0.0, length)
                        if (to - from < 1.0) continue
                        val sill = (opening.sillHeightMm as? BimSillHeight.Defined)?.valueMm ?: 0.0
                        val low = wall.baseOffsetMm + sill
                        gaps += doubleArrayOf(from, to, low, low + opening.heightMm)
                    }
                }
                val cuts = (listOf(0.0, length) + gaps.flatMap { listOf(it[0], it[1]) }).sorted()
                for ((s0, s1) in cuts.zipWithNext()) {
                    if (s1 - s0 < 0.5) continue
                    fun face(s: Double) = BimPoint2(a.xMm + ux * s, a.yMm + uy * s)
                    // Junto a un rincón, el trasdós no pasa de la junta a inglete con el paño vecino.
                    fun station(p: BimPoint2) = (p.xMm - a.xMm) * ux + (p.yMm - a.yMm) * uy
                    val low = station(inner[i])
                    val high = maxOf(low, station(inner[(i + 1) % ring.size]))
                    fun back(s: Double): BimPoint2 = when {
                        s < 0.5 -> inner[i]
                        s > length - 0.5 -> inner[(i + 1) % ring.size]
                        else -> face(s.coerceIn(low, high)).let {
                            BimPoint2(it.xMm - uy * tiling.thicknessMm, it.yMm + ux * tiling.thicknessMm)
                        }
                    }
                    var bottom = 0.0
                    val here = gaps.filter { it[0] <= s0 + 0.5 && it[1] >= s1 - 0.5 }.sortedBy { it[2] }
                    for (gap in here) {
                        val top = minOf(gap[2], tiling.heightMm)
                        if (top - bottom > 0.5) panels += BimTilePanel(face(s0), face(s1), back(s1), back(s0), bottom, top)
                        bottom = maxOf(bottom, gap[3])
                    }
                    if (tiling.heightMm - bottom > 0.5) {
                        panels += BimTilePanel(face(s0), face(s1), back(s1), back(s0), bottom, tiling.heightMm)
                    }
                }
            }
        }
        return panels
    }

    fun tilingAreaMm2(document: BimDocument, tiling: BimTiling): Double =
        tilePanels(document, tiling).sumOf { it.areaMm2 }

    internal fun tiling(
        document: BimDocument, element: BimTiling, triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val level = document.level(element.levelId) ?: return
        for (panel in tilePanels(document, element)) {
            // Un paño más corto que su espesor puede quedar en triángulo.
            val corners = listOf(panel.a, panel.b, panel.innerB, panel.innerA)
            val ring = corners.filterIndexed { i, p -> p.distanceTo(corners[(i + 1) % corners.size]) > 0.5 }
            if (ring.size < 3 || kotlin.math.abs(BimRoomGeometry.signedArea(ring)) < 100.0) continue
            BimSceneBuilder.solid(
                listOf(ring),
                { level.elevationMm + panel.bottomMm }, { level.elevationMm + panel.topMm }, triangles, edges
            )
        }
    }

    private fun counterClockwise(ring: List<BimPoint2>) =
        if (BimRoomGeometry.signedArea(ring) < 0.0) ring.reversed() else ring

    /** Punto justo al otro lado del lado [a]-[b] de un contorno antihorario. */
    private fun outside(a: BimPoint2, b: BimPoint2): BimPoint2 {
        val length = a.distanceTo(b).coerceAtLeast(1e-9)
        return BimPoint2(
            (a.xMm + b.xMm) / 2.0 + (b.yMm - a.yMm) / length * PROBE_MM,
            (a.yMm + b.yMm) / 2.0 - (b.xMm - a.xMm) / length * PROBE_MM
        )
    }

    /**
     * Vértices desplazados [distance] hacia la izquierda de cada lado, cortados a inglete
     * para que los paños contiguos no se solapen.
     */
    private fun mitred(ring: List<BimPoint2>, distance: Double): List<BimPoint2> = ring.indices.map { i ->
        val p = ring[(i + ring.size - 1) % ring.size]
        val v = ring[i]
        val n = ring[(i + 1) % ring.size]
        fun normal(a: BimPoint2, b: BimPoint2): Pair<Double, Double> {
            val length = a.distanceTo(b).coerceAtLeast(1e-9)
            return -(b.yMm - a.yMm) / length to (b.xMm - a.xMm) / length
        }
        val (x1, y1) = normal(p, v)
        val (x2, y2) = normal(v, n)
        val k = distance / (1.0 + x1 * x2 + y1 * y2).coerceAtLeast(0.1)
        BimPoint2(v.xMm + (x1 + x2) * k, v.yMm + (y1 + y2) * k)
    }
}
