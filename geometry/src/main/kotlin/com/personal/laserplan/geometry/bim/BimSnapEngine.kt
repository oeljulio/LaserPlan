package com.personal.laserplan.geometry.bim

import kotlin.math.cos
import kotlin.math.sin

/** Tipos de referencia disponibles al capturar puntos del documento BIM. */
enum class BimSnapKind {
    NODE, AXIS_CROSS, AXIS_LINE, VERTEX, ENDPOINT, DRAFTING_POINT, MIDPOINT, CENTER, QUADRANT,
    INTERSECTION, PERPENDICULAR, EXTENSION, PARALLEL, ALIGNMENT, GRID,
    /** Esquina visible de un muro, en sus caras. */
    FACE_CORNER,
    /** Punto sobre una cara de muro. */
    FACE,
    /** Punto sobre el eje de un muro. */
    ON_AXIS,
    /** Alineado en horizontal o vertical con un nodo o con el inicio del trazo. */
    TRACKING
}

/** Candidato de captura derivado del documento; nunca crea conectividad por sí mismo. */
data class BimSnapCandidate(
    val point: BimPoint2,
    val kind: BimSnapKind,
    val sourceIds: List<String>,
    val distanceMm: Double,
    val priority: Int
)

/** Configuración inmutable de una consulta de captura. */
data class BimSnapContext(
    val enabledKinds: Set<BimSnapKind> = setOf(
        BimSnapKind.NODE, BimSnapKind.VERTEX, BimSnapKind.ENDPOINT, BimSnapKind.DRAFTING_POINT,
        BimSnapKind.MIDPOINT, BimSnapKind.CENTER, BimSnapKind.QUADRANT,
        BimSnapKind.INTERSECTION, BimSnapKind.PERPENDICULAR, BimSnapKind.EXTENSION, BimSnapKind.PARALLEL
    ),
    val referencePoint: BimPoint2? = null,
    val gridEnabled: Boolean = false,
    val gridMm: Double = 100.0,
    val extensionLimitMm: Double = 500.0,
    val alignmentAnglesDeg: List<Double> = emptyList(),
    /** Contornos visibles de la planta, para las capturas de cara y esquina. */
    val faceLoops: List<List<BimPoint2>> = emptyList()
)

/** Punto resuelto y candidato visual opcional. */
data class BimSnapResult(val point: BimPoint2, val candidate: BimSnapCandidate?) {
    val isSnapped: Boolean get() = candidate != null
}

/**
 * Captura determinista sobre entidades BIM del nivel activo.
 *
 * Las consultas leen nodos y ejes semánticos del documento; no crean un
 * GeometryModel/FloorPlan paralelo ni mutan el documento. Una captura geométrica
 * tampoco implica que la operación topológica correspondiente esté permitida:
 * la validación transaccional BIM sigue siendo la autoridad.
 */
object BimSnapEngine {
    private const val EPS = 1e-10
    private const val NODE_PRIORITY = 110
    private const val VERTEX_PRIORITY = 105
    private const val AXIS_CROSS_PRIORITY = 108
    private const val AXIS_LINE_PRIORITY = 58
    private const val ENDPOINT_PRIORITY = 100
    private const val INTERSECTION_PRIORITY = 95
    private const val MIDPOINT_PRIORITY = 90
    private const val CENTER_PRIORITY = 85
    private const val QUADRANT_PRIORITY = 80
    private const val PERPENDICULAR_PRIORITY = 75
    private const val EXTENSION_PRIORITY = 70
    private const val PARALLEL_PRIORITY = 60
    private const val ALIGNMENT_PRIORITY = 25
    private const val GRID_PRIORITY = 20
    private const val FACE_CORNER_PRIORITY = 98
    private const val ON_AXIS_PRIORITY = 55
    private const val FACE_PRIORITY = 50
    private const val OUTSIDE_AXIS_PRIORITY = 45
    private const val TRACKING_PRIORITY = 30
    /** Un vértice de contorno a esta distancia de un nodo es el propio eje, no una esquina. */
    private const val NODE_CORNER_MM = 0.5

    /**
     * Devuelve el candidato BIM de mayor prioridad dentro de la tolerancia.
     * La consulta no modifica el documento; la tolerancia se expresa en mm.
     */
    fun snap(
        document: BimDocument,
        levelId: BimLevelId,
        cursor: BimPoint2,
        toleranceMm: Double,
        context: BimSnapContext = BimSnapContext()
    ): BimSnapResult {
        require(toleranceMm.isFinite() && toleranceMm > 0.0) {
            "La tolerancia de captura debe ser positiva y finita."
        }
        var best: BimSnapCandidate? = null

        fun consider(
            point: BimPoint2,
            kind: BimSnapKind,
            priority: Int,
            ids: List<String> = emptyList(),
            force: Boolean = false
        ) {
            // La rejilla y los ejes de replanteo atraen siempre.
            if (kind !in context.enabledKinds && kind != BimSnapKind.GRID &&
                kind != BimSnapKind.AXIS_CROSS && kind != BimSnapKind.AXIS_LINE
            ) return
            val distance = cursor.distanceTo(point)
            if (!distance.isFinite() || (!force && distance > toleranceMm)) return
            val candidate = BimSnapCandidate(point, kind, ids.sorted(), distance, priority)
            val previous = best
            val better = previous == null ||
                priority > previous.priority ||
                (priority == previous.priority && distance < previous.distanceMm) ||
                (priority == previous.priority && distance == previous.distanceMm &&
                    compareIds(candidate.sourceIds, previous.sourceIds) < 0) ||
                (priority == previous.priority && distance == previous.distanceMm &&
                    candidate.sourceIds == previous.sourceIds && kind.ordinal < previous.kind.ordinal)
            if (better) best = candidate
        }

        document.nodes().asSequence()
            .filter { it.levelId == levelId }
            .forEach { node ->
                consider(node.position, BimSnapKind.NODE, NODE_PRIORITY, listOf(node.id.value))
            }

        val axes = BimGridCommands.lines(document)
        axes.forEach { consider(projectSegment(cursor, it.start, it.end), BimSnapKind.AXIS_LINE, AXIS_LINE_PRIORITY) }
        BimGridCommands.crossings(axes).forEach { consider(it, BimSnapKind.AXIS_CROSS, AXIS_CROSS_PRIORITY) }

        document.draftingItems().asSequence()
            .filter { it.levelId == levelId }
            .forEach { item ->
                when (item) {
                    is BimDraftingPoint -> consider(
                        item.position, BimSnapKind.DRAFTING_POINT, NODE_PRIORITY, listOf(item.id.value)
                    )
                    is BimDimensionLine -> Unit
                    is BimGridLine -> Unit
                    is BimDraftingText -> consider(
                        item.anchor, BimSnapKind.DRAFTING_POINT, NODE_PRIORITY, listOf(item.id.value)
                    )
                    is BimRoomSeparator -> {
                        consider(item.start, BimSnapKind.ENDPOINT, ENDPOINT_PRIORITY, listOf(item.id.value))
                        consider(item.end, BimSnapKind.ENDPOINT, ENDPOINT_PRIORITY, listOf(item.id.value))
                    }
                    is BimDraftingLine -> {
                        consider(item.start, BimSnapKind.ENDPOINT, ENDPOINT_PRIORITY, listOf(item.id.value))
                        consider(item.end, BimSnapKind.ENDPOINT, ENDPOINT_PRIORITY, listOf(item.id.value))
                        consider(
                            BimPoint2((item.start.xMm + item.end.xMm) / 2.0,
                                (item.start.yMm + item.end.yMm) / 2.0),
                            BimSnapKind.MIDPOINT, MIDPOINT_PRIORITY, listOf(item.id.value)
                        )
                    }
                    is BimDraftingPolyline -> {
                        item.points.forEach { point ->
                            consider(point, BimSnapKind.VERTEX, VERTEX_PRIORITY, listOf(item.id.value))
                        }
                        item.points.zipWithNext().forEach { (start, end) ->
                            consider(
                                BimPoint2((start.xMm + end.xMm) / 2.0, (start.yMm + end.yMm) / 2.0),
                                BimSnapKind.MIDPOINT, MIDPOINT_PRIORITY, listOf(item.id.value)
                            )
                        }
                    }
                    is BimDraftingRectangle -> {
                        val left = item.origin.xMm
                        val bottom = item.origin.yMm
                        val right = left + item.widthMm
                        val top = bottom + item.heightMm
                        listOf(
                            BimPoint2(left, bottom), BimPoint2(right, bottom),
                            BimPoint2(right, top), BimPoint2(left, top)
                        ).forEach { point ->
                            consider(point, BimSnapKind.VERTEX, VERTEX_PRIORITY, listOf(item.id.value))
                        }
                        consider(
                            BimPoint2((left + right) / 2.0, (bottom + top) / 2.0),
                            BimSnapKind.CENTER, CENTER_PRIORITY, listOf(item.id.value)
                        )
                    }
                    is BimDraftingCircle -> {
                        consider(item.center, BimSnapKind.CENTER, CENTER_PRIORITY, listOf(item.id.value))
                        val r = item.radiusMm
                        listOf(
                            BimPoint2(item.center.xMm + r, item.center.yMm),
                            BimPoint2(item.center.xMm, item.center.yMm + r),
                            BimPoint2(item.center.xMm - r, item.center.yMm),
                            BimPoint2(item.center.xMm, item.center.yMm - r)
                        ).forEach { point ->
                            consider(point, BimSnapKind.QUADRANT, QUADRANT_PRIORITY, listOf(item.id.value))
                        }
                    }
                }
            }

        val levelNodes = document.nodes().filter { it.levelId == levelId }
        context.faceLoops.forEach { loop ->
            loop.indices.forEach { index ->
                val start = loop[index]
                val end = loop[(index + 1) % loop.size]
                if (BimSnapKind.FACE_CORNER in context.enabledKinds &&
                    cursor.distanceTo(start) <= toleranceMm &&
                    levelNodes.none { it.position.distanceTo(start) <= NODE_CORNER_MM }
                ) {
                    consider(start, BimSnapKind.FACE_CORNER, FACE_CORNER_PRIORITY)
                }
                if (BimSnapKind.FACE in context.enabledKinds) {
                    consider(projectSegment(cursor, start, end), BimSnapKind.FACE, FACE_PRIORITY)
                }
            }
        }

        if (BimSnapKind.TRACKING in context.enabledKinds) {
            // Sin capturas de nodo se dibuja por caras: se alinea con las esquinas visibles.
            val anchors = (if (BimSnapKind.NODE in context.enabledKinds) levelNodes.map { it.position }
                else context.faceLoops.flatten()) + listOfNotNull(context.referencePoint)
            val x = anchors.map { it.xMm }.filter { kotlin.math.abs(it - cursor.xMm) <= toleranceMm }
                .minByOrNull { kotlin.math.abs(it - cursor.xMm) }
            val y = anchors.map { it.yMm }.filter { kotlin.math.abs(it - cursor.yMm) <= toleranceMm }
                .minByOrNull { kotlin.math.abs(it - cursor.yMm) }
            if (x != null || y != null) {
                consider(BimPoint2(x ?: cursor.xMm, y ?: cursor.yMm), BimSnapKind.TRACKING, TRACKING_PRIORITY)
            }
        }

        val walls = document.walls().filter { it.levelId == levelId }
        val nearWalls = ArrayList<WallAxis>()
        for (wall in walls) {
            val start = document.node(wall.startNodeId)?.position ?: continue
            val end = document.node(wall.endNodeId)?.position ?: continue
            val axis = WallAxis(wall.id.value, start, end)
            val length = start.distanceTo(end)
            if (!length.isFinite() || length <= EPS) continue
            val midpoint = BimPoint2((start.xMm + end.xMm) / 2.0, (start.yMm + end.yMm) / 2.0)
            consider(midpoint, BimSnapKind.MIDPOINT, MIDPOINT_PRIORITY, listOf(wall.id.value))
            val projected = projectSegment(cursor, start, end)
            // Dentro del cuerpo del muro manda el eje; fuera de él, la cara.
            val insideBody = cursor.distanceTo(projected) <= wall.thicknessMm / 2.0
            consider(
                projected, BimSnapKind.ON_AXIS,
                if (insideBody) ON_AXIS_PRIORITY else OUTSIDE_AXIS_PRIORITY, listOf(wall.id.value)
            )
            if (cursor.distanceTo(projected) <= toleranceMm + EPS) nearWalls.add(axis)

            context.referencePoint?.let { reference ->
                val foot = perpendicularFoot(reference, start, end)
                if (foot != null) {
                    consider(foot, BimSnapKind.PERPENDICULAR, PERPENDICULAR_PRIORITY, listOf(wall.id.value))
                }
                val ux = (end.xMm - start.xMm) / length
                val uy = (end.yMm - start.yMm) / length
                val along = (cursor.xMm - reference.xMm) * ux + (cursor.yMm - reference.yMm) * uy
                val parallelPoint = BimPoint2(reference.xMm + ux * along, reference.yMm + uy * along)
                consider(parallelPoint, BimSnapKind.PARALLEL, PARALLEL_PRIORITY, listOf(wall.id.value))
            }

            val ux = (end.xMm - start.xMm) / length
            val uy = (end.yMm - start.yMm) / length
            val along = (cursor.xMm - start.xMm) * ux + (cursor.yMm - start.yMm) * uy
            if (along < 0.0 || along > length) {
                val extensionDistance = if (along < 0.0) -along else along - length
                if (extensionDistance <= context.extensionLimitMm) {
                    consider(
                        BimPoint2(start.xMm + ux * along, start.yMm + uy * along),
                        BimSnapKind.EXTENSION, EXTENSION_PRIORITY, listOf(wall.id.value)
                    )
                }
            }
        }

        nearWalls.sortBy { it.id }
        for (i in nearWalls.indices) {
            for (j in i + 1 until nearWalls.size) {
                val a = nearWalls[i]
                val b = nearWalls[j]
                segmentIntersection(a.start, a.end, b.start, b.end)?.let { intersection ->
                    consider(intersection, BimSnapKind.INTERSECTION, INTERSECTION_PRIORITY,
                        listOf(a.id, b.id))
                }
            }
        }

        val reference = context.referencePoint
        if (reference != null) {
            context.alignmentAnglesDeg.filter { it.isFinite() }.forEach { angle ->
                val radians = Math.toRadians(angle)
                val ux = cos(radians)
                val uy = sin(radians)
                val along = (cursor.xMm - reference.xMm) * ux + (cursor.yMm - reference.yMm) * uy
                consider(
                    BimPoint2(reference.xMm + ux * along, reference.yMm + uy * along),
                    BimSnapKind.ALIGNMENT, ALIGNMENT_PRIORITY, force = true
                )
            }
        }

        if (context.gridEnabled && context.gridMm.isFinite() && context.gridMm > 0.0) {
            consider(
                BimPoint2(
                    kotlin.math.round(cursor.xMm / context.gridMm) * context.gridMm,
                    kotlin.math.round(cursor.yMm / context.gridMm) * context.gridMm
                ),
                BimSnapKind.GRID, GRID_PRIORITY, force = true
            )
        }

        val selected = best ?: return BimSnapResult(cursor, null)
        return BimSnapResult(selected.point, selected)
    }

    private data class WallAxis(val id: String, val start: BimPoint2, val end: BimPoint2)

    private fun compareIds(a: List<String>, b: List<String>): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            val compared = a[i].compareTo(b[i])
            if (compared != 0) return compared
        }
        return a.size.compareTo(b.size)
    }

    private fun projectSegment(point: BimPoint2, start: BimPoint2, end: BimPoint2): BimPoint2 {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val lengthSquared = dx * dx + dy * dy
        if (!lengthSquared.isFinite() || lengthSquared <= EPS) return start
        val t = (((point.xMm - start.xMm) * dx + (point.yMm - start.yMm) * dy) /
            lengthSquared).coerceIn(0.0, 1.0)
        return BimPoint2(start.xMm + t * dx, start.yMm + t * dy)
    }

    private fun perpendicularFoot(point: BimPoint2, start: BimPoint2, end: BimPoint2): BimPoint2? {
        val dx = end.xMm - start.xMm
        val dy = end.yMm - start.yMm
        val lengthSquared = dx * dx + dy * dy
        if (!lengthSquared.isFinite() || lengthSquared <= EPS) return null
        val t = ((point.xMm - start.xMm) * dx + (point.yMm - start.yMm) * dy) / lengthSquared
        if (!t.isFinite() || t < 0.0 || t > 1.0) return null
        val foot = BimPoint2(start.xMm + t * dx, start.yMm + t * dy)
        return foot.takeIf { it.distanceTo(point) > EPS }
    }

    private fun segmentIntersection(
        a: BimPoint2, b: BimPoint2, c: BimPoint2, d: BimPoint2
    ): BimPoint2? {
        val rx = b.xMm - a.xMm
        val ry = b.yMm - a.yMm
        val sx = d.xMm - c.xMm
        val sy = d.yMm - c.yMm
        val denominator = rx * sy - ry * sx
        if (!denominator.isFinite() || denominator == 0.0) return null
        val qpx = c.xMm - a.xMm
        val qpy = c.yMm - a.yMm
        val t = (qpx * sy - qpy * sx) / denominator
        val u = (qpx * ry - qpy * rx) / denominator
        if (t < -EPS || t > 1.0 + EPS || u < -EPS || u > 1.0 + EPS) return null
        val x = a.xMm + t * rx
        val y = a.yMm + t * ry
        if (!x.isFinite() || !y.isFinite()) return null
        return BimPoint2(x, y)
    }
}
