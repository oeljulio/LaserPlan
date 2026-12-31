package com.personal.laserplan.geometry.bim

import kotlin.math.cos
import kotlin.math.sin

/**
 * Recuadro libre donde cabe una escalera, en un sistema girado [angleDeg]:
 * límites en u/v y qué lados son muro (los demás son ejes y están abiertos).
 */
data class BimStairCell(
    val angleDeg: Double,
    val minU: Double,
    val maxU: Double,
    val minV: Double,
    val maxV: Double,
    val wallMinU: Boolean,
    val wallMaxU: Boolean,
    val wallMinV: Boolean,
    val wallMaxV: Boolean
) {
    val widthMm: Double get() = maxU - minU
    val depthMm: Double get() = maxV - minV
}

/** Escaleras que caben en un recuadro, las más cómodas primero. */
object BimStairFit {
    private val WIDTHS = listOf(1000.0, 900.0, 800.0)
    private const val ACCESS_MM = 800.0

    /** El recuadro que rodea [at], cerrado por caras de muro o ejes; nulo si algún lado queda abierto. */
    fun cell(document: BimDocument, levelId: BimLevelId, at: BimPoint2): BimStairCell? {
        val walls = document.walls().filter { it.levelId == levelId }
        val angle = BimGridCommands.spec(document)?.angleDeg ?: 0.0
        val a = Math.toRadians(angle)
        fun local(p: BimPoint2) = BimPoint2(p.xMm * cos(a) + p.yMm * sin(a), -p.xMm * sin(a) + p.yMm * cos(a))
        val wallEdges = walls.flatMap { wall ->
            val ring = document.wallFootprint(wall.id).map(::local)
            ring.indices.map { ring[it] to ring[(it + 1) % ring.size] }
        }
        val axes = BimGridCommands.lines(document).map { local(it.start) to local(it.end) }
        val p = local(at)

        /** Primer obstáculo desde [p] en u (o v) hacia [sign], y si es un muro. */
        fun ray(alongU: Boolean, sign: Double): Pair<Double, Boolean>? {
            fun main(q: BimPoint2) = if (alongU) q.xMm else q.yMm
            fun cross(q: BimPoint2) = if (alongU) q.yMm else q.xMm
            fun hits(edges: List<Pair<BimPoint2, BimPoint2>>): Double? = edges.mapNotNull { (s, e) ->
                val span = cross(e) - cross(s)
                if (kotlin.math.abs(span) < 1e-6) return@mapNotNull null
                val t = (cross(p) - cross(s)) / span
                if (t < -1e-9 || t > 1.0 + 1e-9) return@mapNotNull null
                val value = main(s) + (main(e) - main(s)) * t
                value.takeIf { (it - main(p)) * sign > 1.0 }
            }.minByOrNull { (it - main(p)) * sign }
            val wall = hits(wallEdges)
            val axis = hits(axes)
            // Un muro sobre un eje se encuentra antes por su cara.
            return when {
                wall != null && (axis == null || (wall - main(p)) * sign <= (axis - main(p)) * sign) -> wall to true
                axis != null -> axis to false
                else -> null
            }
        }

        val left = ray(true, -1.0) ?: return null
        val right = ray(true, 1.0) ?: return null
        val bottom = ray(false, -1.0) ?: return null
        val top = ray(false, 1.0) ?: return null
        var minU = left.first
        var maxU = right.first
        var minV = bottom.first
        var maxV = top.first
        // Los pilares que asoman al recuadro lo recortan por el lado en el que menos quitan.
        document.elements().filterIsInstance<BimColumn>().filter { it.levelId == levelId }.forEach { column ->
            val ring = BimBuildingGeometry.footprint(column).map(::local)
            val u0 = ring.minOf { it.xMm }
            val u1 = ring.maxOf { it.xMm }
            val v0 = ring.minOf { it.yMm }
            val v1 = ring.maxOf { it.yMm }
            if (u1 <= minU + 1.0 || u0 >= maxU - 1.0 || v1 <= minV + 1.0 || v0 >= maxV - 1.0) return@forEach
            val cuts = listOf(u1 - minU, maxU - u0, v1 - minV, maxV - v0)
            when (cuts.indices.minByOrNull { cuts[it] }) {
                0 -> minU = u1
                1 -> maxU = u0
                2 -> minV = v1
                else -> maxV = v0
            }
        }
        return BimStairCell(angle, minU, maxU, minV, maxV, left.second, right.second, bottom.second, top.second)
    }

    /**
     * Copias de [base] que caben en [cell] con los peldaños de su norma, arrimadas al fondo y a
     * un lado, dejando sitio para acceder. Una por cada sentido y giro posibles.
     */
    fun options(base: BimStair, cell: BimStairCell): List<BimStair> {
        val scored = ArrayList<Pair<Double, BimStair>>()
        BimStairShape.values().forEach { shape ->
            (0 until 4).forEach { quarter ->
                val turns = if (shape == BimStairShape.STRAIGHT) listOf(true) else listOf(true, false)
                turns.forEach { left ->
                    // Con tipo, el ancho es el suyo.
                    val widths = if (base.typeId != null) listOf(base.widthMm) else WIDTHS
                    val fitted = widths.firstNotNullOfOrNull { width -> place(base, cell, shape, quarter, left, width) }
                    if (fitted != null) scored += fitted
                }
            }
        }
        val order = listOf(BimStairShape.U, BimStairShape.L, BimStairShape.STRAIGHT)
        return scored.sortedWith(compareBy({ order.indexOf(it.second.shape) }, { -it.first })).map { it.second }
            .distinctBy { stair -> stair.shape to BimBuildingGeometry.steps(stair).map { it.ring.toSet() } }
    }

    /** Ancho y fondo de la escalera más compacta, para explicar por qué no cabe. */
    fun smallest(base: BimStair): Pair<Double, Double> = BimStairShape.values().map { shape ->
        val points = BimBuildingGeometry.steps(
            base.copy(shape = shape, widthMm = if (base.typeId != null) base.widthMm else 800.0, directionDeg = 0.0, location = BimPoint2(0.0, 0.0))
        ).flatMap { it.ring }
        (points.maxOf { it.xMm } - points.minOf { it.xMm }) to (points.maxOf { it.yMm } - points.minOf { it.yMm })
    }.minByOrNull { it.first * it.second }!!

    private fun place(
        base: BimStair, cell: BimStairCell, shape: BimStairShape, quarter: Int, left: Boolean, width: Double
    ): Pair<Double, BimStair>? {
        // En el sistema del recuadro: se prueba en el origen y luego se traslada.
        val trial = base.copy(
            shape = shape, widthMm = width, turnsLeft = left, directionDeg = quarter * 90.0,
            location = BimPoint2(0.0, 0.0), holeLengthMm = null, holeWidthMm = null
        )
        val points = BimBuildingGeometry.steps(trial).flatMap { it.ring }
        val u0 = points.minOf { it.xMm }
        val u1 = points.maxOf { it.xMm }
        val v0 = points.minOf { it.yMm }
        val v1 = points.maxOf { it.yMm }
        val spareU = cell.widthMm - (u1 - u0)
        val spareV = cell.depthMm - (v1 - v0)
        if (spareU < -0.5 || spareV < -0.5) return null
        // Sentido de subida y lado por el que se entra.
        val alongU = quarter % 2 == 0
        val forward = quarter < 2
        val spare = if (alongU) spareU else spareV
        val startWall = when (quarter) {
            0 -> cell.wallMinU
            1 -> cell.wallMinV
            2 -> cell.wallMaxU
            else -> cell.wallMaxV
        }
        if (startWall && spare < ACCESS_MM - 0.5) return null
        // Al fondo en el sentido de subida; de lado, contra un muro si lo hay.
        fun side(min: Double, max: Double, low: Double, high: Double, wallLow: Boolean, wallHigh: Boolean) =
            if (!wallLow && wallHigh) max - high else min - low
        val du = if (alongU) {
            if (forward) cell.maxU - u1 else cell.minU - u0
        } else side(cell.minU, cell.maxU, u0, u1, cell.wallMinU, cell.wallMaxU)
        val dv = if (!alongU) {
            if (forward) cell.maxV - v1 else cell.minV - v0
        } else side(cell.minV, cell.maxV, v0, v1, cell.wallMinV, cell.wallMaxV)
        val a = Math.toRadians(cell.angleDeg)
        // La arrancada está en el origen de la prueba, así que su posición es el desplazamiento.
        fun clean(value: Double) = Math.round(value * 1000.0) / 1000.0
        val location = BimPoint2(clean(du * cos(a) - dv * sin(a)), clean(du * sin(a) + dv * cos(a)))
        val score = (if (startWall) 0.0 else 100000.0) + spare + width
        return score to trial.copy(location = location, directionDeg = (quarter * 90.0 + cell.angleDeg) % 360.0)
    }
}
