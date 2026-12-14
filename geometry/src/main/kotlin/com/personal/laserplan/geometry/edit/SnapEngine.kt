package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.GeometryElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Tipo de candidato de snapping. El orden de declaración no define prioridad;
 * la prioridad se asigna en [SnapEngine].
 */
enum class SnapKind {
    VERTEX,
    WALL_ENDPOINT,
    MIDPOINT,
    INTERSECTION,
    WALL_AXIS,
    WALL_FACE,
    OPENING_EDGE,
    OPENING_CENTER,
    PERPENDICULAR,
    EXTENSION,
    GRID,
    ALIGNMENT
}

/**
 * Candidato de snapping con su punto resuelto y los elementos de origen
 * (para indicadores visuales y reutilización de identidad).
 */
data class SnapCandidate(
    val point: Point2D,
    val kind: SnapKind,
    val sourceIds: List<GeometryId>,
    val distanceMm: Double,
    val priority: Int
)

/**
 * Contexto de snapping durante el dibujo.
 *
 * @param referencePoint punto de referencia (p. ej. inicio de pared) para
 * perpendicular y alineaciones.
 * @param alignmentAnglesDeg direcciones permitidas de alineación; si está
 * vacío no se generan candidatos de alineación.
 * @param extensionLimitMm distancia máxima más allá de un extremo de pared
 * para candidatos de extensión.
 */
data class SnapContext(
    val gridMm: Double = 100.0,
    val gridEnabled: Boolean = true,
    val referencePoint: Point2D? = null,
    val alignmentAnglesDeg: List<Double> = emptyList(),
    val extensionLimitMm: Double = DEFAULT_EXTENSION_LIMIT_MM
) {
    companion object {
        const val DEFAULT_EXTENSION_LIMIT_MM: Double = 500.0
        val ORTHO_45_ANGLES: List<Double> =
            listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0)
    }
}

data class SnapResult(
    val point: Point2D,
    val candidate: SnapCandidate?
) {
    val isSnapped: Boolean get() = candidate != null
}

/**
 * Motor de snapping geométrico puro e independiente de Android.
 *
 * Prioridad determinista: puntos explícitos (vértice, extremo, intersección,
 * punto medio, bordes/centro de hueco) > curvas (eje, cara, perpendicular,
 * extensión) > alineación > rejilla. Dentro de la misma prioridad gana la
 * distancia menor y, en empate, el ID de origen menor. La rejilla y la
 * alineación actúan como fallback cuando no hay un candidato más prioritario
 * dentro de la tolerancia.
 */
object SnapEngine {

    private const val PRIORITY_VERTEX = 100
    private const val PRIORITY_WALL_ENDPOINT = 95
    private const val PRIORITY_INTERSECTION = 90
    private const val PRIORITY_MIDPOINT = 85
    private const val PRIORITY_OPENING_EDGE = 80
    private const val PRIORITY_OPENING_CENTER = 75
    private const val PRIORITY_PERPENDICULAR = 65
    private const val PRIORITY_WALL_AXIS = 60
    private const val PRIORITY_WALL_FACE = 58
    private const val PRIORITY_EXTENSION = 40
    private const val PRIORITY_ALIGNMENT = 25
    private const val PRIORITY_GRID = 20

    private const val EPS = GeometryTolerances.GEOMETRIC_EPSILON

    fun snap(
        model: GeometryModel,
        cursor: Point2D,
        toleranceMm: Double,
        context: SnapContext = SnapContext()
    ): SnapResult = snap(model.snapshot(), cursor, toleranceMm, context)

    fun snap(
        elements: Map<GeometryId, GeometryElement>,
        cursor: Point2D,
        toleranceMm: Double,
        context: SnapContext = SnapContext()
    ): SnapResult {
        require(toleranceMm > 0 && toleranceMm.isFinite()) {
            "La tolerancia de snap debe ser positiva y finita: $toleranceMm mm"
        }

        val candidates = mutableListOf<SnapCandidate>()

        val vertices = elements.values.filterIsInstance<VertexElement>()
            .sortedBy { it.id.value }
        val walls = elements.values.filterIsInstance<WallElement>()
            .sortedBy { it.id.value }
        val openings = elements.values.filterIsInstance<WallOpeningElement>()
            .sortedBy { it.id.value }

        fun add(
            point: Point2D,
            kind: SnapKind,
            priority: Int,
            sourceIds: List<GeometryId>,
            forceEligible: Boolean = false
        ) {
            val distance = cursor.distanceTo(point)
            if (!forceEligible && distance > toleranceMm) return
            candidates.add(
                SnapCandidate(
                    point = point,
                    kind = kind,
                    sourceIds = sourceIds,
                    distanceMm = distance,
                    priority = priority
                )
            )
        }

        // Puntos explícitos: vértices.
        for (vertex in vertices) {
            add(vertex.position, SnapKind.VERTEX, PRIORITY_VERTEX, listOf(vertex.id))
        }

        // Extremos, punto medio, eje y caras de pared.
        for (wall in walls) {
            add(wall.axis.start, SnapKind.WALL_ENDPOINT, PRIORITY_WALL_ENDPOINT, listOf(wall.id))
            add(wall.axis.end, SnapKind.WALL_ENDPOINT, PRIORITY_WALL_ENDPOINT, listOf(wall.id))
            add(wall.axis.midpoint, SnapKind.MIDPOINT, PRIORITY_MIDPOINT, listOf(wall.id))

            val onAxis = PlanGeometry.projectPointOnSegment(wall.axis, cursor)
            add(onAxis, SnapKind.WALL_AXIS, PRIORITY_WALL_AXIS, listOf(wall.id))

            for (face in WallFace.values()) {
                val faceStart = PlanGeometry.facePoint(wall, wall.axis.start, face)
                val faceEnd = PlanGeometry.facePoint(wall, wall.axis.end, face)
                val faceSegment = Segment(faceStart, faceEnd)
                val onFace = PlanGeometry.projectPointOnSegment(faceSegment, cursor)
                add(onFace, SnapKind.WALL_FACE, PRIORITY_WALL_FACE, listOf(wall.id))
            }
        }

        // Aristas y centro de huecos.
        for (opening in openings) {
            val placement = opening.placement
            add(placement.start, SnapKind.OPENING_EDGE, PRIORITY_OPENING_EDGE, listOf(opening.id))
            add(placement.end, SnapKind.OPENING_EDGE, PRIORITY_OPENING_EDGE, listOf(opening.id))
            val center = Point2D(
                (placement.start.x + placement.end.x) / 2.0,
                (placement.start.y + placement.end.y) / 2.0
            )
            add(center, SnapKind.OPENING_CENTER, PRIORITY_OPENING_CENTER, listOf(opening.id))
        }

        // Intersecciones válidas entre ejes de paredes (solo segmentos).
        for (i in walls.indices) {
            for (j in i + 1 until walls.size) {
                val wallA = walls[i]
                val wallB = walls[j]
                val intersection = PlanGeometry.segmentIntersection(wallA.axis, wallB.axis)
                    ?: continue
                val sources = listOf(wallA.id, wallB.id).sortedBy { it.value }
                add(intersection, SnapKind.INTERSECTION, PRIORITY_INTERSECTION, sources)
            }
        }

        // Perpendicular desde el punto de referencia sobre el eje de cada pared.
        val reference = context.referencePoint
        if (reference != null) {
            for (wall in walls) {
                val foot = PlanGeometry.projectPointOnLine(wall.axis, reference)
                if (!PlanGeometry.pointOnSegment(wall.axis, foot)) continue
                add(foot, SnapKind.PERPENDICULAR, PRIORITY_PERPENDICULAR, listOf(wall.id))
            }
        }

        // Extensión limitada de ejes más allá de sus extremos.
        for (wall in walls) {
            val start = wall.axis.start
            val end = wall.axis.end
            val dx = end.x - start.x
            val dy = end.y - start.y
            val length = hypot(dx, dy)
            if (length <= EPS) continue
            val ux = dx / length
            val uy = dy / length
            val along = (cursor.x - start.x) * ux + (cursor.y - start.y) * uy
            val t = along / length
            if (t >= -EPS && t <= 1.0 + EPS) continue
            val extensionDistance = if (t < 0.0) -along else along - length
            if (extensionDistance > context.extensionLimitMm) continue
            val point = Point2D(start.x + ux * along, start.y + uy * along)
            add(point, SnapKind.EXTENSION, PRIORITY_EXTENSION, listOf(wall.id))
        }

        // Alineación desde el punto de referencia en las direcciones permitidas.
        if (reference != null && context.alignmentAnglesDeg.isNotEmpty()) {
            for (angleDeg in context.alignmentAnglesDeg) {
                val radians = Math.toRadians(angleDeg)
                val ux = cos(radians)
                val uy = sin(radians)
                val along = (cursor.x - reference.x) * ux + (cursor.y - reference.y) * uy
                val point = Point2D(reference.x + ux * along, reference.y + uy * along)
                add(
                    point,
                    SnapKind.ALIGNMENT,
                    PRIORITY_ALIGNMENT,
                    emptyList(),
                    forceEligible = true
                )
            }
        }

        // Rejilla como fallback.
        if (context.gridEnabled && context.gridMm > 0.0 && context.gridMm.isFinite()) {
            val gridPoint = Snapping.snapToGrid(cursor, context.gridMm)
            add(
                gridPoint,
                SnapKind.GRID,
                PRIORITY_GRID,
                emptyList(),
                forceEligible = true
            )
        }

        if (candidates.isEmpty()) {
            return SnapResult(cursor, null)
        }

        val best = candidates.minWithOrNull(compareCandidates)
        return if (best == null) SnapResult(cursor, null) else SnapResult(best.point, best)
    }

    /**
     * Orden determinista de candidatos:
     * prioridad descendente, distancia ascendente, IDs de origen ascendentes
     * y tipo como último desempate.
     */
    private val compareCandidates: Comparator<SnapCandidate> =
        Comparator<SnapCandidate> { a, b ->
            val priorityCompare = b.priority.compareTo(a.priority)
            if (priorityCompare != 0) return@Comparator priorityCompare
            val distanceCompare = a.distanceMm.compareTo(b.distanceMm)
            if (distanceCompare != 0) return@Comparator distanceCompare
            val sourceCompare = compareSourceIds(a.sourceIds, b.sourceIds)
            if (sourceCompare != 0) return@Comparator sourceCompare
            a.kind.ordinal.compareTo(b.kind.ordinal)
        }

    private fun compareSourceIds(a: List<GeometryId>, b: List<GeometryId>): Int {
        val common = minOf(a.size, b.size)
        for (i in 0 until common) {
            val result = a[i].value.compareTo(b[i].value)
            if (result != 0) return result
        }
        return a.size.compareTo(b.size)
    }
}
