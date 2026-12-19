package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionOpeningEdge
import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.OpeningEdgeRef
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallFaceRef
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.WallPointRef
import kotlin.math.abs

/**
 * Resultado del snapping de un ancla de cota.
 *
 * El punto devuelto coincide siempre con el punto resuelto por el ancla.
 */
data class DimensionAnchorSnap(
    val anchor: DimensionAnchor,
    val point: Point2D,
    val kind: SnapKind,
    val sourceIds: List<GeometryId>,
    val distanceMm: Double
)

/**
 * Motor de snapping específico para anclas de cota.
 *
 * Busca anclas tipadas estables dentro de la tolerancia: vértice, borde de
 * hueco, cara de pared o punto sobre el eje de pared. No usa rejilla ni
 * alineaciones porque no constituyen un ancla persistente.
 */
object DimensionAnchorSnapper {

    fun snap(
        elements: Map<GeometryId, GeometryElement>,
        cursor: Point2D,
        toleranceMm: Double
    ): DimensionAnchorSnap? {
        require(toleranceMm > 0 && toleranceMm.isFinite()) {
            "La tolerancia de snapping debe ser positiva y finita: $toleranceMm mm"
        }

        // Los comparadores de cada fase desempatan por ID (y cara/borde), por lo
        // que no es necesario ordenar las listas de entrada en cada llamada.
        val vertices = elements.values.filterIsInstance<VertexElement>()
        val walls = elements.values.filterIsInstance<WallElement>()
        val openings = elements.values.filterIsInstance<WallOpeningElement>()

        // 1. Vértices: prioridad máxima si están dentro de la tolerancia.
        val vertexCandidates = vertices.mapNotNull { vertex ->
            val distance = vertex.position.distanceTo(cursor)
            if (distance > toleranceMm) return@mapNotNull null
            DimensionAnchorSnap(
                anchor = VertexRef(vertex.id),
                point = vertex.position,
                kind = SnapKind.VERTEX,
                sourceIds = listOf(vertex.id),
                distanceMm = distance
            )
        }
        vertexCandidates.minWithOrNull(
            compareBy<DimensionAnchorSnap>(
                { it.distanceMm },
                { it.sourceIds.first().value }
            )
        )?.let { return it }

        // 2. Bordes de hueco (START/END) a partir del span derivado.
        val openingCandidates = ArrayList<DimensionAnchorSnap>()
        for (opening in openings) {
            val wall = elements[opening.wallId] as? WallElement ?: continue
            val span = PlanGeometry.openingSpan(
                wall,
                opening.offsetFromStartMm,
                opening.widthMm
            )
            val startDistance = span.start.distanceTo(cursor)
            if (startDistance <= toleranceMm) {
                openingCandidates.add(
                    DimensionAnchorSnap(
                        anchor = OpeningEdgeRef(
                            opening.id,
                            DimensionOpeningEdge.START
                        ),
                        point = span.start,
                        kind = SnapKind.OPENING_EDGE,
                        sourceIds = listOf(opening.id),
                        distanceMm = startDistance
                    )
                )
            }
            val endDistance = span.end.distanceTo(cursor)
            if (endDistance <= toleranceMm) {
                openingCandidates.add(
                    DimensionAnchorSnap(
                        anchor = OpeningEdgeRef(
                            opening.id,
                            DimensionOpeningEdge.END
                        ),
                        point = span.end,
                        kind = SnapKind.OPENING_EDGE,
                        sourceIds = listOf(opening.id),
                        distanceMm = endDistance
                    )
                )
            }
        }
        openingCandidates.minWithOrNull(
            compareBy<DimensionAnchorSnap>(
                { it.distanceMm },
                { it.sourceIds.first().value },
                { (it.anchor as OpeningEdgeRef).edge.ordinal }
            )
        )?.let { return it }

        // 3. Caras de pared.
        val faceCandidates = ArrayList<DimensionAnchorSnap>()
        for (wall in walls) {
            for (face in WallFace.entries) {
                val faceStart = PlanGeometry.facePoint(wall, wall.axis.start, face)
                val faceEnd = PlanGeometry.facePoint(wall, wall.axis.end, face)
                val projected = PlanGeometry.projectPointOnSegment(
                    Segment(faceStart, faceEnd),
                    cursor
                )
                val axisPoint = PlanGeometry.projectPointOnSegment(wall.axis, projected)
                val offset = PlanGeometry.projectOnSegment(wall.axis, axisPoint)
                val resolvedFacePoint = PlanGeometry.facePoint(wall, axisPoint, face)
                val distance = cursor.distanceTo(resolvedFacePoint)
                if (distance <= toleranceMm) {
                    faceCandidates.add(
                        DimensionAnchorSnap(
                            anchor = WallFaceRef(wall.id, face, offset),
                            point = resolvedFacePoint,
                            kind = SnapKind.WALL_FACE,
                            sourceIds = listOf(wall.id),
                            distanceMm = distance
                        )
                    )
                }
            }
        }

        // 4. Eje de pared.
        val axisCandidates = ArrayList<DimensionAnchorSnap>()
        for (wall in walls) {
            val projected = PlanGeometry.projectPointOnSegment(wall.axis, cursor)
            val distance = cursor.distanceTo(projected)
            if (distance <= toleranceMm) {
                val offset = PlanGeometry.projectOnSegment(wall.axis, projected)
                axisCandidates.add(
                    DimensionAnchorSnap(
                        anchor = WallPointRef(wall.id, offset),
                        point = projected,
                        kind = SnapKind.WALL_AXIS,
                        sourceIds = listOf(wall.id),
                        distanceMm = distance
                    )
                )
            }
        }

        val bestFace = faceCandidates.minWithOrNull(
            compareBy<DimensionAnchorSnap>(
                { it.distanceMm },
                { it.sourceIds.first().value },
                { (it.anchor as WallFaceRef).face.ordinal }
            )
        )
        val bestAxis = axisCandidates.minWithOrNull(
            compareBy<DimensionAnchorSnap>(
                { it.distanceMm },
                { it.sourceIds.first().value }
            )
        )
        return when {
            bestFace == null -> bestAxis
            bestAxis == null -> bestFace
            else -> {
                // En empate (dentro del epsilon) se prefiere la cara.
                val difference = bestFace.distanceMm - bestAxis.distanceMm
                if (difference <= GeometryTolerances.GEOMETRIC_EPSILON) {
                    bestFace
                } else {
                    bestAxis
                }
            }
        }
    }

    fun snap(
        model: GeometryModel,
        cursor: Point2D,
        toleranceMm: Double
    ): DimensionAnchorSnap? = snap(model.snapshot(), cursor, toleranceMm)
}
