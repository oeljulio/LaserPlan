package com.personal.laserplan.geometry.bim

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot

/**
 * Esquina en L: al salir del extremo de un muro con un giro cercano a 90°, el
 * trazo se ajusta a la perpendicular exacta de ese muro, sea cual sea su ángulo.
 */
object BimCornerSnap {
    const val TOLERANCE_DEGREES = 10.0

    /**
     * [target] llevado a la perpendicular de un muro que termina en [start]; nulo
     * si ninguno queda dentro del margen. [start] puede estar en una cara o
     * esquina del muro, por eso se admite hasta un grosor de distancia.
     */
    fun perpendicular(
        document: BimDocument,
        levelId: BimLevelId,
        start: BimPoint2,
        target: BimPoint2,
        toleranceDegrees: Double = TOLERANCE_DEGREES
    ): BimPoint2? {
        val dx = target.xMm - start.xMm
        val dy = target.yMm - start.yMm
        val distance = hypot(dx, dy)
        if (!distance.isFinite() || distance < 1.0) return null
        var best: BimPoint2? = null
        var bestDeviation = toleranceDegrees
        document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }.forEach { wall ->
            val a = document.node(wall.startNodeId)?.position ?: return@forEach
            val b = document.node(wall.endNodeId)?.position ?: return@forEach
            if (minOf(a.distanceTo(start), b.distanceTo(start)) > wall.thicknessMm) return@forEach
            val length = a.distanceTo(b)
            if (length <= 0.0) return@forEach
            val nx = -(b.yMm - a.yMm) / length
            val ny = (b.xMm - a.xMm) / length
            val along = dx * nx + dy * ny
            val deviation = Math.toDegrees(acos((abs(along) / distance).coerceIn(0.0, 1.0)))
            if (deviation <= bestDeviation) {
                bestDeviation = deviation
                best = BimPoint2(start.xMm + nx * along, start.yMm + ny * along)
            }
        }
        return best
    }
}
