package com.personal.laserplan.geometry.bim

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/** Restricciones direccionales independientes de la interfaz y del motor Snap. */
object BimAngularConstraint {
    private const val EPS = 1e-10

    /** Proyecta el cursor a la dirección horizontal/vertical más cercana. */
    fun ortho(reference: BimPoint2, target: BimPoint2): BimPoint2 =
        constrain(reference, target, 90.0)

    /** Proyecta el cursor al múltiplo más cercano de un incremento angular válido. */
    fun polar(reference: BimPoint2, target: BimPoint2, stepDegrees: Double): BimPoint2 {
        require(stepDegrees.isFinite() && stepDegrees > 0.0 && stepDegrees <= 180.0) {
            "El incremento polar debe estar entre 0° y 180°."
        }
        return constrain(reference, target, stepDegrees)
    }

    private fun constrain(reference: BimPoint2, target: BimPoint2, step: Double): BimPoint2 {
        val dx = target.xMm - reference.xMm
        val dy = target.yMm - reference.yMm
        if (!dx.isFinite() || !dy.isFinite() || (dx == 0.0 && dy == 0.0)) return target
        var angle = Math.toDegrees(atan2(dy, dx))
        if (angle < 0.0) angle += 360.0
        val index = floor(angle / step + 0.5)
        val snappedAngle = Math.toRadians((index * step) % 360.0)
        val ux = cos(snappedAngle)
        val uy = sin(snappedAngle)
        val distance = dx * ux + dy * uy
        if (distance <= EPS) return target
        val exactX = when {
            kotlin.math.abs(ux) <= EPS -> 0.0
            kotlin.math.abs(uy) <= EPS -> distance * if (ux > 0.0) 1.0 else -1.0
            else -> distance * ux
        }
        val exactY = when {
            kotlin.math.abs(uy) <= EPS -> 0.0
            kotlin.math.abs(ux) <= EPS -> distance * if (uy > 0.0) 1.0 else -1.0
            else -> distance * uy
        }
        return BimPoint2(reference.xMm + exactX, reference.yMm + exactY)
    }

    /** Conserva la dirección resuelta y aplica una longitud exacta en mm. */
    fun withLength(reference: BimPoint2, target: BimPoint2, lengthMm: Double): BimPoint2 {
        require(lengthMm.isFinite() && lengthMm > 0.0) { "La longitud debe ser positiva y finita." }
        val dx = target.xMm - reference.xMm
        val dy = target.yMm - reference.yMm
        val length = kotlin.math.hypot(dx, dy)
        if (!length.isFinite() || length <= EPS) return target
        return BimPoint2(
            reference.xMm + dx / length * lengthMm,
            reference.yMm + dy / length * lengthMm
        )
    }

    /**
     * Una referencia geométrica explícita prevalece sobre Orto/Polar.
     * Rejilla, alineación, eje y cara son referencias auxiliares y sí se restringen.
     */
    fun applyToSnap(
        reference: BimPoint2?,
        result: BimSnapResult,
        orthoEnabled: Boolean,
        polarEnabled: Boolean,
        polarStepDegrees: Double
    ): BimSnapResult {
        if (reference == null || (!orthoEnabled && !polarEnabled)) return result
        val kind = result.candidate?.kind
        val auxiliary = setOf(
            BimSnapKind.GRID, BimSnapKind.ALIGNMENT, BimSnapKind.ON_AXIS,
            BimSnapKind.FACE, BimSnapKind.TRACKING
        )
        if (kind != null && kind !in auxiliary) return result
        val constrained = if (orthoEnabled) ortho(reference, result.point)
            else polar(reference, result.point, polarStepDegrees)
        val candidate = result.candidate?.takeIf { it.point.distanceTo(constrained) <= EPS }
        return BimSnapResult(constrained, candidate)
    }
}
