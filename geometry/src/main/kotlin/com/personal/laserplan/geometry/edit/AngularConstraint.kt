package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.Point2D
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.floor
import kotlin.math.sqrt

/**
 * Restricción angular pura del modo ORTO.
 *
 * ORTO no es ortogonalidad exclusiva de 90°: permite incrementos de 45°
 * (0°, 45°, 90°, 135°, 180°, 225°, 270° y 315°) respecto de una referencia.
 * La restricción es independiente de [SnapEngine]: se aplica después del
 * snapping y nunca genera ni modifica candidatos de snap.
 */
object AngularConstraint {

    val ORTHO_45_DEGREES: List<Double> = listOf(
        0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0
    )

    private const val STEP_RAD = PI / 4.0
    private val DIAGONAL = 1.0 / sqrt(2.0)

    // Direcciones unitarias exactas para evitar residuos de sin/cos en ejes.
    private val DIRECTIONS = arrayOf(
        doubleArrayOf(1.0, 0.0),
        doubleArrayOf(DIAGONAL, DIAGONAL),
        doubleArrayOf(0.0, 1.0),
        doubleArrayOf(-DIAGONAL, DIAGONAL),
        doubleArrayOf(-1.0, 0.0),
        doubleArrayOf(-DIAGONAL, -DIAGONAL),
        doubleArrayOf(0.0, -1.0),
        doubleArrayOf(DIAGONAL, -DIAGONAL)
    )

    /**
     * Proyecta [target] sobre la semirrecta que parte de [reference] en la
     * dirección de 45° más cercana. Si no hay dirección definida (ambos puntos
     * coinciden), devuelve [target] sin alterarlo. En empate exacto a 22,5°
     * redondea hacia el siguiente ángulo en sentido antihorario.
     */
    fun constrain(reference: Point2D, target: Point2D): Point2D {
        val dx = target.x - reference.x
        val dy = target.y - reference.y
        if (!dx.isFinite() || !dy.isFinite()) return target
        if (dx == 0.0 && dy == 0.0) return target
        var angle = atan2(dy, dx)
        if (angle < 0.0) angle += 2.0 * PI
        val index = ((floor(angle / STEP_RAD + 0.5).toInt() % 8) + 8) % 8
        val ux = DIRECTIONS[index][0]
        val uy = DIRECTIONS[index][1]
        val along = dx * ux + dy * uy
        if (along <= 0.0) return target
        return Point2D(reference.x + ux * along, reference.y + uy * along)
    }

    fun apply(reference: Point2D?, target: Point2D, enabled: Boolean): Point2D =
        if (!enabled || reference == null) target else constrain(reference, target)

    /**
     * Indica si un candidato de snap representa un ajuste explícito a una
     * referencia geométrica (y no un fallback de rejilla/alineación).
     */
    fun isExplicitGeometricReference(kind: SnapKind): Boolean =
        kind != SnapKind.GRID && kind != SnapKind.ALIGNMENT

    /**
     * Composicion determinista de ORTO con el resultado de SNAP:
     * - Un ajuste explícito a una referencia geométrica se preserva tal cual;
     *   el snap explícito tiene prioridad y no se deforma para forzar un ángulo.
     * - Sin snap o con fallback (rejilla/alineación), el punto se restringe a
     *   la dirección de 45° más cercana respecto de [reference]. El candidato
     *   solo se conserva si el punto restringido coincide con el punto de snap.
     */
    fun applyToSnap(
        reference: Point2D?,
        snap: SnapResult,
        enabled: Boolean
    ): SnapResult {
        if (!enabled || reference == null) return snap
        val candidate = snap.candidate
        if (candidate != null && isExplicitGeometricReference(candidate.kind)) {
            return snap
        }
        val constrained = constrain(reference, snap.point)
        val keptCandidate = candidate?.takeIf {
            it.point.distanceTo(constrained) <= GeometryTolerances.GEOMETRIC_EPSILON
        }
        return SnapResult(constrained, keptCandidate)
    }
}
