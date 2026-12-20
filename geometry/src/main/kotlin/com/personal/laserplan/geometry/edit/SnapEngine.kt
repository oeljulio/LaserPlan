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
        val ORTHO_45_ANGLES: List<Double> = AngularConstraint.ORTHO_45_DEGREES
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
        context: SnapContext = SnapContext(),
        excludedIds: Set<GeometryId> = emptySet()
    ): SnapResult {
        require(toleranceMm > 0 && toleranceMm.isFinite()) {
            "La tolerancia de snap debe ser positiva y finita: $toleranceMm mm"
        }

        // Mejor candidato acumulado sin construir objetos por candidato
        // descartado. El orden de comparación es el histórico: prioridad
        // descendente, distancia ascendente, IDs de origen ascendentes y tipo.
        var bestPoint: Point2D? = null
        var bestKind: SnapKind? = null
        var bestPriority = Int.MIN_VALUE
        var bestDistance = Double.POSITIVE_INFINITY
        var bestFirstSource: GeometryId? = null
        var bestSecondSource: GeometryId? = null

        fun consider(
            point: Point2D,
            kind: SnapKind,
            priority: Int,
            firstSource: GeometryId? = null,
            secondSource: GeometryId? = null,
            forceEligible: Boolean = false,
            knownDistance: Double? = null
        ) {
            val distance = knownDistance ?: cursor.distanceTo(point)
            if (!forceEligible && distance > toleranceMm) return
            val currentKind = bestKind
            val better = if (currentKind == null) {
                true
            } else when {
                priority != bestPriority -> priority > bestPriority
                distance != bestDistance -> distance < bestDistance
                else -> {
                    val sourceCompare = compareSourceIds(
                        firstSource,
                        secondSource,
                        bestFirstSource,
                        bestSecondSource
                    )
                    if (sourceCompare != 0) {
                        sourceCompare < 0
                    } else {
                        kind.ordinal < currentKind.ordinal
                    }
                }
            }
            if (better) {
                bestPoint = point
                bestKind = kind
                bestPriority = priority
                bestDistance = distance
                bestFirstSource = firstSource
                bestSecondSource = secondSource
            }
        }

        // Puntos explícitos: vértices.
        for (element in elements.values) {
            if (!element.visible) continue
            if (element is VertexElement && element.id !in excludedIds) {
                consider(element.position, SnapKind.VERTEX, PRIORITY_VERTEX, element.id)
            }
        }

        val reference = context.referencePoint
        val nearWalls = ArrayList<WallElement>()

        // Extremos, punto medio, eje, caras, perpendicular y extensión de pared.
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallElement || element.id in excludedIds) continue
            val axis = element.axis
            consider(axis.start, SnapKind.WALL_ENDPOINT, PRIORITY_WALL_ENDPOINT, element.id)
            consider(axis.end, SnapKind.WALL_ENDPOINT, PRIORITY_WALL_ENDPOINT, element.id)
            consider(axis.midpoint, SnapKind.MIDPOINT, PRIORITY_MIDPOINT, element.id)

            val onAxis = PlanGeometry.projectPointOnSegment(axis, cursor)
            val axisDistance = cursor.distanceTo(onAxis)
            consider(
                onAxis,
                SnapKind.WALL_AXIS,
                PRIORITY_WALL_AXIS,
                element.id,
                knownDistance = axisDistance
            )
            // Si el cursor está más lejos que la tolerancia del eje, ninguna
            // intersección sobre ese segmento puede caer dentro de la tolerancia
            // (se conserva un epsilon para no perder casos límite por redondeo).
            if (axisDistance <= toleranceMm + EPS) nearWalls.add(element)

            val normal = PlanGeometry.leftNormal(element)
            val halfThickness = element.thicknessMm / 2.0
            for (face in WallFace.entries) {
                val offset = if (face == WallFace.LEFT) halfThickness else -halfThickness
                val faceStart = Point2D(
                    axis.start.x + normal.x * offset,
                    axis.start.y + normal.y * offset
                )
                val faceEnd = Point2D(
                    axis.end.x + normal.x * offset,
                    axis.end.y + normal.y * offset
                )
                val onFace = PlanGeometry.projectPointOnSegment(
                    Segment(faceStart, faceEnd),
                    cursor
                )
                consider(onFace, SnapKind.WALL_FACE, PRIORITY_WALL_FACE, element.id)
            }

            if (reference != null) {
                val foot = PlanGeometry.projectPointOnLine(axis, reference)
                if (PlanGeometry.pointOnSegment(axis, foot)) {
                    consider(foot, SnapKind.PERPENDICULAR, PRIORITY_PERPENDICULAR, element.id)
                }
            }

            val start = axis.start
            val end = axis.end
            val dx = end.x - start.x
            val dy = end.y - start.y
            val length = hypot(dx, dy)
            if (length > EPS) {
                val ux = dx / length
                val uy = dy / length
                val along = (cursor.x - start.x) * ux + (cursor.y - start.y) * uy
                val t = along / length
                if (t < -EPS || t > 1.0 + EPS) {
                    val extensionDistance = if (t < 0.0) -along else along - length
                    if (extensionDistance <= context.extensionLimitMm) {
                        val point = Point2D(start.x + ux * along, start.y + uy * along)
                        consider(point, SnapKind.EXTENSION, PRIORITY_EXTENSION, element.id)
                    }
                }
            }
        }

        // Aristas y centro de huecos.
        for (element in elements.values) {
            if (!element.visible) continue
            if (element !is WallOpeningElement || element.id in excludedIds) continue
            val placement = element.placement
            consider(placement.start, SnapKind.OPENING_EDGE, PRIORITY_OPENING_EDGE, element.id)
            consider(placement.end, SnapKind.OPENING_EDGE, PRIORITY_OPENING_EDGE, element.id)
            val center = Point2D(
                (placement.start.x + placement.end.x) / 2.0,
                (placement.start.y + placement.end.y) / 2.0
            )
            consider(center, SnapKind.OPENING_CENTER, PRIORITY_OPENING_CENTER, element.id)
        }

        // Intersecciones válidas entre ejes de paredes cercanas al cursor. Si
        // una intersección está dentro de la tolerancia, ambos segmentos que la
        // contienen también están a distancia <= tolerancia del cursor.
        for (i in nearWalls.indices) {
            val wallA = nearWalls[i]
            for (j in i + 1 until nearWalls.size) {
                val wallB = nearWalls[j]
                val intersection = PlanGeometry.segmentIntersection(wallA.axis, wallB.axis)
                    ?: continue
                val aBeforeB = wallA.id.value <= wallB.id.value
                val first = if (aBeforeB) wallA.id else wallB.id
                val second = if (aBeforeB) wallB.id else wallA.id
                consider(
                    intersection,
                    SnapKind.INTERSECTION,
                    PRIORITY_INTERSECTION,
                    firstSource = first,
                    secondSource = second
                )
            }
        }

        // Alineación desde el punto de referencia en las direcciones permitidas.
        if (reference != null && context.alignmentAnglesDeg.isNotEmpty()) {
            for (angleDeg in context.alignmentAnglesDeg) {
                val radians = Math.toRadians(angleDeg)
                val ux = cos(radians)
                val uy = sin(radians)
                val along = (cursor.x - reference.x) * ux + (cursor.y - reference.y) * uy
                val point = Point2D(reference.x + ux * along, reference.y + uy * along)
                consider(
                    point,
                    SnapKind.ALIGNMENT,
                    PRIORITY_ALIGNMENT,
                    forceEligible = true
                )
            }
        }

        // Rejilla como fallback.
        if (context.gridEnabled && context.gridMm > 0.0 && context.gridMm.isFinite()) {
            val gridPoint = Snapping.snapToGrid(cursor, context.gridMm)
            consider(
                gridPoint,
                SnapKind.GRID,
                PRIORITY_GRID,
                forceEligible = true
            )
        }

        val kind = bestKind ?: return SnapResult(cursor, null)
        val point = bestPoint ?: return SnapResult(cursor, null)
        val firstSource = bestFirstSource
        val secondSource = bestSecondSource
        val sources = when {
            firstSource == null -> emptyList()
            secondSource == null -> listOf(firstSource)
            else -> listOf(firstSource, secondSource)
        }
        return SnapResult(
            point,
            SnapCandidate(
                point = point,
                kind = kind,
                sourceIds = sources,
                distanceMm = bestDistance,
                priority = bestPriority
            )
        )
    }

    private fun compareSourceIds(
        aFirst: GeometryId?,
        aSecond: GeometryId?,
        bFirst: GeometryId?,
        bSecond: GeometryId?
    ): Int {
        if (aFirst == null || bFirst == null) {
            return when {
                aFirst == null && bFirst == null -> 0
                aFirst == null -> -1
                else -> 1
            }
        }
        val firstCompare = aFirst.value.compareTo(bFirst.value)
        if (firstCompare != 0) return firstCompare
        if (aSecond != null && bSecond != null) {
            val secondCompare = aSecond.value.compareTo(bSecond.value)
            if (secondCompare != 0) return secondCompare
        }
        val aSize = if (aSecond == null) 1 else 2
        val bSize = if (bSecond == null) 1 else 2
        return aSize.compareTo(bSize)
    }
}
