package com.personal.laserplan.geometry

/**
 * Genera cotas exteriores automáticas a partir del contorno exterior del plano.
 *
 * Cada lado recto del contorno exterior (agrupando aristas colineales
 * consecutivas) se acota con hasta tres niveles:
 * - tier 1: huecos y distancias parciales entre huecos y extremos (si hay huecos),
 * - tier 2: tramos entre vértices exteriores interiores del lado,
 * - tier 3: total del lado.
 *
 * Las cotas generadas son entidades con `generated = true` y anclajes tipados;
 * nunca almacenan el valor de medida. La separación entre niveles es un valor
 * de producto configurable, no una cifra normativa ISO.
 */
object DimensionPlanner {

    private const val EPS = GeometryTolerances.GEOMETRIC_EPSILON

    /**
     * Genera cotas exteriores para el contorno exterior del plano.
     *
     * @param elements Mapa de elementos del modelo.
     * @param tiers Número máximo de niveles (1-3, por defecto 3).
     * @param tierSpacingMm Separación entre niveles de cota (por defecto 600 mm).
     * @return Cotas generadas deterministas, sin duplicados por par de anclas y orientación.
     * @throws InvalidGeometryException Si no hay un contorno exterior cerrado simple.
     */
    fun exterior(
        elements: Map<GeometryId, GeometryElement>,
        tiers: Int = DimensionPlan.MAX_EXTERIOR_TIERS,
        tierSpacingMm: Double = DimensionPlan.DEFAULT_TIER_SPACING_MM,
        levelId: LevelId? = null
    ): List<DimensionElement> {
        require(tiers in 1..DimensionPlan.MAX_EXTERIOR_TIERS) {
            "tiers debe estar en rango [1, ${DimensionPlan.MAX_EXTERIOR_TIERS}]: $tiers"
        }
        require(tierSpacingMm > 0 && tierSpacingMm.isFinite()) {
            "tierSpacingMm debe ser positivo y finito: $tierSpacingMm mm"
        }

        val scopedElements = if (levelId == null) {
            elements
        } else {
            elements.filterValues { it.levelId == levelId }
        }
        val dimensionLevelId = levelId
            ?: scopedElements.values.filterIsInstance<WallElement>().firstOrNull()?.levelId
            ?: LevelId.DEFAULT
        val faces = PlanarFaceTraversal.faces(scopedElements)
        val exterior = faces
            .filter { it.signedAreaMm2 < -EPS }
            .sortedWith(
                compareBy<PlanarFaceLoop>(
                    { it.signedAreaMm2 },
                    { it.pointVertices.joinToString(",") { id -> id.value } },
                    { it.wallIds.joinToString(",") { id -> id.value } }
                )
            )
            .firstOrNull()
            ?: throw InvalidGeometryException(
                "No hay contorno exterior cerrado para generar cotas"
            )

        val vertexPosition: (GeometryId) -> Point2D = { id ->
            (scopedElements[id] as? VertexElement)?.position
                ?: throw InvalidGeometryException("Vértice inexistente en el contorno: $id")
        }
        val points = exterior.pointVertices.map(vertexPosition)
        if (points.size < 3 || !PlanGeometry.isSimplePolygon(points)) {
            throw InvalidGeometryException("El contorno exterior no es un polígono simple")
        }

        val runs = buildRuns(exterior, points, vertexPosition)
        val dimensions = mutableListOf<DimensionElement>()
        val seenKeys = mutableSetOf<String>()

        fun addCandidate(
            anchorA: DimensionAnchor,
            anchorB: DimensionAnchor,
            run: Run,
            tier: Int,
            chainId: String,
            dist: Double
        ): Boolean {
            val offset = offsetFor(run, dist)
            val dimension = DimensionElement(
                id = GeometryId.generate(),
                anchorA = anchorA,
                anchorB = anchorB,
                orientation = run.orientation,
                offsetMm = offset,
                tier = tier,
                chainId = chainId,
                generated = true,
                levelId = dimensionLevelId
            )
            val key = DimensionValidation.dimensionKey(dimension)
            if (key in seenKeys) return false
            val resolution = DimensionResolver.resolveDimension(dimension, scopedElements)
            if (resolution.status != DimensionResolutionStatus.OK ||
                resolution.valueMm == null ||
                resolution.valueMm <= EPS
            ) {
                return false
            }
            seenKeys.add(key)
            dimensions.add(dimension)
            return true
        }

        for (runIndex in runs.indices) {
            val run = runs[runIndex]
            val side = run.sideLabel
            val openingMarkers = collectOpeningMarkers(run, scopedElements)

            // Tier 1: huecos y huecos entre extremos del lado.
            if (tiers >= 1 && openingMarkers.isNotEmpty()) {
                val chainId = chainId(side, runIndex, 1)
                val markers = mutableListOf<Marker>()
                markers.add(Marker(0.0, VertexRef(run.vertexIds.first())))
                markers.add(Marker(run.lengthMm, VertexRef(run.vertexIds.last())))
                markers.addAll(openingMarkers.map { it.marker })
                val ordered = markers.sortedWith(
                    compareBy<Marker>(
                        { it.t },
                        { DimensionValidation.canonicalAnchorKey(it.anchor) }
                    )
                )
                val unique = mutableListOf<Marker>()
                for (marker in ordered) {
                    val previous = unique.lastOrNull()
                    if (previous != null &&
                        kotlin.math.abs(previous.t - marker.t) <= EPS
                    ) {
                        continue
                    }
                    unique.add(marker)
                }
                for (i in 0 until unique.size - 1) {
                    addCandidate(
                        unique[i].anchor,
                        unique[i + 1].anchor,
                        run,
                        tier = 1,
                        chainId = chainId,
                        dist = tierSpacingMm
                    )
                }
            }

            // Tier 2: tramos entre vértices interiores del lado.
            var generatedForRun = dimensions.any { it.chainId?.startsWith(basePrefix(side, runIndex)) == true }
            if (tiers >= 2 && run.vertexIds.size > 2) {
                val chainId = chainId(side, runIndex, 2)
                for (i in 0 until run.vertexIds.size - 1) {
                    val added = addCandidate(
                        VertexRef(run.vertexIds[i]),
                        VertexRef(run.vertexIds[i + 1]),
                        run,
                        tier = 2,
                        chainId = chainId,
                        dist = tierSpacingMm * 2.0
                    )
                    if (added) generatedForRun = true
                }
            }

            // Tier 3: total del lado.
            if (tiers >= 3) {
                val chainId = chainId(side, runIndex, 3)
                addCandidate(
                    VertexRef(run.vertexIds.first()),
                    VertexRef(run.vertexIds.last()),
                    run,
                    tier = 3,
                    chainId = chainId,
                    dist = tierSpacingMm * 3.0
                )
            } else if (!generatedForRun && tiers >= 1) {
                // Si no se generó ningún nivel parcial, al menos el total en el nivel disponible.
                val totalTier = tiers
                val chainId = chainId(side, runIndex, totalTier)
                addCandidate(
                    VertexRef(run.vertexIds.first()),
                    VertexRef(run.vertexIds.last()),
                    run,
                    tier = totalTier,
                    chainId = chainId,
                    dist = tierSpacingMm * totalTier
                )
            }
        }

        return dimensions.sortedWith(
            compareBy<DimensionElement>(
                { it.chainId ?: "" },
                { it.tier },
                { DimensionValidation.canonicalAnchorKey(it.anchorA) },
                { DimensionValidation.canonicalAnchorKey(it.anchorB) },
                { it.id.value }
            )
        )
    }

    private fun basePrefix(side: String, runIndex: Int): String =
        "exterior:$side:run$runIndex:"

    private fun chainId(side: String, runIndex: Int, tier: Int): String =
        "${basePrefix(side, runIndex)}tier$tier"

    private data class Marker(
        val t: Double,
        val anchor: DimensionAnchor
    )

    private data class OpeningMarkers(
        val marker: Marker
    )

    private data class Run(
        val vertexIds: List<GeometryId>,
        val points: List<Point2D>,
        val edges: List<PlanarFaceEdge>,
        val direction: Point2D,
        val outwardNormal: Point2D,
        val orientation: DimensionOrientation,
        val sideLabel: String
    ) {
        val lengthMm: Double get() = points.first().distanceTo(points.last())
    }

    private fun buildRuns(
        face: PlanarFaceLoop,
        points: List<Point2D>,
        vertexPosition: (GeometryId) -> Point2D
    ): List<Run> {
        val n = face.edges.size
        if (n < 3 || points.size != n) return emptyList()

        val directions = List(n) { i ->
            val a = points[i]
            val b = points[(i + 1) % n]
            val dx = b.x - a.x
            val dy = b.y - a.y
            val len = kotlin.math.hypot(dx, dy)
            if (len <= EPS) {
                throw InvalidGeometryException(
                    "El contorno exterior contiene una arista degenerada en el índice $i"
                )
            }
            Point2D(dx / len, dy / len)
        }

        fun sameDirection(a: Point2D, b: Point2D): Boolean {
            val cross = kotlin.math.abs(a.x * b.y - a.y * b.x)
            val dot = a.x * b.x + a.y * b.y
            return cross <= EPS && dot > 0.0
        }

        val startIndex = (0 until n).firstOrNull { i ->
            !sameDirection(directions[i], directions[(i - 1 + n) % n])
        } ?: 0

        val runs = mutableListOf<Run>()
        var currentVertexIds = mutableListOf<GeometryId>()
        var currentEdges = mutableListOf<PlanarFaceEdge>()
        var currentDirection: Point2D? = null

        fun flush() {
            val direction = currentDirection
            if (currentEdges.isEmpty() || direction == null || currentVertexIds.size < 2) {
                currentVertexIds = mutableListOf()
                currentEdges = mutableListOf()
                currentDirection = null
                return
            }
            val first = vertexPosition(currentVertexIds.first())
            val last = vertexPosition(currentVertexIds.last())
            val span = last.distanceTo(first)
            if (span <= EPS) {
                currentVertexIds = mutableListOf()
                currentEdges = mutableListOf()
                currentDirection = null
                return
            }
            val runDir = Point2D(
                (last.x - first.x) / span,
                (last.y - first.y) / span
            )
            // El bucle exterior es horario (cara exterior a la izquierda), por lo
            // que la normal exterior es la normal izquierda (-dy, dx).
            val outward = Point2D(-runDir.y, runDir.x)
            val orientation = when {
                kotlin.math.abs(runDir.y) <= EPS -> DimensionOrientation.HORIZONTAL
                kotlin.math.abs(runDir.x) <= EPS -> DimensionOrientation.VERTICAL
                else -> DimensionOrientation.ALIGNED
            }
            val side = when {
                kotlin.math.abs(outward.x) >= kotlin.math.abs(outward.y) ->
                    if (outward.x >= 0) "RIGHT" else "LEFT"
                outward.y >= 0 -> "TOP"
                else -> "BOTTOM"
            }
            runs.add(
                Run(
                    vertexIds = currentVertexIds.toList(),
                    points = currentVertexIds.map(vertexPosition),
                    edges = currentEdges.toList(),
                    direction = runDir,
                    outwardNormal = outward,
                    orientation = orientation,
                    sideLabel = side
                )
            )
            currentVertexIds = mutableListOf()
            currentEdges = mutableListOf()
            currentDirection = null
        }

        var started = false
        for (offset in 0 until n) {
            val idx = (startIndex + offset) % n
            val dir = directions[idx]
            val fromVertex = face.pointVertices[idx]
            val toVertex = face.pointVertices[(idx + 1) % n]

            if (!started) {
                currentDirection = dir
                currentVertexIds.add(fromVertex)
                currentEdges.add(face.edges[idx])
                currentVertexIds.add(toVertex)
                started = true
                continue
            }

            val activeDirection = currentDirection!!
            if (sameDirection(activeDirection, dir)) {
                currentEdges.add(face.edges[idx])
                currentVertexIds.add(toVertex)
            } else {
                flush()
                currentDirection = dir
                currentVertexIds.add(fromVertex)
                currentEdges.add(face.edges[idx])
                currentVertexIds.add(toVertex)
            }
        }
        flush()
        return runs
    }

    private fun collectOpeningMarkers(
        run: Run,
        elements: Map<GeometryId, GeometryElement>
    ): List<OpeningMarkers> {
        val wallsById = elements.values
            .filterIsInstance<WallElement>()
            .associateBy { it.id }
        val openings = elements.values
            .filterIsInstance<WallOpeningElement>()
        val processedOpenings = mutableSetOf<GeometryId>()
        val runStart = run.points.first()
        val result = mutableListOf<OpeningMarkers>()

        for (edge in run.edges) {
            val wall = wallsById[edge.wallId] ?: continue
            val wallOpenings = openings
                .filter { it.wallId == wall.id }
                .sortedWith(
                    compareBy<WallOpeningElement>(
                        { it.offsetFromStartMm },
                        { it.id.value }
                    )
                )
            for (opening in wallOpenings) {
                if (!processedOpenings.add(opening.id)) continue
                val span = PlanGeometry.openingSpan(
                    wall,
                    opening.offsetFromStartMm,
                    opening.widthMm
                )
                val startT = dot(
                    Point2D(span.start.x - runStart.x, span.start.y - runStart.y),
                    run.direction
                )
                val endT = dot(
                    Point2D(span.end.x - runStart.x, span.end.y - runStart.y),
                    run.direction
                )
                result.add(
                    OpeningMarkers(
                        Marker(
                            t = startT,
                            anchor = OpeningEdgeRef(
                                opening.id,
                                DimensionOpeningEdge.START
                            )
                        )
                    )
                )
                result.add(
                    OpeningMarkers(
                        Marker(
                            t = endT,
                            anchor = OpeningEdgeRef(
                                opening.id,
                                DimensionOpeningEdge.END
                            )
                        )
                    )
                )
            }
        }
        return result
    }

    private fun canonicalAlignedDirection(direction: Point2D): Point2D {
        return if (direction.x < 0.0 || (direction.x == 0.0 && direction.y < 0.0)) {
            Point2D(-direction.x, -direction.y)
        } else {
            direction
        }
    }

    private fun resolverNormalFor(
        orientation: DimensionOrientation,
        runDirection: Point2D
    ): Point2D = when (orientation) {
        DimensionOrientation.HORIZONTAL -> Point2D(0.0, 1.0)
        DimensionOrientation.VERTICAL -> Point2D(1.0, 0.0)
        DimensionOrientation.ALIGNED -> {
            val u = canonicalAlignedDirection(runDirection)
            Point2D(-u.y, u.x)
        }
    }

    private fun offsetFor(run: Run, dist: Double): Double {
        val normal = resolverNormalFor(run.orientation, run.direction)
        val dotProduct = run.outwardNormal.x * normal.x + run.outwardNormal.y * normal.y
        val offset = dotProduct * dist
        return if (offset == -0.0) 0.0 else offset
    }

    private fun dot(a: Point2D, b: Point2D): Double = a.x * b.x + a.y * b.y
}
