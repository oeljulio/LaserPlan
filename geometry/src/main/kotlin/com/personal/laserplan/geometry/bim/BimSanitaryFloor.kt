package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimRoomGeometry
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * Forjado sanitario sobre tabiques palomeros. Desde la cota de la planta hacia abajo:
 * suelo (pavimento y aislamientos), losa, rasillón, correa, cámara ventilada y solera.
 * Las medidas las declara el usuario; no hay cálculo estructural.
 *
 * @property finishMm pavimento, aislamientos y barrera sobre la losa.
 * @property chamberMm altura de los tabiques palomeros.
 * @property wallMm grueso de cada tabique palomero.
 * @property spacingMm separación máxima entre ejes de tabiques; se reparten por igual.
 * @property gapMm hueco entre bloques para que circule el aire; 0 deja el tabique ciego.
 * @property angleDeg dirección de los tabiques en planta; 0 es paralelos a X.
 * @property perimeterMm grueso del muro que cierra la cámara.
 */
data class BimSanitaryFloor(
    val finishMm: Double = 95.0,
    val slabMm: Double = 100.0,
    val boardMm: Double = 35.0,
    val strapMm: Double = 100.0,
    val chamberMm: Double = 520.0,
    val wallMm: Double = 150.0,
    val spacingMm: Double = 1000.0,
    val gapMm: Double = 150.0,
    val angleDeg: Double = 0.0,
    val perimeterMm: Double = 150.0,
    val vents: List<BimVent> = emptyList()
) {
    /** De la cota de la planta a la cara superior de la solera. */
    val depthMm: Double get() = finishMm + slabMm + boardMm + strapMm + chamberMm

    init {
        require(listOf(slabMm, chamberMm, wallMm, perimeterMm).all { it.isFinite() && it >= 50.0 }) {
            "La losa, la cámara y los muros de la cámara deben medir 50 mm o más."
        }
        require(listOf(finishMm, boardMm, strapMm, gapMm).all { it.isFinite() && it >= 0.0 }) {
            "Las capas y el hueco del forjado sanitario no pueden ser negativos."
        }
        require(spacingMm.isFinite() && spacingMm >= wallMm + 100.0) {
            "La separación entre tabiques debe dejar al menos 100 mm libres."
        }
        require(angleDeg.isFinite()) { "La dirección de los tabiques no es válida." }
        require(vents.map { it.name }.toSet().size == vents.size) { "Hay rejillas con el mismo nombre." }
    }
}

/**
 * Ventilación de la cámara con conducto acodado dentro del muro. Se coloca en el
 * tramo del muro perimetral más cercano a [location].
 *
 * @property sizeMm lado de la rejilla cuadrada.
 * @property outerMm cota del centro de la rejilla exterior respecto a la planta.
 * @property innerMm cota del centro de la boca interior respecto a la planta.
 */
data class BimVent(
    val name: String,
    val location: BimPoint2,
    val sizeMm: Double = 150.0,
    val outerMm: Double = -120.0,
    val innerMm: Double = -500.0
) {
    init {
        require(name.isNotBlank()) { "La rejilla necesita nombre." }
        require(sizeMm.isFinite() && sizeMm >= 50.0) { "La rejilla debe medir 50 mm o más." }
        require(outerMm.isFinite() && innerMm.isFinite() && outerMm - innerMm >= sizeMm) {
            "La rejilla exterior debe quedar por encima de la boca interior."
        }
    }
}

/** Piezas y comprobaciones del forjado sanitario. */
object BimSanitaryGeometry {
    private const val BLOCK_MM = 500.0
    private const val GRILLE_MM = 20.0
    private const val DUCT_MM = 60.0

    /** Muro y conducto de una cámara, en planta y entre dos cotas. */
    private data class Box(val ring: List<BimPoint2>, val bottom: Double, val top: Double)

    /**
     * Piezas bajo el contorno [outline] de la planta [level]; vacío si no cabe la cámara.
     *
     * @param columns huellas de los pilares, que atraviesan todas las capas.
     * @param walls huellas de los muros de la planta, que interrumpen el suelo.
     * @param covered un forjado dibujado sustituye a la losa y al suelo.
     * @param supports apoyos de escalera: atraviesan la cámara hasta la losa.
     * @param founded partes de esos apoyos que además atraviesan solera y encachado.
     */
    fun solids(
        data: BimFoundation, floor: BimSanitaryFloor, elevationMm: Double, outline: List<BimPoint2>,
        columns: List<List<BimPoint2>>, walls: List<List<BimPoint2>>, covered: Boolean,
        supports: List<List<BimPoint2>> = emptyList(), founded: List<List<BimPoint2>> = emptyList()
    ): List<BimFoundationSolid> {
        val inner = interior(floor, outline)
        if (inner.isEmpty()) return emptyList()
        val result = ArrayList<BimFoundationSolid>()
        fun layer(part: BimFoundationPart, ring: List<BimPoint2>, cuts: List<List<BimPoint2>>, bottom: Double, top: Double) {
            if (top - bottom < 0.5) return
            BimRoomGeometry.minus(ring, cuts).forEach { result += BimFoundationSolid(part, it, bottom, top) }
        }
        val slabTop = elevationMm - floor.finishMm
        val boardTop = slabTop - floor.slabMm
        val strapTop = boardTop - floor.boardMm
        val wallTop = strapTop - floor.strapMm
        val soleraTop = wallTop - floor.chamberMm
        val soleraBottom = soleraTop - data.slabMm
        for (ring in inner) {
            layer(BimFoundationPart.SLAB, ring, columns + founded, soleraBottom, soleraTop)
            if (data.gravelMm > 0.0) {
                layer(BimFoundationPart.GRAVEL, ring, columns + founded, soleraBottom - data.gravelMm, soleraBottom)
            }
            layer(BimFoundationPart.BOARD, ring, columns + supports, strapTop, boardTop)
            if (!covered) {
                layer(BimFoundationPart.DECK, ring, columns, boardTop, slabTop)
                layer(BimFoundationPart.FINISH, ring, columns + walls, slabTop, elevationMm)
            }
            for ((start, end) in partitions(floor, ring)) {
                piece(floor, start, end, -floor.wallMm / 2.0, floor.wallMm / 2.0).let { whole ->
                    BimRoomGeometry.common(ring, whole).forEach {
                        layer(BimFoundationPart.STRAP, it, columns + supports, wallTop, strapTop)
                    }
                }
                for (block in blocks(floor, start, end)) {
                    val footprint = piece(floor, block.first, block.second, -floor.wallMm / 2.0, floor.wallMm / 2.0)
                    BimRoomGeometry.common(ring, footprint).forEach {
                        val bottom = soleraTop + block.third * floor.chamberMm / 2.0
                        layer(BimFoundationPart.PALOMERO, it, columns + supports, bottom, bottom + floor.chamberMm / 2.0)
                    }
                }
            }
        }
        // El muro que cierra la cámara apoya en la cimentación y llega a la cara superior de la losa.
        val footing = data.footingTopMm?.let { elevationMm - it } ?: soleraBottom
        val boxes = ArrayList<Box>()
        val grilles = ArrayList<Box>()
        floor.vents.forEach { vent ->
            val spot = spot(outline, vent) ?: return@forEach
            fun box(d0: Double, d1: Double, z0: Double, z1: Double) =
                Box(spot.ring(vent.sizeMm, d0, d1), elevationMm + z0, elevationMm + z1)
            val middle = floor.perimeterMm / 2.0
            val half = vent.sizeMm / 2.0
            boxes += box(0.0, middle + DUCT_MM / 2.0, vent.outerMm - half, vent.outerMm + half)
            boxes += box(middle - DUCT_MM / 2.0, middle + DUCT_MM / 2.0, vent.innerMm + half, vent.outerMm - half)
            boxes += box(middle - DUCT_MM / 2.0, floor.perimeterMm, vent.innerMm - half, vent.innerMm + half)
            grilles += box(-GRILLE_MM, 0.0, vent.outerMm - half, vent.outerMm + half)
            grilles += box(floor.perimeterMm, floor.perimeterMm + GRILLE_MM, vent.innerMm - half, vent.innerMm + half)
        }
        val heights = (listOf(footing, slabTop) + boxes.flatMap { listOf(it.bottom, it.top) })
            .filter { it >= footing && it <= slabTop }.distinct().sorted()
        heights.zipWithNext().forEach { (low, high) ->
            val middle = (low + high) / 2.0
            val cuts = columns + inner + boxes.filter { middle > it.bottom && middle < it.top }.map { it.ring }
            layer(BimFoundationPart.CHAMBER_WALL, outline, cuts, low, high)
        }
        (boxes.filter { it.top - it.bottom > 0.5 } + grilles).forEach {
            result += BimFoundationSolid(BimFoundationPart.VENT, listOf(it.ring), it.bottom, it.top)
        }
        return result
    }

    /** Interior de la cámara: [outline] menos el muro perimetral, sin los restos menores de 1 m². */
    fun interior(floor: BimSanitaryFloor, outline: List<BimPoint2>): List<List<BimPoint2>> =
        BimRoomGeometry.inset(outline, floor.perimeterMm)
            .filter { abs(BimRoomGeometry.signedArea(it)) >= 1_000_000.0 }
            .map { if (BimRoomGeometry.signedArea(it) < 0.0) it.reversed() else it }

    /** Ejes de los tabiques palomeros dentro de [ring]: pegados a los dos bordes y repartidos por igual. */
    fun partitions(floor: BimSanitaryFloor, ring: List<BimPoint2>): List<Pair<BimPoint2, BimPoint2>> {
        val a = Math.toRadians(floor.angleDeg)
        fun along(p: BimPoint2) = p.xMm * cos(a) + p.yMm * sin(a)
        fun across(p: BimPoint2) = -p.xMm * sin(a) + p.yMm * cos(a)
        fun at(u: Double, v: Double) = BimPoint2(u * cos(a) - v * sin(a), u * sin(a) + v * cos(a))
        val low = ring.minOf(::across) + floor.wallMm / 2.0
        val high = ring.maxOf(::across) - floor.wallMm / 2.0
        if (high < low) return emptyList()
        val spaces = ceil((high - low) / floor.spacingMm - 1e-9).toInt().coerceAtLeast(1)
        val first = ring.minOf(::along)
        val last = ring.maxOf(::along)
        return (0..spaces).map { index ->
            val v = low + (high - low) * index / spaces
            at(first, v) to at(last, v)
        }
    }

    /** Bloques de las dos hiladas de un tabique, a matajunta: principio, final e hilada. */
    private fun blocks(
        floor: BimSanitaryFloor, start: BimPoint2, end: BimPoint2
    ): List<Triple<BimPoint2, BimPoint2, Int>> {
        val length = start.distanceTo(end)
        if (length < 1.0) return emptyList()
        fun at(station: Double) = BimPoint2(
            start.xMm + (end.xMm - start.xMm) * station / length, start.yMm + (end.yMm - start.yMm) * station / length
        )
        if (floor.gapMm <= 0.0) return (0..1).map { Triple(start, end, it) }
        val pitch = BLOCK_MM + floor.gapMm
        return (0..1).flatMap { course ->
            generateSequence(-course * pitch / 2.0) { it + pitch }.takeWhile { it < length }.mapNotNull { from ->
                val a = from.coerceAtLeast(0.0)
                val b = (from + BLOCK_MM).coerceAtMost(length)
                if (b - a < 1.0) null else Triple(at(a), at(b), course)
            }.toList()
        }
    }

    private fun piece(
        floor: BimSanitaryFloor, a: BimPoint2, b: BimPoint2, low: Double, high: Double
    ): List<BimPoint2> {
        val length = a.distanceTo(b)
        val ux = (b.xMm - a.xMm) / length
        val uy = (b.yMm - a.yMm) / length
        fun at(station: Double, side: Double) =
            BimPoint2(a.xMm + ux * station - uy * side, a.yMm + uy * station + ux * side)
        return listOf(at(0.0, low), at(length, low), at(length, high), at(0.0, high))
    }

    /** Punto de una cara exterior, con la dirección del muro; el interior queda a su izquierda. */
    data class Spot(val at: BimPoint2, val ux: Double, val uy: Double, val distanceMm: Double) {
        /** Rectángulo de [width] sobre la cara, entre las profundidades [from] y [to] hacia dentro. */
        fun ring(width: Double, from: Double, to: Double): List<BimPoint2> {
            fun point(station: Double, depth: Double) =
                BimPoint2(at.xMm + ux * station - uy * depth, at.yMm + uy * station + ux * depth)
            return listOf(point(-width / 2, from), point(width / 2, from), point(width / 2, to), point(-width / 2, to))
        }
    }

    /** Sitio de [vent] sobre el contorno antihorario [outline]; nulo si ningún lado la admite. */
    fun spot(outline: List<BimPoint2>, vent: BimVent): Spot? =
        outline.indices.mapNotNull { index ->
            val a = outline[index]
            val b = outline[(index + 1) % outline.size]
            val length = a.distanceTo(b)
            if (length < vent.sizeMm) return@mapNotNull null
            val ux = (b.xMm - a.xMm) / length
            val uy = (b.yMm - a.yMm) / length
            val along = ((vent.location.xMm - a.xMm) * ux + (vent.location.yMm - a.yMm) * uy)
                .coerceIn(vent.sizeMm / 2.0, length - vent.sizeMm / 2.0)
            val at = BimPoint2(a.xMm + ux * along, a.yMm + uy * along)
            Spot(at, ux, uy, at.distanceTo(vent.location))
        }.minByOrNull { it.distanceMm }

    /**
     * Mediciones y avisos de la cámara de [level]. Las rejillas se comparan con los
     * 10 cm² por metro de perímetro del CTE DB HS6; el resto no se comprueba.
     */
    fun summary(document: BimDocument, level: BimLevel): List<String> {
        val floor = level.foundation?.sanitary ?: return emptyList()
        val outlines = BimFoundationGeometry.shells(document, level)
            .filter { interior(floor, it).isNotEmpty() }
        if (outlines.isEmpty()) return listOf("No hay muros que cierren la cámara.")
        val solids = BimFoundationGeometry.solids(document, level)
        fun area(solid: BimFoundationSolid) =
            solid.rings.sumOf { BimRoomGeometry.signedArea(it) } / 1_000_000.0
        fun volume(part: BimFoundationPart) =
            solids.filter { it.part == part }.sumOf { area(it) * (it.topMm - it.bottomMm) / 1000.0 }
        fun number(value: Double) = (Math.round(value * 100.0) / 100.0).toString().replace('.', ',')
        val inner = outlines.flatMap { interior(floor, it) }
        val surface = inner.sumOf { BimRoomGeometry.signedArea(it) } / 1_000_000.0
        val partitions = inner.flatMap { ring ->
            partitions(floor, ring).flatMap { (a, b) ->
                BimRoomGeometry.common(ring, piece(floor, a, b, -floor.wallMm / 2.0, floor.wallMm / 2.0))
            }
        }.sumOf { abs(BimRoomGeometry.signedArea(it)) } / floor.wallMm / 1000.0
        val perimeter = outlines.sumOf { ring ->
            ring.indices.sumOf { ring[it].distanceTo(ring[(it + 1) % ring.size]) }
        } / 1000.0
        val required = Math.round(perimeter * 10.0)
        val provided = Math.round(floor.vents.sumOf { it.sizeMm * it.sizeMm } / 100.0)
        val lines = mutableListOf(
            "Cámara: " + number(surface) + " m² · tabiques palomeros " + number(partitions) + " m.",
            "Hormigón: losa " + number(volume(BimFoundationPart.DECK)) + " m³, correas " +
                number(volume(BimFoundationPart.STRAP)) + " m³, solera " + number(volume(BimFoundationPart.SLAB)) + " m³.",
            "Ventilación: " + provided + " cm² de rejillas; el DB HS6 pide " + required + " cm²."
        )
        if (provided < required) lines += "Aviso: faltan rejillas para ventilar la cámara."
        val ratio = provided / surface
        if (floor.vents.isNotEmpty() && (ratio <= 10.0 || ratio >= 30.0)) {
            lines += "Aviso: si aplica el DB HS1 (V1), la relación cm²/m² debe estar entre 10 y 30 y es " +
                number(ratio) + "."
        }
        return lines
    }
}
