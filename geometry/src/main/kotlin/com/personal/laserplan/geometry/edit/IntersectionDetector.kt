package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.WallElement
import kotlin.math.abs

/**
 * Clasificación de una intersección válida de segmentos.
 *
 * - L: esquina ortogonal entre extremos de dos segmentos.
 * - T: extremo de un segmento sobre el interior de otro, ortogonal.
 * - CROSS: cruce ortogonal interior-interior (+).
 * - OBLIQUE: cualquier intersección no ortogonal.
 */
enum class IntersectionKind {
    L,
    T,
    CROSS,
    OBLIQUE
}

/**
 * Intersección válida entre dos segmentos (o entre una pared y un segmento
 * propuesto, en cuyo caso `wallB` es null). Solo representa intersecciones de
 * segmentos, nunca de rectas infinitas.
 */
data class PlanIntersection(
    val wallA: GeometryId?,
    val wallB: GeometryId?,
    val point: Point2D,
    val kind: IntersectionKind,
    val angleDeg: Double,
    val aIsEndpoint: Boolean,
    val bIsEndpoint: Boolean
) {
    val sourceIds: List<GeometryId>
        get() = listOfNotNull(wallA, wallB).sortedBy { it.value }
}

/**
 * Detección y clasificación de intersecciones de segmentos entre ejes de
 * paredes y proyecciones/ajustes sobre paredes.
 */
object IntersectionDetector {

    const val DEFAULT_ANGLE_TOLERANCE_DEG: Double = 1.0

    /**
     * Clasifica la intersección de dos segmentos si existe dentro de ambos.
     */
    fun classify(
        wallA: GeometryId?,
        segmentA: Segment,
        wallB: GeometryId?,
        segmentB: Segment,
        endpointToleranceMm: Double = GeometryTolerances.VERTEX_IDENTITY_MM,
        angleToleranceDeg: Double = DEFAULT_ANGLE_TOLERANCE_DEG
    ): PlanIntersection? {
        val point = PlanGeometry.segmentIntersection(segmentA, segmentB) ?: return null
        val angle = PlanGeometry.acuteAngleDegrees(segmentA, segmentB)
        val orthogonal = abs(angle - 90.0) <= angleToleranceDeg
        val aEndpoint = point.distanceTo(segmentA.start) <= endpointToleranceMm ||
            point.distanceTo(segmentA.end) <= endpointToleranceMm
        val bEndpoint = point.distanceTo(segmentB.start) <= endpointToleranceMm ||
            point.distanceTo(segmentB.end) <= endpointToleranceMm

        val kind = when {
            !orthogonal -> IntersectionKind.OBLIQUE
            aEndpoint && bEndpoint -> IntersectionKind.L
            aEndpoint != bEndpoint -> IntersectionKind.T
            else -> IntersectionKind.CROSS
        }

        return PlanIntersection(
            wallA = wallA,
            wallB = wallB,
            point = point,
            kind = kind,
            angleDeg = angle,
            aIsEndpoint = aEndpoint,
            bIsEndpoint = bEndpoint
        )
    }

    /**
     * Devuelve las intersecciones válidas de un segmento propuesto con los
     * ejes de las paredes existentes. No detecta intersecciones de rectas
     * infinitas fuera de los segmentos.
     */
    fun intersectionsWithPlan(
        elements: Map<GeometryId, GeometryElement>,
        proposed: Segment,
        endpointToleranceMm: Double = GeometryTolerances.VERTEX_IDENTITY_MM,
        angleToleranceDeg: Double = DEFAULT_ANGLE_TOLERANCE_DEG
    ): List<PlanIntersection> {
        val walls = elements.values.filterIsInstance<WallElement>()
            .sortedBy { it.id.value }
        val result = mutableListOf<PlanIntersection>()
        for (wall in walls) {
            val classified = classify(
                wallA = wall.id,
                segmentA = wall.axis,
                wallB = null,
                segmentB = proposed,
                endpointToleranceMm = endpointToleranceMm,
                angleToleranceDeg = angleToleranceDeg
            ) ?: continue
            result.add(classified)
        }
        return result
    }

    /**
     * Devuelve todas las intersecciones válidas entre ejes de paredes del
     * plano, con orden determinista.
     */
    fun intersectionsInPlan(
        elements: Map<GeometryId, GeometryElement>,
        endpointToleranceMm: Double = GeometryTolerances.VERTEX_IDENTITY_MM,
        angleToleranceDeg: Double = DEFAULT_ANGLE_TOLERANCE_DEG
    ): List<PlanIntersection> {
        val walls = elements.values.filterIsInstance<WallElement>()
            .sortedBy { it.id.value }
        val result = mutableListOf<PlanIntersection>()
        for (i in walls.indices) {
            for (j in i + 1 until walls.size) {
                val wallA = walls[i]
                val wallB = walls[j]
                val classified = classify(
                    wallA = wallA.id,
                    segmentA = wallA.axis,
                    wallB = wallB.id,
                    segmentB = wallB.axis,
                    endpointToleranceMm = endpointToleranceMm,
                    angleToleranceDeg = angleToleranceDeg
                ) ?: continue
                result.add(classified)
            }
        }
        return result
    }

    /**
     * Ajusta un punto a la intersección o proyección más cercana sobre el
     * plano (sin rejilla ni alineación), o devuelve null si no hay ninguna
     * dentro de la tolerancia.
     */
    fun adjustPoint(
        elements: Map<GeometryId, GeometryElement>,
        point: Point2D,
        toleranceMm: Double
    ): SnapResult? {
        val result = SnapEngine.snap(
            elements = elements,
            cursor = point,
            toleranceMm = toleranceMm,
            context = SnapContext(
                gridEnabled = false,
                alignmentAnglesDeg = emptyList()
            )
        )
        return if (result.isSnapped) result else null
    }
}
