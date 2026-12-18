package com.personal.laserplan.geometry

/**
 * Resultado de la resolución de una ancla de cota.
 */
sealed interface DimensionAnchorResolution {
    /** El ancla se resolvió a un punto válido. */
    data class Resolved(val point: Point2D) : DimensionAnchorResolution

    /** El ancla referencia un elemento que fue eliminado o no existe. */
    data class Orphaned(val reason: String) : DimensionAnchorResolution

    /** El ancla tiene un tipo o valor inválido. */
    data class Invalid(val reason: String) : DimensionAnchorResolution
}

/**
 * Resultado de la resolución completa de una cota.
 *
 * @param dimensionId ID de la cota (para diagnóstico).
 * @param status Estado de resolución: OK, ORPHANED o INVALID.
 * @param reason Razón del estado (cuando no es OK).
 * @param pointA Punto resuelto de anchorA (solo cuando status == OK).
 * @param pointB Punto resuelto de anchorB (solo cuando status == OK).
 * @param valueMm Valor de la medida entre puntos A y B (solo cuando status == OK).
 * @param lineStart Punto inicial de la línea de cota (línea de medición).
 * @param lineEnd Punto final de la línea de cota.
 * @param normal Normal unitaria de la cota (hacia el lado de la etiqueta).
 * @param extensionA Segmento de extensión desde A hacia el lado opuesto.
 * @param extensionB Segmento de extensión desde B hacia el lado opuesto.
 */
data class DimensionResolution(
    val dimensionId: GeometryId,
    val status: DimensionResolutionStatus,
    val reason: String? = null,
    val pointA: Point2D? = null,
    val pointB: Point2D? = null,
    val valueMm: Double? = null,
    val lineStart: Point2D? = null,
    val lineEnd: Point2D? = null,
    val normal: Point2D? = null,
    val extensionA: Segment? = null,
    val extensionB: Segment? = null
)

/**
 * Estado de resolución de una cota.
 */
enum class DimensionResolutionStatus {
    /** Resolución exitosa. Tiene valueMm válido. */
    OK,
    /** Al menos una ancla es huérfana (elemento eliminado). */
    ORPHANED,
    /** Al menos una ancla es inválida (tipo incorrecto, offset fuera de rango, etc.). */
    INVALID
}

/**
 * Resolver anclas y cálculos de cotas.
 *
 * Objeto puro sin dependencias de Android. Todas las longitudes se expresan
 * en milímetros.
 */
object DimensionResolver {

    private const val EPS = GeometryTolerances.GEOMETRIC_EPSILON

    /**
     * Resuelve una ancla contra un mapa de elementos.
     */
    fun resolveAnchor(
        anchor: DimensionAnchor,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionAnchorResolution = resolveAnchorInternal(anchor, elements)

    /**
     * Resuelve una ancla contra un modelo geométrico.
     */
    fun resolveAnchor(
        anchor: DimensionAnchor,
        model: GeometryModel
    ): DimensionAnchorResolution = resolveAnchor(anchor, model.snapshot())

    private fun resolveAnchorInternal(
        anchor: DimensionAnchor,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionAnchorResolution {
        return when (anchor) {
            is VertexRef -> resolveVertexAnchor(anchor, elements)
            is WallPointRef -> resolveWallPointAnchor(anchor, elements)
            is WallFaceRef -> resolveWallFaceAnchor(anchor, elements)
            is OpeningEdgeRef -> resolveOpeningEdgeAnchor(anchor, elements)
        }
    }

    private fun resolveVertexAnchor(
        anchor: VertexRef,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionAnchorResolution {
        val element = elements[anchor.elementId]
            ?: return DimensionAnchorResolution.Orphaned(
                "Vértice ${anchor.elementId} no existe en el modelo"
            )
        if (element !is VertexElement) {
            return DimensionAnchorResolution.Invalid(
                "Elemento ${anchor.elementId} no es VertexElement: ${element::class.simpleName}"
            )
        }
        return DimensionAnchorResolution.Resolved(element.position)
    }

    private fun resolveWallPointAnchor(
        anchor: WallPointRef,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionAnchorResolution {
        val element = elements[anchor.elementId]
            ?: return DimensionAnchorResolution.Orphaned(
                "Pared ${anchor.elementId} no existe en el modelo"
            )
        val wall = element as? WallElement
            ?: return DimensionAnchorResolution.Invalid(
                "Elemento ${anchor.elementId} no es WallElement: ${element::class.simpleName}"
            )

        val wallLength = wall.axis.length
        if (anchor.offsetFromStartMm < 0 ||
            anchor.offsetFromStartMm > wallLength + EPS
        ) {
            return DimensionAnchorResolution.Invalid(
                "Offset ${anchor.offsetFromStartMm} mm fuera del rango [0, $wallLength] mm de la pared ${anchor.elementId}"
            )
        }

        val dir = PlanGeometry.direction(wall)
        val point = Point2D(
            wall.axis.start.x + dir.x * anchor.offsetFromStartMm,
            wall.axis.start.y + dir.y * anchor.offsetFromStartMm
        )

        return DimensionAnchorResolution.Resolved(point)
    }

    private fun resolveWallFaceAnchor(
        anchor: WallFaceRef,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionAnchorResolution {
        val element = elements[anchor.elementId]
            ?: return DimensionAnchorResolution.Orphaned(
                "Pared ${anchor.elementId} no existe en el modelo"
            )
        val wall = element as? WallElement
            ?: return DimensionAnchorResolution.Invalid(
                "Elemento ${anchor.elementId} no es WallElement: ${element::class.simpleName}"
            )

        val wallLength = wall.axis.length
        if (anchor.offsetFromStartMm < 0 ||
            anchor.offsetFromStartMm > wallLength + EPS
        ) {
            return DimensionAnchorResolution.Invalid(
                "Offset ${anchor.offsetFromStartMm} mm fuera del rango [0, $wallLength] mm de la pared ${anchor.elementId}"
            )
        }

        val dir = PlanGeometry.direction(wall)
        val axisPoint = Point2D(
            wall.axis.start.x + dir.x * anchor.offsetFromStartMm,
            wall.axis.start.y + dir.y * anchor.offsetFromStartMm
        )

        val facePoint = PlanGeometry.facePoint(wall, axisPoint, anchor.face)

        return DimensionAnchorResolution.Resolved(facePoint)
    }

    private fun resolveOpeningEdgeAnchor(
        anchor: OpeningEdgeRef,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionAnchorResolution {
        val element = elements[anchor.elementId]
            ?: return DimensionAnchorResolution.Orphaned(
                "Hueco ${anchor.elementId} no existe en el modelo"
            )
        val opening = element as? WallOpeningElement
            ?: return DimensionAnchorResolution.Invalid(
                "Elemento ${anchor.elementId} no es WallOpeningElement: ${element::class.simpleName}"
            )

        val wallElement = elements[opening.wallId]
            ?: return DimensionAnchorResolution.Orphaned(
                "Pared ${opening.wallId} del hueco ${anchor.elementId} no existe en el modelo"
            )
        val wall = wallElement as? WallElement
            ?: return DimensionAnchorResolution.Invalid(
                "Elemento ${opening.wallId} no es WallElement: ${wallElement::class.simpleName}"
            )

        val span = PlanGeometry.openingSpan(wall, opening.offsetFromStartMm, opening.widthMm)

        return when (anchor.edge) {
            DimensionOpeningEdge.START -> DimensionAnchorResolution.Resolved(span.start)
            DimensionOpeningEdge.END -> DimensionAnchorResolution.Resolved(span.end)
        }
    }

    /**
     * Resuelve una cota completa y calcula su geometría de visualización.
     */
    fun resolveDimension(
        dimension: DimensionElement,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionResolution = doResolveDimension(dimension, elements)

    /**
     * Resuelve una cota contra un modelo geométrico.
     */
    fun resolveDimension(
        dimension: DimensionElement,
        model: GeometryModel
    ): DimensionResolution = resolveDimension(dimension, model.snapshot())

    private fun doResolveDimension(
        dimension: DimensionElement,
        elements: Map<GeometryId, GeometryElement>
    ): DimensionResolution {
        val resA = resolveAnchor(dimension.anchorA, elements)
        val resB = resolveAnchor(dimension.anchorB, elements)
        val partialPointA = (resA as? DimensionAnchorResolution.Resolved)?.point
        val partialPointB = (resB as? DimensionAnchorResolution.Resolved)?.point

        // Determine status: ORPHANED takes precedence over INVALID
        val orphanReasons = listOfNotNull(
            (resA as? DimensionAnchorResolution.Orphaned)?.reason,
            (resB as? DimensionAnchorResolution.Orphaned)?.reason
        )
        if (orphanReasons.isNotEmpty()) {
            return DimensionResolution(
                dimensionId = dimension.id,
                status = DimensionResolutionStatus.ORPHANED,
                reason = orphanReasons.joinToString("; "),
                pointA = partialPointA,
                pointB = partialPointB
            )
        }
        val invalidReasons = listOfNotNull(
            (resA as? DimensionAnchorResolution.Invalid)?.reason,
            (resB as? DimensionAnchorResolution.Invalid)?.reason
        )
        if (invalidReasons.isNotEmpty()) {
            return DimensionResolution(
                dimensionId = dimension.id,
                status = DimensionResolutionStatus.INVALID,
                reason = invalidReasons.joinToString("; "),
                pointA = partialPointA,
                pointB = partialPointB
            )
        }
        if (resA !is DimensionAnchorResolution.Resolved ||
            resB !is DimensionAnchorResolution.Resolved
        ) {
            return DimensionResolution(
                dimensionId = dimension.id,
                status = DimensionResolutionStatus.INVALID,
                reason = "Estado inesperado de resolución",
                pointA = partialPointA,
                pointB = partialPointB
            )
        }

        val pointA = resA.point
        val pointB = resB.point

        // Calculate value based on orientation
        val valueMm = when (dimension.orientation) {
            DimensionOrientation.HORIZONTAL -> kotlin.math.abs(pointB.x - pointA.x)
            DimensionOrientation.VERTICAL -> kotlin.math.abs(pointB.y - pointA.y)
            DimensionOrientation.ALIGNED -> pointA.distanceTo(pointB)
        }

        // Reject degenerate dimensions
        if (valueMm <= EPS) {
            return DimensionResolution(
                dimensionId = dimension.id,
                status = DimensionResolutionStatus.INVALID,
                reason = "Valor de cota degenerado: $valueMm mm",
                pointA = pointA,
                pointB = pointB
            )
        }

        // Calculate line and normal based on orientation and canonical direction
        val (lineStart, lineEnd, normal, extensionA, extensionB) = calculateDimensionGeometry(
            pointA, pointB, dimension.orientation, dimension.offsetMm
        )

        return DimensionResolution(
            dimensionId = dimension.id,
            status = DimensionResolutionStatus.OK,
            pointA = pointA,
            pointB = pointB,
            valueMm = valueMm,
            lineStart = lineStart,
            lineEnd = lineEnd,
            normal = normal,
            extensionA = extensionA,
            extensionB = extensionB
        )
    }

    /**
     * Calcula la geometría de visualización de una cota.
     *
     * Devuelve: (lineStart, lineEnd, normal, extensionA, extensionB)
     */
    private fun calculateDimensionGeometry(
        pointA: Point2D,
        pointB: Point2D,
        orientation: DimensionOrientation,
        offsetMm: Double
    ): QuadrilateralGeometry {
        return when (orientation) {
            DimensionOrientation.HORIZONTAL -> {
                // u = (1, 0), n = (0, 1)
                val y = (pointA.y + pointB.y) / 2.0 + offsetMm
                val lineStart = Point2D(pointA.x, y)
                val lineEnd = Point2D(pointB.x, y)
                val normal = Point2D(0.0, 1.0)
                val extensionA = Segment(pointA, lineStart)
                val extensionB = Segment(pointB, lineEnd)
                QuadrilateralGeometry(lineStart, lineEnd, normal, extensionA, extensionB)
            }

            DimensionOrientation.VERTICAL -> {
                // u = (0, 1), n = (1, 0)
                val x = (pointA.x + pointB.x) / 2.0 + offsetMm
                val lineStart = Point2D(x, pointA.y)
                val lineEnd = Point2D(x, pointB.y)
                val normal = Point2D(1.0, 0.0)
                val extensionA = Segment(pointA, lineStart)
                val extensionB = Segment(pointB, lineEnd)
                QuadrilateralGeometry(lineStart, lineEnd, normal, extensionA, extensionB)
            }

            DimensionOrientation.ALIGNED -> {
                // u = normalize(B - A), canonicalized
                val dx = pointB.x - pointA.x
                val dy = pointB.y - pointA.y
                val len = kotlin.math.hypot(dx, dy)
                val ux = dx / len
                val uy = dy / len

                // Canonicalize direction: if ux < 0 or (ux == 0 && uy < 0), negate
                val (uNx, uNy) = if (ux < 0 || (ux == 0.0 && uy < 0)) {
                    (-ux to -uy)
                } else {
                    (ux to uy)
                }

                // n = left normal of u = (-uy, ux)
                val nx = -uNy
                val ny = uNx

                val baseMidpoint = Point2D((pointA.x + pointB.x) / 2.0, (pointA.y + pointB.y) / 2.0)
                val lineStart = Point2D(pointA.x + nx * offsetMm, pointA.y + ny * offsetMm)
                val lineEnd = Point2D(pointB.x + nx * offsetMm, pointB.y + ny * offsetMm)
                val normal = Point2D(nx, ny)
                val extensionA = Segment(pointA, lineStart)
                val extensionB = Segment(pointB, lineEnd)
                QuadrilateralGeometry(lineStart, lineEnd, normal, extensionA, extensionB)
            }
        }
    }

    private data class QuadrilateralGeometry(
        val lineStart: Point2D,
        val lineEnd: Point2D,
        val normal: Point2D,
        val extensionA: Segment,
        val extensionB: Segment
    )

    /**
     * Resuelve todas las cotas en un modelo y devuelve las resoluciones ordenadas por ID.
     */
    fun resolveAll(elements: Map<GeometryId, GeometryElement>): List<DimensionResolution> {
        val dimensions = elements.values.filterIsInstance<DimensionElement>()
        return dimensions
            .sortedBy { dim: DimensionElement -> dim.id.value }
            .map { dim -> doResolveDimension(dim, elements) }
    }

    /**
     * Resuelve todas las cotas en un modelo y devuelve las resoluciones ordenadas por ID.
     */
    fun resolveAll(model: GeometryModel): List<DimensionResolution> =
        resolveAll(model.snapshot())

    /**
     * Calcula los bounds de una cota si está resuelta correctamente.
     *
     * Devuelve null si la cota no tiene status OK.
     */
    fun bounds(dimension: DimensionElement, elements: Map<GeometryId, GeometryElement>): BoundingBox? {
        val resolution = resolveDimension(dimension, elements)
        if (resolution.status != DimensionResolutionStatus.OK) return null

        val points = listOf(
            resolution.pointA!!,
            resolution.pointB!!,
            resolution.lineStart!!,
            resolution.lineEnd!!
        )

        val minX = points.minOf { p: Point2D -> p.x }
        val maxX = points.maxOf { p: Point2D -> p.x }
        val minY = points.minOf { p: Point2D -> p.y }
        val maxY = points.maxOf { p: Point2D -> p.y }

        return BoundingBox(Point2D(minX, minY), Point2D(maxX, maxY))
    }
}