package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.jts.CutBoundaryOutcome
import com.personal.laserplan.geometry.jts.CutSubtractOutcome
import com.personal.laserplan.geometry.jts.JtsOverlayAdapter
import com.personal.laserplan.geometry.jts.OverlayBoundaryRing
import kotlin.math.max
import kotlin.math.min

/**
 * Polígono derivado de una pared tras aplicar el recorte de huecos.
 * [polygons] puede ser vacío si el recorte elimina toda la región visible.
 */
data class WallCutOutline(
    val wallId: GeometryId,
    val polygons: List<WallPolygon>
) {
    fun areaMm2(): Double = polygons.sumOf { it.areaMm2() }

    fun contains(point: Point2D): Boolean = polygons.any { it.contains(point) }

    fun distanceToBoundary(point: Point2D): Double =
        polygons.minOfOrNull { it.distanceToBoundary(point) } ?: Double.POSITIVE_INFINITY
}

/**
 * Resultado del recorte de un hueco concreto. [applied] solo es true cuando
 * la huella se ha recortado con cobertura completa y sin conflicto.
 */
data class OpeningCut(
    val wallId: GeometryId,
    val openingId: GeometryId,
    val applied: Boolean,
    val jambSegments: List<Segment>,
    val reason: String? = null
)

/**
 * Vista derivada e inmutable del recorte de huecos sobre RAW_UNION.
 *
 * Nunca se persiste ni modifica el modelo o [WallJoinGeometry]. Cuando
 * [isFallback] es true la vista conserva la geometría RAW_UNION sin recortes
 * y expone diagnósticos deterministas.
 */
data class WallCutGeometry(
    val isFallback: Boolean,
    val outlines: List<WallCutOutline>,
    val openings: List<OpeningCut>,
    val diagnostics: List<WallJoinDiagnostic> = emptyList(),
    /**
     * Frontera visible de la unión recortada (exteriores y agujeros) con los
     * `wallIds` propietarios de cada bucle. Excluye interfaces internas entre
     * regiones propietarias. En fallback coincide con la frontera RAW_UNION o
     * con los perfiles crudos de respaldo.
     */
    val boundaryLoops: List<BoundaryLoop> = emptyList()
) {
    private val outlinesByWallId: Map<GeometryId, WallCutOutline> by lazy {
        buildMap {
            for (outline in outlines) {
                if (!containsKey(outline.wallId)) put(outline.wallId, outline)
            }
        }
    }

    private val openingsByOpeningId: Map<GeometryId, OpeningCut> by lazy {
        buildMap {
            for (cut in openings) {
                if (!containsKey(cut.openingId)) put(cut.openingId, cut)
            }
        }
    }

    private val boundaryCache = HashMap<GeometryId, List<Segment>>()

    fun cutOutlineFor(wallId: GeometryId): WallCutOutline? = outlinesByWallId[wallId]

    fun openingCutFor(openingId: GeometryId): OpeningCut? = openingsByOpeningId[openingId]

    /**
     * Frontera visible de la pared recortada atribuida a [wallId]: caras
     * recortadas, agujeros y jambas de huecos aplicados. Solo incluye tramos
     * de la frontera visible de la unión recortada ([boundaryLoops]), nunca
     * interfaces internas entre regiones propietarias. Deduplica segmentos
     * coincidentes dentro de [GeometryTolerances.JOIN_BOUNDARY_MATCH_MM].
     *
     * Una pared sin región visible (`polygons` vacío) no tiene frontera de
     * pared y devuelve lista vacía; las jambas del hueco que la vació siguen
     * disponibles en [OpeningCut.jambSegments] para selección/resaltado del
     * hueco y no se dibuja perfil crudo.
     */
    @Synchronized
    fun cutBoundarySegmentsForWall(wallId: GeometryId): List<Segment> {
        val outline = cutOutlineFor(wallId) ?: return emptyList()
        if (outline.polygons.isEmpty()) return emptyList()
        return boundaryCache.getOrPut(wallId) {
            val result = ArrayList<Segment>()
            fun addUnique(segment: Segment) {
                if (segment.length <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM) return
                if (result.any { segmentsCoincide(it, segment) }) return
                result.add(segment)
            }
            // Las jambas aplicadas fijan el segmento completo canónico antes de
            // recorrer la frontera de unión, de modo que subdivisiones de la
            // frontera no dupliquen una jamba.
            for (cut in openings) {
                if (cut.wallId != wallId || !cut.applied) continue
                for (jamb in cut.jambSegments) addUnique(jamb)
            }
            for (loop in boundaryLoops) {
                for (i in loop.points.indices) {
                    val a = loop.points[i]
                    val b = loop.points[(i + 1) % loop.points.size]
                    if (a.distanceTo(b) <= GeometryTolerances.GEOMETRIC_EPSILON) continue
                    val midpoint = Point2D((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
                    if (outline.distanceToBoundary(midpoint) <=
                        GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
                    ) {
                        addUnique(Segment(a, b))
                    }
                }
            }
            result
        }
    }

    private fun segmentsCoincide(a: Segment, b: Segment): Boolean {
        val tol = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
        if ((a.start.distanceTo(b.start) <= tol && a.end.distanceTo(b.end) <= tol) ||
            (a.start.distanceTo(b.end) <= tol && a.end.distanceTo(b.start) <= tol)
        ) {
            return true
        }
        fun segmentContainsSegment(outer: Segment, inner: Segment): Boolean =
            PlanGeometry.distancePointToSegment(inner.start, outer) <= tol &&
                PlanGeometry.distancePointToSegment(inner.end, outer) <= tol
        return segmentContainsSegment(a, b) || segmentContainsSegment(b, a)
    }
}

/**
 * Resolutor puro de la vista derivada de recorte de huecos.
 *
 * **Precondicionado de visibilidad efectiva:** [elements] debe ser el snapshot
 * **efectivamente visible** según `ElementStylePolicy.visibleElements`
 * (visibilidad propia y de capa/nivel). El resolutor no conoce los catálogos
 * de capas ni de niveles: filtra únicamente `visible` de pared y hueco, por lo
 * que el llamante debe excluir previamente elementos de capas ocultas para
 * cumplir D-H2. Los elementos de capas bloqueadas permanecen visibles (se
 * recortan y dibujan) y su exclusión de hit/selección/edición corresponde a
 * `ElementStylePolicy.interactiveElements`.
 */
object WallCutResolver {

    fun resolve(
        elements: Map<GeometryId, GeometryElement>,
        options: WallJoinOptions = WallJoinOptions()
    ): WallCutGeometry = resolve(elements, WallJoinResolver.resolve(elements, options), options)

    fun resolve(
        elements: Map<GeometryId, GeometryElement>,
        joinResult: WallJoinResult,
        options: WallJoinOptions = WallJoinOptions()
    ): WallCutGeometry {
        val baseGeometry: WallJoinGeometry
        val baseDiagnostics: List<WallJoinDiagnostic>
        val baseFallback: Boolean
        when (joinResult) {
            is WallJoinResult.Failure -> {
                baseGeometry = joinResult.fallback
                baseDiagnostics = joinResult.diagnostics
                baseFallback = true
            }
            is WallJoinResult.Success -> {
                baseGeometry = joinResult.geometry
                baseDiagnostics = joinResult.geometry.diagnostics
                baseFallback = joinResult.geometry.isFallback
            }
        }

        val visibleOpenings = elements.values
            .filterIsInstance<WallOpeningElement>()
            .filter { it.visible }
            .sortedBy { it.id.value }
            .mapNotNull { opening ->
                val wall = elements[opening.wallId] as? WallElement
                if (wall == null || !wall.visible) null else opening to wall
            }

        if (baseFallback) {
            return buildFallback(
                baseGeometry = baseGeometry,
                visibleOpenings = visibleOpenings,
                diagnostics = baseDiagnostics,
                reason = "FALLBACK"
            )
        }

        // Conflicto sintético D-H1 en una snapshot no validada: sin unión
        // booleana de huellas ni recorte parcial; fallback determinista.
        val conflictDiagnostics = ArrayList<WallJoinDiagnostic>()
        val openingsByWall = visibleOpenings.groupBy { it.second.id }
        for ((wallId, pairList) in openingsByWall.entries.sortedBy { it.key.value }) {
            val openings = pairList.map { it.first }
            val conflict = OpeningValidation.findFirstConflict(openings) ?: continue
            val (first, second) = conflict
            conflictDiagnostics.add(
                WallJoinDiagnostic(
                    code = WallJoinDiagnosticCode.CUTOUT_CONFLICT,
                    elementIds = listOf(first.id, second.id, wallId),
                    message = "Conflicto de huecos solapados o contiguos en la pared " +
                        "${wallId.value}: ${first.id.value} y ${second.id.value}; " +
                        "no se aplica unión booleana de huellas ni recorte parcial",
                    wallId = wallId
                )
            )
        }
        if (conflictDiagnostics.isNotEmpty()) {
            return buildFallback(
                baseGeometry = baseGeometry,
                visibleOpenings = visibleOpenings,
                diagnostics = baseDiagnostics + conflictDiagnostics,
                reason = "CONFLICT"
            )
        }

        val diagnostics = ArrayList<WallJoinDiagnostic>(baseDiagnostics)
        val cutStateByOpening = LinkedHashMap<GeometryId, OpeningCut>()
        val eligibleByWall = LinkedHashMap<GeometryId, MutableList<Pair<WallOpeningElement, List<Point2D>>>>()

        val outlineBoundsByWall: Map<GeometryId, BoundingBox> = baseGeometry.outlines
            .associate { outline ->
                outline.wallId to polygonsBounds(outline.polygons)
            }

        for ((opening, wall) in visibleOpenings) {
            val ownerPolygons = baseGeometry.outlineFor(wall.id)?.polygons ?: emptyList()
            if (!PlanGeometry.isWithinWall(wall, opening)) {
                diagnostics.add(
                    WallJoinDiagnostic(
                        code = WallJoinDiagnosticCode.INVALID_INPUT,
                        elementIds = listOf(opening.id, wall.id),
                        message = "El hueco ${opening.id.value} está fuera de los límites " +
                            "de la pared ${wall.id.value}; no se recorta parcialmente",
                        wallId = wall.id,
                        openingId = opening.id
                    )
                )
                cutStateByOpening[opening.id] = OpeningCut(
                    wallId = wall.id,
                    openingId = opening.id,
                    applied = false,
                    jambSegments = emptyList(),
                    reason = "INVALID_FOOTPRINT"
                )
                continue
            }

            val footprint = PlanGeometry.openingFootprint(wall, opening)
            val footprintArea = PlanGeometry.polygonAreaMm2(footprint)
            val intersectionArea = JtsOverlayAdapter.intersectionArea(
                ownerPolygons,
                footprint,
                options.precisionGridMm
            )
            if (intersectionArea == null) {
                return buildCutFailureFallback(
                    baseGeometry = baseGeometry,
                    visibleOpenings = visibleOpenings,
                    diagnostics = diagnostics + WallJoinDiagnostic(
                        code = WallJoinDiagnosticCode.CUTOUT_FAILED,
                        elementIds = listOf(opening.id, wall.id),
                        message = "No se pudo calcular la cobertura del hueco " +
                            "${opening.id.value} en la pared ${wall.id.value}",
                        wallId = wall.id,
                        openingId = opening.id
                    )
                )
            }
            val coverage = if (footprintArea > 0.0) {
                (intersectionArea / footprintArea).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val coverageIssue = coverage < 1.0 - GeometryTolerances.JOIN_OPENING_COVERAGE_EPSILON

            val otherWallOverlap = footprintIntersectsOtherWall(
                footprint = footprint,
                ownWallId = wall.id,
                outlines = baseGeometry.outlines,
                outlineBounds = outlineBoundsByWall,
                precisionGridMm = options.precisionGridMm
            )

            val startClearance = opening.offsetFromStartMm
            val endClearance = wall.lengthMm - (opening.offsetFromStartMm + opening.widthMm)
            val minimumClearance = min(startClearance, endClearance)
            val clearanceIssue = options.minimumOpeningClearanceMm > 0.0 &&
                minimumClearance < options.minimumOpeningClearanceMm - 1e-9

            val existingNearJoin = baseGeometry.diagnostics.any {
                it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN &&
                    it.openingId == opening.id
            }

            if (coverageIssue || otherWallOverlap || clearanceIssue || existingNearJoin) {
                if (coverageIssue || otherWallOverlap) {
                    diagnostics.add(
                        WallJoinDiagnostic(
                            code = WallJoinDiagnosticCode.CUTOUT_OPENING_NOT_CONTAINED,
                            elementIds = listOf(opening.id, wall.id),
                            message = "El hueco ${opening.id.value} no está totalmente " +
                                "contenido en la región propietaria de la pared " +
                                "${wall.id.value} (cobertura=" +
                                String.format(java.util.Locale.ROOT, "%.4f", coverage) +
                                "); no se recorta parcialmente",
                            wallId = wall.id,
                            openingId = opening.id,
                            coverageFraction = coverage
                        )
                    )
                }
                if (clearanceIssue && !existingNearJoin) {
                    diagnostics.add(
                        WallJoinDiagnostic(
                            code = WallJoinDiagnosticCode.OPENING_NEAR_JOIN,
                            elementIds = listOf(opening.id, wall.id),
                            message = "El hueco ${opening.id.value} está próximo a una " +
                                "unión en la pared ${wall.id.value}: holgura mínima a " +
                                "extremo=${String.format(java.util.Locale.ROOT, "%.4f", minimumClearance)} mm",
                            wallId = wall.id,
                            openingId = opening.id,
                            coverageFraction = coverage
                        )
                    )
                }
                val reason = when {
                    otherWallOverlap -> "OTHER_WALL_OVERLAP"
                    coverageIssue -> "NOT_CONTAINED"
                    clearanceIssue -> "CLEARANCE"
                    else -> "NEAR_JOIN"
                }
                cutStateByOpening[opening.id] = OpeningCut(
                    wallId = wall.id,
                    openingId = opening.id,
                    applied = false,
                    jambSegments = emptyList(),
                    reason = reason
                )
            } else {
                eligibleByWall.getOrPut(wall.id) { ArrayList() }.add(opening to footprint)
            }
        }

        val cutPolygonsByWall = HashMap<GeometryId, List<WallPolygon>>()
        for ((wallId, eligible) in eligibleByWall.entries.sortedBy { it.key.value }) {
            val baseOutline = baseGeometry.outlineFor(wallId)
            val basePolygons = baseOutline?.polygons ?: emptyList()
            val result = JtsOverlayAdapter.subtractFootprints(
                basePolygons,
                eligible.map { it.second },
                options.precisionGridMm
            )
            when (result) {
                is CutSubtractOutcome.Failure -> {
                    val failedDiagnostic = WallJoinDiagnostic(
                        code = WallJoinDiagnosticCode.CUTOUT_FAILED,
                        elementIds = eligible.map { it.first.id } + wallId,
                        message = "No se pudo aplicar el recorte en la pared ${wallId.value}: " +
                            result.message,
                        wallId = wallId
                    )
                    return buildCutFailureFallback(
                        baseGeometry = baseGeometry,
                        visibleOpenings = visibleOpenings,
                        diagnostics = diagnostics + failedDiagnostic
                    )
                }
                is CutSubtractOutcome.Success -> {
                    cutPolygonsByWall[wallId] = result.polygons
                    if (result.polygons.isEmpty()) {
                        diagnostics.add(
                            WallJoinDiagnostic(
                                code = WallJoinDiagnosticCode.CUTOUT_EMPTY_REGION,
                                elementIds = listOf(wallId),
                                message = "La pared ${wallId.value} no conserva región " +
                                    "visible tras el recorte de huecos",
                                wallId = wallId
                            )
                        )
                    }
                    val wall = elements[wallId] as? WallElement
                    for ((opening, _) in eligible) {
                        val jambs = wall?.let { jambSegmentsFor(it, opening) } ?: emptyList()
                        cutStateByOpening[opening.id] = OpeningCut(
                            wallId = wallId,
                            openingId = opening.id,
                            applied = true,
                            jambSegments = jambs,
                            reason = null
                        )
                    }
                }
            }
        }

        val outlines = baseGeometry.outlines.map { outline ->
            val replaced = cutPolygonsByWall[outline.wallId]
            WallCutOutline(
                wallId = outline.wallId,
                polygons = replaced ?: outline.polygons
            )
        }
        val boundaryLoops = if (cutPolygonsByWall.isEmpty()) {
            // Sin recortes aplicados la frontera visible coincide exactamente
            // con la de RAW_UNION (ya atribuida); no se repite el overlay.
            baseGeometry.boundaryLoops
        } else {
            when (val boundaryOutcome = JtsOverlayAdapter.cutUnionBoundaryRings(
                outlines.map { it.polygons },
                options.precisionGridMm
            )) {
                is CutBoundaryOutcome.Failure -> {
                    return buildCutFailureFallback(
                        baseGeometry = baseGeometry,
                        visibleOpenings = visibleOpenings,
                        diagnostics = diagnostics + WallJoinDiagnostic(
                            code = WallJoinDiagnosticCode.CUTOUT_FAILED,
                            elementIds = emptyList(),
                            message = "No se pudo calcular la frontera visible recortada: " +
                                boundaryOutcome.message
                        )
                    )
                }
                is CutBoundaryOutcome.Success -> {
                    val (loops, unattributed) = attributeBoundaryLoops(
                        rings = boundaryOutcome.rings,
                        outlines = outlines
                    )
                    if (unattributed > 0) {
                        return buildCutFailureFallback(
                            baseGeometry = baseGeometry,
                            visibleOpenings = visibleOpenings,
                            diagnostics = diagnostics + WallJoinDiagnostic(
                                code = WallJoinDiagnosticCode.UNATTRIBUTED_BOUNDARY,
                                elementIds = emptyList(),
                                message = "Atribución de contorno recortado incompleta: " +
                                    "$unattributed segmentos sin pared propietaria; no se " +
                                    "asigna ninguna pared arbitrariamente"
                            )
                        )
                    }
                    loops
                }
            }
        }
        val openingCuts = visibleOpenings.map { (opening, wall) ->
            cutStateByOpening[opening.id] ?: OpeningCut(
                wallId = wall.id,
                openingId = opening.id,
                applied = false,
                jambSegments = emptyList(),
                reason = "NOT_CUT"
            )
        }
        return WallCutGeometry(
            isFallback = false,
            outlines = outlines,
            openings = openingCuts,
            diagnostics = normalizeDiagnostics(diagnostics),
            boundaryLoops = boundaryLoops
        )
    }

    private fun buildFallback(
        baseGeometry: WallJoinGeometry,
        visibleOpenings: List<Pair<WallOpeningElement, WallElement>>,
        diagnostics: List<WallJoinDiagnostic>,
        reason: String
    ): WallCutGeometry = WallCutGeometry(
        isFallback = true,
        outlines = baseGeometry.outlines.map { WallCutOutline(it.wallId, it.polygons) },
        openings = visibleOpenings.map { (opening, wall) ->
            OpeningCut(
                wallId = wall.id,
                openingId = opening.id,
                applied = false,
                jambSegments = emptyList(),
                reason = reason
            )
        },
        diagnostics = normalizeDiagnostics(diagnostics),
        boundaryLoops = baseGeometry.boundaryLoops
    )

    private fun buildCutFailureFallback(
        baseGeometry: WallJoinGeometry,
        visibleOpenings: List<Pair<WallOpeningElement, WallElement>>,
        diagnostics: List<WallJoinDiagnostic>
    ): WallCutGeometry = buildFallback(
        baseGeometry = baseGeometry,
        visibleOpenings = visibleOpenings,
        diagnostics = diagnostics,
        reason = "CUTOUT_FAILED"
    )

    private fun attributeBoundaryLoops(
        rings: List<OverlayBoundaryRing>,
        outlines: List<WallCutOutline>
    ): Pair<List<BoundaryLoop>, Int> {
        val ownerSegments = ArrayList<Pair<GeometryId, List<Pair<Point2D, Point2D>>>>()
        for (outline in outlines) {
            if (outline.polygons.isEmpty()) continue
            ownerSegments.add(outline.wallId to boundarySegments(outline.polygons))
        }
        val loops = ArrayList<BoundaryLoop>(rings.size)
        var unattributed = 0
        for (ring in rings) {
            val loopWallIds = LinkedHashSet<GeometryId>()
            for (i in ring.points.indices) {
                val a = ring.points[i]
                val b = ring.points[(i + 1) % ring.points.size]
                if (a.distanceTo(b) <= GeometryTolerances.GEOMETRIC_EPSILON) continue
                val midpoint = Point2D((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
                var attributed = false
                for ((wallId, segments) in ownerSegments) {
                    if (pointOnBoundary(midpoint, segments)) {
                        loopWallIds.add(wallId)
                        attributed = true
                    }
                }
                if (!attributed) unattributed++
            }
            if (loopWallIds.isNotEmpty()) {
                loops.add(
                    BoundaryLoop(
                        points = ring.points.toList(),
                        isHole = ring.isHole,
                        wallIds = loopWallIds.toSet()
                    )
                )
            }
        }
        return loops to unattributed
    }

    private fun boundarySegments(polygons: List<WallPolygon>): List<Pair<Point2D, Point2D>> {
        val segments = ArrayList<Pair<Point2D, Point2D>>()
        fun addRing(ring: List<Point2D>) {
            for (i in ring.indices) {
                val j = (i + 1) % ring.size
                if (ring[i].distanceTo(ring[j]) > GeometryTolerances.GEOMETRIC_EPSILON) {
                    segments.add(ring[i] to ring[j])
                }
            }
        }
        for (polygon in polygons) {
            addRing(polygon.exterior)
            for (hole in polygon.holes) addRing(hole)
        }
        return segments
    }

    private fun pointOnBoundary(
        point: Point2D,
        segments: List<Pair<Point2D, Point2D>>
    ): Boolean {
        for (segment in segments) {
            val distance = PlanGeometry.distancePointToSegment(
                point,
                Segment(segment.first, segment.second)
            )
            if (distance <= GeometryTolerances.JOIN_BOUNDARY_MATCH_MM) return true
        }
        return false
    }

    private fun footprintIntersectsOtherWall(
        footprint: List<Point2D>,
        ownWallId: GeometryId,
        outlines: List<WallOutline>,
        outlineBounds: Map<GeometryId, BoundingBox>,
        precisionGridMm: Double?
    ): Boolean {
        val footprintBounds = PlanGeometry.polygonBounds(footprint)
        val tol = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
        for (outline in outlines) {
            if (outline.wallId == ownWallId) continue
            if (outline.polygons.isEmpty()) continue
            val bounds = outlineBounds[outline.wallId] ?: continue
            if (footprintBounds.max.x < bounds.min.x - tol ||
                footprintBounds.min.x > bounds.max.x + tol ||
                footprintBounds.max.y < bounds.min.y - tol ||
                footprintBounds.min.y > bounds.max.y + tol
            ) {
                continue
            }
            val area = JtsOverlayAdapter.intersectionArea(
                outline.polygons,
                footprint,
                precisionGridMm
            ) ?: return true
            if (area > 0.0) return true
        }
        return false
    }

    private fun polygonsBounds(polygons: List<WallPolygon>): BoundingBox {
        var minX = Double.POSITIVE_INFINITY
        var minY = Double.POSITIVE_INFINITY
        var maxX = Double.NEGATIVE_INFINITY
        var maxY = Double.NEGATIVE_INFINITY
        for (polygon in polygons) {
            for (point in polygon.exterior) {
                minX = min(minX, point.x)
                minY = min(minY, point.y)
                maxX = max(maxX, point.x)
                maxY = max(maxY, point.y)
            }
        }
        if (!minX.isFinite() || !minY.isFinite() || !maxX.isFinite() || !maxY.isFinite()) {
            return BoundingBox(Point2D(0.0, 0.0), Point2D(0.0, 0.0))
        }
        return BoundingBox(Point2D(minX, minY), Point2D(maxX, maxY))
    }

    private fun jambSegmentsFor(
        wall: WallElement,
        opening: WallOpeningElement
    ): List<Segment> {
        val normal = PlanGeometry.leftNormal(wall)
        val half = wall.thicknessMm / 2.0
        val offset = Point2D(normal.x * half, normal.y * half)
        val start = opening.placement.start
        val end = opening.placement.end
        return listOf(
            Segment(
                Point2D(start.x - offset.x, start.y - offset.y),
                Point2D(start.x + offset.x, start.y + offset.y)
            ),
            Segment(
                Point2D(end.x - offset.x, end.y - offset.y),
                Point2D(end.x + offset.x, end.y + offset.y)
            )
        )
    }

    private fun normalizeDiagnostics(
        diagnostics: List<WallJoinDiagnostic>
    ): List<WallJoinDiagnostic> {
        val seen = HashSet<String>()
        val unique = ArrayList<WallJoinDiagnostic>(diagnostics.size)
        for (diagnostic in diagnostics) {
            val key = listOf(
                diagnostic.code.name,
                diagnostic.wallId?.value ?: "",
                diagnostic.openingId?.value ?: "",
                diagnostic.elementIds.joinToString(",") { it.value },
                diagnostic.message
            ).joinToString("|")
            if (seen.add(key)) unique.add(diagnostic)
        }
        return unique.sortedWith(
            compareBy<WallJoinDiagnostic>(
                { it.code.ordinal },
                { it.openingId?.value ?: "" },
                { it.wallId?.value ?: "" },
                { it.elementIds.joinToString(",") { id -> id.value } },
                { it.message }
            )
        )
    }
}

/**
 * Caché de la vista derivada de recorte invalidada por revisión del modelo y
 * ámbito (nivel/snapshot visible). Nunca asocia geometría antigua a una
 * revisión nueva.
 */
class WallCutCache(
    private val options: WallJoinOptions = WallJoinOptions()
) {
    private var cachedRevision: Long = Long.MIN_VALUE
    private var cachedScopeKey: String = ""
    private var cachedResult: WallCutGeometry? = null
    private var hitCount: Long = 0L
    private var missCount: Long = 0L

    /**
     * Resolución consistente sobre el snapshot completo del modelo. El
     * llamante puede aportar [scopeKey] (p. ej. nivel activo); para filtros de
     * visibilidad/nivel se recomienda usar la sobrecarga con snapshot visible
     * y clave de ámbito explícita. Si el modelo incluye capas ocultas, el
     * snapshot debe pre-filtrarse con `ElementStylePolicy.visibleElements`
     * (precondicionado D-H2 de [WallCutResolver.resolve]).
     *
     * Bajo contención sostenida (la revisión cambia en los 4 intentos) se
     * devuelve una resolución no cacheada del último snapshot; nunca se asocia
     * Geometría a una revisión distinta ni se corrompe la entrada de caché.
     */
    @Synchronized
    fun resolve(model: GeometryModel, scopeKey: String = ""): WallCutGeometry =
        resolveConsistent(
            revisionProvider = { model.currentRevision() },
            snapshotProvider = { model.snapshot() },
            scopeKey = scopeKey
        )

    @Synchronized
    internal fun resolveConsistent(
        revisionProvider: () -> Long,
        snapshotProvider: () -> Map<GeometryId, GeometryElement>,
        scopeKey: String = ""
    ): WallCutGeometry {
        repeat(MAX_CONSISTENCY_ATTEMPTS) {
            val revisionBefore = revisionProvider()
            val snapshot = snapshotProvider()
            val revisionAfter = revisionProvider()
            if (revisionBefore == revisionAfter) {
                return resolve(snapshot, revisionAfter, scopeKey, null)
            }
        }
        missCount++
        return WallCutResolver.resolve(snapshotProvider(), options)
    }

    @Synchronized
    fun resolve(
        snapshot: Map<GeometryId, GeometryElement>,
        revision: Long
    ): WallCutGeometry = resolve(snapshot, revision, "", null)

    @Synchronized
    fun resolve(
        snapshot: Map<GeometryId, GeometryElement>,
        revision: Long,
        scopeKey: String,
        joinResult: WallJoinResult? = null
    ): WallCutGeometry {
        val cached = cachedResult
        if (cached != null && cachedRevision == revision && cachedScopeKey == scopeKey) {
            hitCount++
            return cached
        }
        val result = if (joinResult != null) {
            WallCutResolver.resolve(snapshot, joinResult, options)
        } else {
            WallCutResolver.resolve(snapshot, options)
        }
        cachedRevision = revision
        cachedScopeKey = scopeKey
        cachedResult = result
        missCount++
        return result
    }

    @Synchronized
    fun invalidate() {
        cachedRevision = Long.MIN_VALUE
        cachedScopeKey = ""
        cachedResult = null
    }

    @Synchronized
    fun cacheHits(): Long = hitCount

    @Synchronized
    fun cacheMisses(): Long = missCount

    companion object {
        private const val MAX_CONSISTENCY_ATTEMPTS = 4
    }
}
