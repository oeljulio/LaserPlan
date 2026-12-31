package com.personal.laserplan.geometry.bim

import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt

/** Clase de barandilla. */
enum class BimRailingKind(val label: String) { BARS("Barandilla de barrotes"), HANDRAIL("Pasamanos") }

/** Relleno de las hojas de una puerta de cerrajería. */
enum class BimGateInfill(val label: String) { SHEET("Chapa ciega"), BARS("Barrotes") }

/**
 * Barandilla o pasamanos. Libre va de [location] a [end]; con [stairId] sigue la línea de
 * narices de esa escalera y [location] y [end] no cuentan. Sin cálculo resistente.
 *
 * @property heightMm cara superior sobre el pavimento o sobre la línea de narices.
 * @property baseOffsetMm pavimento sobre la cota de la planta (solo libre).
 * @property bottomGapMm hueco bajo el barandal inferior (solo barrotes libres).
 * @property barMm sección cuadrada de barrotes y montantes.
 * @property clearMm hueco libre máximo entre barrotes.
 * @property railMm sección del barandal o diámetro del pasamanos.
 * @property rightSide lado de la escalera, mirando hacia arriba.
 * @property wallGapMm separación del pasamanos al borde de la escalera.
 */
data class BimRailing(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val kind: BimRailingKind,
    val end: BimPoint2 = location,
    val heightMm: Double = GUARD_HEIGHT_MM,
    val baseOffsetMm: Double = 0.0,
    val bottomGapMm: Double = BOTTOM_GAP_MM,
    val barMm: Double = BAR_MM,
    val clearMm: Double = CLEAR_MM,
    val railMm: Double = RAIL_MM,
    val stairId: BimBuildingId? = null,
    val rightSide: Boolean = true,
    val wallGapMm: Double = WALL_GAP_MM,
    /** Tipo; si lo tiene, fija clase, altura, barrotes, separación y barandal. */
    val typeId: BimPartTypeId? = null
) : BimBuildingElement {
    companion object {
        const val GUARD_HEIGHT_MM = 900.0
        const val HANDRAIL_HEIGHT_MM = 1000.0
        const val BOTTOM_GAP_MM = 50.0
        const val BAR_MM = 30.0
        const val CLEAR_MM = 100.0
        const val RAIL_MM = 40.0
        const val WALL_GAP_MM = 40.0
    }
}

/**
 * Puerta de cerrajería exenta de [location] a [end], con una o dos hojas abatibles.
 *
 * @property heightMm alto de las hojas, sin el hueco inferior.
 * @property baseOffsetMm pavimento sobre la cota de la planta.
 * @property firstLeafMm ancho de la hoja que gira en [location]; nulo reparte a partes iguales.
 * @property opensLeft abren hacia la izquierda yendo de [location] a [end].
 */
data class BimGate(
    override val id: BimBuildingId,
    override val name: String,
    override val levelId: BimLevelId,
    override val location: BimPoint2,
    val end: BimPoint2,
    val heightMm: Double = HEIGHT_MM,
    val baseOffsetMm: Double = 0.0,
    val bottomGapMm: Double = BOTTOM_GAP_MM,
    val leaves: Int = 2,
    val firstLeafMm: Double? = null,
    val infill: BimGateInfill = BimGateInfill.SHEET,
    val opensLeft: Boolean = true,
    /** Tipo; si lo tiene, fija alto, hojas y relleno. */
    val typeId: BimPartTypeId? = null
) : BimBuildingElement {
    val widthMm: Double get() = location.distanceTo(end)

    /** Anchos de las hojas, desde [location]. */
    fun leafWidths(): List<Double> =
        if (leaves == 1) listOf(widthMm)
        else (firstLeafMm ?: (widthMm / 2.0)).let { listOf(it, widthMm - it) }

    companion object {
        const val HEIGHT_MM = 1400.0
        const val BOTTOM_GAP_MM = 100.0
        const val MIN_LEAF_MM = 300.0
    }
}

/** Trazado, piezas y avisos de la cerrajería. */
object BimMetalwork {
    private const val FRAME_MM = 50.0
    private const val DEPTH_MM = 40.0
    private const val SHEET_MM = 10.0
    private const val PLAY_MM = 10.0
    private const val SUPPORT_SPACING_MM = 1000.0
    private const val BRACKET_MM = 12.0

    /** Tramo recto: de [from] a [to] en planta, con la cota de apoyo en cada extremo. */
    class Run(val from: BimPoint2, val to: BimPoint2, val fromZ: Double, val toZ: Double) {
        val length: Double get() = from.distanceTo(to)

        /** Punto a [along] del arranque y [left] a la izquierda del sentido de avance. */
        fun at(along: Double, left: Double = 0.0): BimPoint2 {
            val ux = (to.xMm - from.xMm) / length
            val uy = (to.yMm - from.yMm) / length
            return BimPoint2(from.xMm + ux * along - uy * left, from.yMm + uy * along + ux * left)
        }

        fun z(along: Double): Double = fromZ + (toZ - fromZ) * along / length

        /** Distancia recorrida hasta la proyección de [p]. */
        fun station(p: BimPoint2): Double =
            ((p.xMm - from.xMm) * (to.xMm - from.xMm) + (p.yMm - from.yMm) * (to.yMm - from.yMm)) / length

        /** Rectángulo antihorario entre dos estaciones. */
        fun box(a: Double, b: Double, left: Double, widthMm: Double): List<BimPoint2> = listOf(
            at(a, left - widthMm / 2.0), at(b, left - widthMm / 2.0),
            at(b, left + widthMm / 2.0), at(a, left + widthMm / 2.0)
        )
    }

    /** Un tramo por cada tiro de la escalera, sobre su línea de narices; cotas sobre su arranque. */
    fun flights(stair: BimStair): List<Run> {
        val result = ArrayList<Run>()
        var first: BimStairStep? = null
        var last: BimStairStep? = null
        fun close() {
            val a = first?.climbFrom
            val b = last?.climbTo
            if (a != null && b != null) result += Run(a, b, first!!.topMm, last!!.topMm + stair.riserMm)
            first = null
        }
        for (step in BimBuildingGeometry.steps(stair)) {
            if (step.climbFrom == null) close()
            else {
                if (first == null) first = step
                last = step
            }
        }
        close()
        return result
    }

    /** Ejes de la barandilla: los de su escalera o su propia línea, con cota sobre la planta. */
    fun runs(railing: BimRailing, stair: BimStair?): List<Run> {
        if (railing.stairId == null) {
            return listOf(Run(railing.location, railing.end, railing.baseOffsetMm, railing.baseOffsetMm))
        }
        if (stair == null) return emptyList()
        val side = if (railing.kind == BimRailingKind.HANDRAIL) {
            stair.widthMm / 2.0 - railing.wallGapMm - railing.railMm / 2.0
        } else stair.widthMm / 2.0 - railing.barMm / 2.0
        val left = if (railing.rightSide) -side else side
        return flights(stair).map { Run(it.at(0.0, left), it.at(it.length, left), it.fromZ, it.toZ) }
    }

    /** Ejes de los barrotes en un tramo, con el hueco libre sin pasar de [clearMm]. */
    fun barStations(length: Double, barMm: Double, clearMm: Double): List<Double> {
        val span = length - barMm
        if (span <= 0.0) return emptyList()
        val gaps = maxOf(1, ceil(span / (clearMm + barMm) - 1e-9).toInt())
        return (0..gaps).map { barMm / 2.0 + span * it / gaps }
    }

    private fun supports(length: Double): List<Double> {
        val spans = maxOf(1, ceil((length - 200.0) / SUPPORT_SPACING_MM).toInt())
        return (0..spans).map { 100.0 + maxOf(0.0, length - 200.0) * it / spans }
    }

    internal fun solids(
        railing: BimRailing, stair: BimStair?, elevationMm: Double,
        triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val base = elevationMm
        for (run in runs(railing, stair)) {
            val length = run.length
            if (length < 1.0) continue
            fun top(s: Double) = base + run.z(s) + railing.heightMm
            fun point(s: Double, left: Double, z: Double) = run.at(s, left).let { BimPoint3(it.xMm, it.yMm, z) }
            if (railing.kind == BimRailingKind.HANDRAIL) {
                val axis = railing.railMm / 2.0
                BimDrainageGeometry.tube(
                    point(0.0, 0.0, top(0.0) - axis), point(length, 0.0, top(length) - axis),
                    axis, triangles, edges
                )
                if (stair != null && railing.stairId != null) {
                    // Soportes al paramento del lado de la escalera.
                    val wall = (if (railing.rightSide) -1.0 else 1.0) * (railing.wallGapMm + axis)
                    for (s in supports(length)) {
                        BimDrainageGeometry.tube(
                            point(s, 0.0, top(s) - axis), point(s, wall, top(s) - axis),
                            BRACKET_MM / 2.0, triangles, edges
                        )
                    }
                } else {
                    for (s in supports(length)) {
                        BimSceneBuilder.solid(
                            listOf(run.box(s - railing.barMm / 2.0, s + railing.barMm / 2.0, 0.0, railing.barMm)),
                            { base + run.z(s) }, { top(s) - railing.railMm }, triangles, edges
                        )
                    }
                }
                continue
            }
            // Barandal superior y, en las libres, barandal inferior.
            BimSceneBuilder.solid(
                listOf(run.box(0.0, length, 0.0, railing.railMm)),
                { top(run.station(it)) - railing.railMm }, { top(run.station(it)) }, triangles, edges
            )
            val hosted = railing.stairId != null
            val foot = base + run.fromZ + railing.bottomGapMm
            if (!hosted) {
                BimSceneBuilder.solid(
                    listOf(run.box(0.0, length, 0.0, railing.railMm)),
                    { foot }, { foot + railing.railMm }, triangles, edges
                )
            }
            for (s in barStations(length, railing.barMm, railing.clearMm)) {
                // En escalera cada barrote apoya en su peldaño.
                val bottom = if (hosted && stair != null) {
                    base + run.fromZ + floor(s / stair.treadMm) * stair.riserMm
                } else foot + railing.railMm
                val head = top(s) - railing.railMm
                if (head - bottom < 1.0) continue
                BimSceneBuilder.solid(
                    listOf(run.box(s - railing.barMm / 2.0, s + railing.barMm / 2.0, 0.0, railing.barMm)),
                    { bottom }, { head }, triangles, edges
                )
            }
        }
    }

    internal fun solids(
        gate: BimGate, elevationMm: Double, triangles: MutableList<BimPoint3>, edges: MutableList<BimPoint3>
    ) {
        val run = Run(gate.location, gate.end, 0.0, 0.0)
        if (run.length < 1.0) return
        val low = elevationMm + gate.baseOffsetMm + gate.bottomGapMm
        val high = low + gate.heightMm
        fun part(a: Double, b: Double, depth: Double, from: Double, to: Double) =
            BimSceneBuilder.solid(listOf(run.box(a, b, 0.0, depth)), { from }, { to }, triangles, edges)
        var start = 0.0
        for (width in gate.leafWidths()) {
            val a = start + PLAY_MM / 2.0
            val b = start + width - PLAY_MM / 2.0
            start += width
            part(a, a + FRAME_MM, DEPTH_MM, low, high)
            part(b - FRAME_MM, b, DEPTH_MM, low, high)
            part(a + FRAME_MM, b - FRAME_MM, DEPTH_MM, low, low + FRAME_MM)
            part(a + FRAME_MM, b - FRAME_MM, DEPTH_MM, high - FRAME_MM, high)
            val inner = b - a - 2.0 * FRAME_MM
            if (gate.infill == BimGateInfill.SHEET) {
                part(a + FRAME_MM, b - FRAME_MM, SHEET_MM, low + FRAME_MM, high - FRAME_MM)
            } else {
                // Entre los dos montantes, sin barrotes pegados a ellos.
                val gaps = ceil((inner + BimRailing.BAR_MM) / (BimRailing.CLEAR_MM + BimRailing.BAR_MM) - 1e-9).toInt()
                val clear = (inner - (gaps - 1) * BimRailing.BAR_MM) / gaps
                for (i in 1 until gaps) {
                    val at = a + FRAME_MM + i * clear + (i - 1) * BimRailing.BAR_MM
                    part(at, at + BimRailing.BAR_MM, BimRailing.BAR_MM, low + FRAME_MM, high - FRAME_MM)
                }
            }
        }
    }

    /** Símbolo en planta: hojas cerradas y barrido de cada una. */
    fun swings(gate: BimGate): List<Pair<BimPoint2, BimPoint2>> {
        val run = Run(gate.location, gate.end, 0.0, 0.0)
        if (run.length < 1.0) return emptyList()
        val side = if (gate.opensLeft) 1.0 else -1.0
        val result = ArrayList<Pair<BimPoint2, BimPoint2>>()
        var start = 0.0
        gate.leafWidths().forEachIndexed { index, width ->
            // La primera gira en el arranque; la segunda, en el final.
            val hinge = if (index == 0) start else start + width
            val toward = if (index == 0) 1.0 else -1.0
            val arc = (0..12).map {
                val angle = Math.PI / 2.0 * it / 12
                run.at(hinge + toward * width * cos(angle), side * width * sin(angle))
            }
            result += run.at(hinge) to arc.last()
            result += arc.zipWithNext()
            start += width
        }
        return result
    }

    /** Lo que no cumple el CTE DB SUA 1 en vivienda; informa sin bloquear. */
    fun notes(railing: BimRailing): String {
        val notes = ArrayList<String>()
        if (railing.kind == BimRailingKind.HANDRAIL) {
            if (railing.heightMm !in 900.0..1100.0) notes += "El pasamanos debe quedar entre 900 y 1100 mm."
        } else {
            if (railing.heightMm < 900.0) notes += "Como barrera de protección necesita 900 mm de altura o más."
            else if (railing.heightMm < 1100.0) notes += "Vale para caídas de hasta 6 m; con más, 1100 mm."
            if (railing.clearMm > 100.0) notes += "En vivienda no puede pasar una esfera de 100 mm entre barrotes."
            if (railing.stairId == null && railing.bottomGapMm > 100.0) {
                notes += "El hueco inferior deja pasar una esfera de 100 mm."
            }
        }
        return notes.joinToString(" ")
    }
}
