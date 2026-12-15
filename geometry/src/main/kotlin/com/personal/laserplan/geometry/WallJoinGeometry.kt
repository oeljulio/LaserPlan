package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.jts.JtsOverlayAdapter
import com.personal.laserplan.geometry.jts.OverlayOutcome
import java.util.Locale
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

/**
 * Polígono propio de una pared en la geometría derivada RAW_UNION.
 *
 * [exterior] está orientado en sentido antihorario y [holes] en sentido
 * horario (si existen). Las coordenadas están en milímetros. No almacena
 * estado ni referencias al modelo: es una representación derivada.
 */
data class WallPolygon(
    val exterior: List<Point2D>,
    val holes: List<List<Point2D>> = emptyList()
) {
    init {
        require(exterior.size >= 3) { "El contorno exterior necesita al menos 3 puntos" }
        require(holes.all { it.size >= 3 }) { "Cada agujero necesita al menos 3 puntos" }
    }

    fun areaMm2(): Double {
        val shellArea = PlanGeometry.polygonAreaMm2(exterior)
        val holesArea = holes.sumOf { PlanGeometry.polygonAreaMm2(it) }
        return (shellArea - holesArea).coerceAtLeast(0.0)
    }

    /**
     * Indica si el punto está dentro del polígono (incluido su borde) y fuera
     * de sus agujeros. Para el borde de un agujero se devuelve false; el
     * HitTester comprueba después la distancia al contorno con tolerancia.
     */
    fun contains(point: Point2D): Boolean {
        if (!PlanGeometry.polygonContains(exterior, point)) return false
        return holes.none { PlanGeometry.polygonContains(it, point) }
    }

    fun distanceToBoundary(point: Point2D): Double {
        var best = Double.POSITIVE_INFINITY
        fun checkRing(ring: List<Point2D>) {
            for (i in ring.indices) {
                val j = (i + 1) % ring.size
                val distance = PlanGeometry.distancePointToSegment(
                    point,
                    Segment(ring[i], ring[j])
                )
                if (distance < best) best = distance
            }
        }
        checkRing(exterior)
        for (hole in holes) checkRing(hole)
        return best
    }
}

/**
 * Región propietaria derivada de una pared.
 *
 * Puede contener varios polígonos (multipolígono) y agujeros. Cada pared
 * visible conserva su [wallId], incluso si su región queda vacía por completo.
 */
data class WallOutline(
    val wallId: GeometryId,
    val polygons: List<WallPolygon>
) {
    fun areaMm2(): Double = polygons.sumOf { it.areaMm2() }

    fun contains(point: Point2D): Boolean = polygons.any { it.contains(point) }

    fun distanceToBoundary(point: Point2D): Double =
        polygons.minOfOrNull { it.distanceToBoundary(point) } ?: Double.POSITIVE_INFINITY
}

/**
 * Bucle del contorno de la unión RAW_UNION (frontera exterior o hueco
 * interior, incluidos los vacíos de habitaciones). [wallIds] contiene las
 * paredes propietarias cuyos bordes coinciden con algún segmento del bucle.
 */
data class BoundaryLoop(
    val points: List<Point2D>,
    val isHole: Boolean,
    val wallIds: Set<GeometryId>
) {
    init {
        require(points.size >= 3) { "Un bucle de contorno necesita al menos 3 puntos" }
    }
}

/**
 * Relación derivada y de solo lectura entre una habitación y sus paredes.
 * No sustituye a [RoomElement]: conserva el orden de [wallIds] del modelo.
 */
data class RoomWallRelation(
    val roomId: GeometryId,
    val wallIds: List<GeometryId>
)

enum class WallJoinDiagnosticCode {
    OPENING_NEAR_JOIN,
    EMPTY_WALL_REGION,
    INVALID_OPTIONS,
    INVALID_PRECISION,
    INVALID_INPUT,
    OVERLAY_FAILED,
    INVALID_OUTPUT_GEOMETRY,
    UNATTRIBUTED_BOUNDARY
}

/**
 * Diagnóstico de la unión derivada. Nunca modifica el modelo.
 */
data class WallJoinDiagnostic(
    val code: WallJoinDiagnosticCode,
    val elementIds: List<GeometryId>,
    val message: String,
    val wallId: GeometryId? = null,
    val openingId: GeometryId? = null,
    val coverageFraction: Double? = null
)

/**
 * Política explícita ante huecos cuya huella queda parcialmente fuera de la
 * región propietaria de su pared (o dentro de la zona de exclusión mínima).
 *
 * - [DIAGNOSE]: devuelve Success con diagnósticos; no oculta el aviso.
 * - [FAIL]: devuelve Failure con diagnósticos y geometría de respaldo
 *   determinista (perfiles crudos por pared, sin modificar el modelo).
 */
enum class OpeningJoinPolicy {
    DIAGNOSE,
    FAIL
}

/**
 * Opciones del motor RAW_UNION.
 *
 * @param precisionGridMm null = overlay flotante robusto (por defecto);
 *        valor positivo finito = rejilla fija en milímetros aplicada a la
 *        entrada y a la salida de las operaciones booleanas.
 * @param openingJoinPolicy política explícita para huecos próximos a uniones.
 * @param minimumOpeningClearanceMm distancia mínima opcional desde los extremos
 *        de la pared; 0 desactiva esta comprobación adicional.
 */
data class WallJoinOptions(
    val precisionGridMm: Double? = null,
    val openingJoinPolicy: OpeningJoinPolicy = OpeningJoinPolicy.DIAGNOSE,
    val minimumOpeningClearanceMm: Double = 0.0
)

/**
 * Geometría derivada de la unión sólida RAW_UNION de perfiles de pared.
 *
 * No es fuente de verdad ni se persiste. Las regiones de [outlines] son
 * propietarias únicas y disjuntas; [unionAreaMm2] es el área de la unión
 * booleana (null en geometría de respaldo). [diagnostics] contiene avisos
 * deterministas sin alterar el modelo.
 */
data class WallJoinGeometry(
    val outlines: List<WallOutline>,
    val boundaryLoops: List<BoundaryLoop>,
    val roomRelations: List<RoomWallRelation>,
    val diagnostics: List<WallJoinDiagnostic> = emptyList(),
    val unionAreaMm2: Double? = null,
    val isFallback: Boolean = false
) {
    fun outlineFor(wallId: GeometryId): WallOutline? =
        outlines.firstOrNull { it.wallId == wallId }

    /**
     * Segmentos de la frontera visible de la unión atribuidos a [wallId].
     *
     * Se usa para resaltar una pared seleccionada sin volver a dibujar su
     * perfil original sobre la geometría unificada. Un segmento pertenece a la
     * pared si su punto medio cae sobre la frontera de su región propietaria.
     * En fallback devuelve la frontera de los perfiles crudos (la geometría de
     * respaldo explícita). Si la pared no conserva región visible, devuelve
     * una lista vacía.
     */
    fun boundarySegmentsForWall(wallId: GeometryId): List<Segment> {
        val outline = outlineFor(wallId) ?: return emptyList()
        if (outline.polygons.isEmpty()) return emptyList()
        val result = ArrayList<Segment>()
        for (loop in boundaryLoops) {
            for (i in loop.points.indices) {
                val a = loop.points[i]
                val b = loop.points[(i + 1) % loop.points.size]
                if (a.distanceTo(b) <= GeometryTolerances.GEOMETRIC_EPSILON) continue
                val midpoint = Point2D((a.x + b.x) / 2.0, (a.y + b.y) / 2.0)
                if (outline.distanceToBoundary(midpoint) <=
                    GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
                ) {
                    result.add(Segment(a, b))
                }
            }
        }
        return result
    }

    fun roomsForWall(wallId: GeometryId): List<GeometryId> =
        roomRelations.filter { wallId in it.wallIds }.map { it.roomId }

    val totalAreaMm2: Double
        get() = outlines.sumOf { it.areaMm2() }
}

sealed interface WallJoinResult {
    data class Success(val geometry: WallJoinGeometry) : WallJoinResult
    data class Failure(
        val diagnostics: List<WallJoinDiagnostic>,
        val fallback: WallJoinGeometry
    ) : WallJoinResult
}

/**
 * Motor RAW_UNION puro y derivado.
 *
 * - Calcula perfiles rectangulares exactos por pared y su unión booleana.
 * - Reparte las regiones solapadas en propietarios únicos y disjuntos con el
 *   orden provisional: espesor descendente, longitud descendente, ID.
 * - Conserva todos los IDs originales; nunca modifica el modelo, huecos,
 *   habitaciones, ejes, espesores ni alturas.
 * - No implementa NOMINAL_SUM, ingletes constructivos ni prioridades de
 *   materiales.
 */
object WallJoinResolver {

    private const val CLEARANCE_EPS = 1e-9
    private const val L_CORNER_ANGLE_TOLERANCE_DEG = 1.0

    private data class WallEndpointExtensions(
        val startMm: Double = 0.0,
        val endMm: Double = 0.0
    )

    fun resolve(
        elements: Map<GeometryId, GeometryElement>,
        options: WallJoinOptions = WallJoinOptions()
    ): WallJoinResult {
        val optionDiagnostics = validateOptions(options)
        if (optionDiagnostics.isNotEmpty()) {
            return WallJoinResult.Failure(
                optionDiagnostics,
                buildFallbackGeometry(elements, optionDiagnostics)
            )
        }
        return try {
            resolveValidOptions(elements, options)
        } catch (e: Exception) {
            val diagnostic = WallJoinDiagnostic(
                code = WallJoinDiagnosticCode.OVERLAY_FAILED,
                elementIds = emptyList(),
                message = "Fallo inesperado de unión RAW_UNION: ${e.message ?: e::class.simpleName}"
            )
            WallJoinResult.Failure(
                listOf(diagnostic),
                buildFallbackGeometry(elements, listOf(diagnostic))
            )
        }
    }

    private fun validateOptions(options: WallJoinOptions): List<WallJoinDiagnostic> {
        val diagnostics = ArrayList<WallJoinDiagnostic>()
        val grid = options.precisionGridMm
        if (grid != null && (!grid.isFinite() || grid <= 0.0)) {
            diagnostics.add(
                WallJoinDiagnostic(
                    code = WallJoinDiagnosticCode.INVALID_PRECISION,
                    elementIds = emptyList(),
                    message = "La rejilla de precisión debe ser positiva y finita: $grid mm"
                )
            )
        }
        val clearance = options.minimumOpeningClearanceMm
        if (!clearance.isFinite() || clearance < 0.0) {
            diagnostics.add(
                WallJoinDiagnostic(
                    code = WallJoinDiagnosticCode.INVALID_OPTIONS,
                    elementIds = emptyList(),
                    message = "La distancia mínima de huecos debe ser no negativa y finita: $clearance mm"
                )
            )
        }
        return diagnostics.sortedWith(diagnosticComparator())
    }

    private fun resolveValidOptions(
        elements: Map<GeometryId, GeometryElement>,
        options: WallJoinOptions
    ): WallJoinResult {
        val visibleWalls = elements.values
            .filterIsInstance<WallElement>()
            .filter { it.visible }
            .sortedBy { it.id.value }

        val endpointExtensions = lCornerEndpointExtensions(visibleWalls)
        val profilesById = LinkedHashMap<GeometryId, List<Point2D>>()
        for (wall in visibleWalls) {
            profilesById[wall.id] = rawWallProfile(wall, endpointExtensions[wall.id])
        }

        val priorityOrderedWalls = visibleWalls.sortedWith(
            compareBy<WallElement>(
                { -it.thicknessMm },
                { -it.lengthMm },
                { it.id.value }
            )
        )
        val orderedProfiles = ArrayList<Pair<GeometryId, List<Point2D>>>(priorityOrderedWalls.size)
        for (wall in priorityOrderedWalls) {
            val profile = profilesById[wall.id]
            if (profile == null) {
                val diagnostic = WallJoinDiagnostic(
                    code = WallJoinDiagnosticCode.INVALID_INPUT,
                    elementIds = listOf(wall.id),
                    message = "No se pudo construir el perfil de la pared ${wall.id.value}",
                    wallId = wall.id
                )
                val diagnostics = listOf(diagnostic)
                return WallJoinResult.Failure(
                    diagnostics,
                    buildFallbackGeometry(elements, diagnostics)
                )
            }
            orderedProfiles.add(wall.id to profile)
        }

        val overlayOutcome = JtsOverlayAdapter.resolve(orderedProfiles, options.precisionGridMm)
        if (overlayOutcome is OverlayOutcome.Failure) {
            val diagnostic = WallJoinDiagnostic(
                code = overlayOutcome.code,
                elementIds = emptyList(),
                message = overlayOutcome.message
            )
            val diagnostics = listOf(diagnostic)
            return WallJoinResult.Failure(diagnostics, buildFallbackGeometry(elements, diagnostics))
        }
        val overlay = (overlayOutcome as OverlayOutcome.Success).result
        return assembleGeometryResult(elements, overlay, options)
    }

    /**
     * Ensambla la geometría derivada y su atribución a partir del resultado del
     * overlay. Separado como `internal` para poder auditar casos controlados de
     * atribución incompleta en pruebas del módulo; no es API pública.
     */
    internal fun assembleGeometryResult(
        elements: Map<GeometryId, GeometryElement>,
        overlay: com.personal.laserplan.geometry.jts.OverlayResult,
        options: WallJoinOptions
    ): WallJoinResult {
        val visibleWalls = elements.values
            .filterIsInstance<WallElement>()
            .filter { it.visible }
            .sortedBy { it.id.value }

        val outlines = ArrayList<WallOutline>(visibleWalls.size)
        val ownerSegments = LinkedHashMap<GeometryId, List<Pair<Point2D, Point2D>>>()
        val diagnostics = ArrayList<WallJoinDiagnostic>()
        for (wall in visibleWalls) {
            val polygons = overlay.owners[wall.id] ?: emptyList()
            val outline = WallOutline(wall.id, polygons)
            outlines.add(outline)
            ownerSegments[wall.id] = boundarySegments(polygons)
            if (polygons.isEmpty()) {
                diagnostics.add(
                    WallJoinDiagnostic(
                        code = WallJoinDiagnosticCode.EMPTY_WALL_REGION,
                        elementIds = listOf(wall.id),
                        message = "La pared ${wall.id.value} no conserva región propietaria tras la unión",
                        wallId = wall.id
                    )
                )
            }
        }

        val boundaryLoops = ArrayList<BoundaryLoop>(overlay.boundaryRings.size)
        var unattributedSegments = 0
        for (ring in overlay.boundaryRings) {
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
                if (!attributed) {
                    unattributedSegments++
                }
            }
            // No se asigna ninguna pared por aproximación ni se publica un bucle
            // sin propietario; la atribución incompleta invalida el resultado.
            if (loopWallIds.isNotEmpty()) {
                boundaryLoops.add(
                    BoundaryLoop(
                        points = ring.points.toList(),
                        isHole = ring.isHole,
                        wallIds = loopWallIds.toSet()
                    )
                )
            }
        }
        if (unattributedSegments > 0) {
            val diagnostic = WallJoinDiagnostic(
                code = WallJoinDiagnosticCode.UNATTRIBUTED_BOUNDARY,
                elementIds = emptyList(),
                message = "Atribución de contorno incompleta: $unattributedSegments segmentos sin pared propietaria; no se asigna ninguna pared arbitrariamente"
            )
            val allDiagnostics = (diagnostics + diagnostic).sortedWith(diagnosticComparator())
            return WallJoinResult.Failure(allDiagnostics, buildFallbackGeometry(elements, allDiagnostics))
        }

        val roomRelations = elements.values
            .filterIsInstance<RoomElement>()
            .sortedBy { it.id.value }
            .map { room -> RoomWallRelation(room.id, room.wallIds.toList()) }

        val openingDiagnostics = ArrayList<WallJoinDiagnostic>()
        val openings = elements.values
            .filterIsInstance<WallOpeningElement>()
            .sortedBy { it.id.value }
        for (opening in openings) {
            val wall = elements[opening.wallId] as? WallElement
            if (wall == null || !wall.visible) continue
            if (!PlanGeometry.isWithinWall(wall, opening)) {
                val diagnostic = WallJoinDiagnostic(
                    code = WallJoinDiagnosticCode.INVALID_INPUT,
                    elementIds = listOf(opening.id, wall.id),
                    message = "El hueco ${opening.id.value} está fuera de los límites de la pared ${wall.id.value}",
                    wallId = wall.id,
                    openingId = opening.id
                )
                val allDiagnostics = (diagnostics + diagnostic).sortedWith(diagnosticComparator())
                return WallJoinResult.Failure(
                    allDiagnostics,
                    buildFallbackGeometry(elements, allDiagnostics)
                )
            }
            val ownerPolygons = overlay.owners[wall.id] ?: emptyList()
            val footprint = openingFootprint(wall, opening)
            val footprintArea = PlanGeometry.polygonAreaMm2(footprint)
            val intersectionArea = JtsOverlayAdapter.intersectionArea(
                ownerPolygons,
                footprint,
                options.precisionGridMm
            )
            if (intersectionArea == null) {
                val diagnostic = WallJoinDiagnostic(
                    code = WallJoinDiagnosticCode.OVERLAY_FAILED,
                    elementIds = listOf(opening.id, wall.id),
                    message = "No se pudo calcular la cobertura del hueco ${opening.id.value}",
                    wallId = wall.id,
                    openingId = opening.id
                )
                val allDiagnostics = (diagnostics + diagnostic).sortedWith(diagnosticComparator())
                return WallJoinResult.Failure(allDiagnostics, buildFallbackGeometry(elements, allDiagnostics))
            }
            val coverage = if (footprintArea > 0.0) {
                (intersectionArea / footprintArea).coerceIn(0.0, 1.0)
            } else {
                0.0
            }
            val startClearance = opening.offsetFromStartMm
            val endClearance = wall.lengthMm - (opening.offsetFromStartMm + opening.widthMm)
            val minimumClearance = min(startClearance, endClearance)
            val clearanceIssue = options.minimumOpeningClearanceMm > 0.0 &&
                minimumClearance < options.minimumOpeningClearanceMm - CLEARANCE_EPS
            val coverageIssue = coverage < 1.0 - GeometryTolerances.JOIN_OPENING_COVERAGE_EPSILON
            if (coverageIssue || clearanceIssue) {
                val percent = String.format(Locale.ROOT, "%.1f%%", coverage * 100.0)
                val message = buildString {
                    append("El hueco ${opening.id.value} está próximo a una unión en la pared ${wall.id.value}: ")
                    append("cobertura de huella en propietario=$percent")
                    if (clearanceIssue) {
                        append(", holgura mínima a extremo=")
                        append(String.format(Locale.ROOT, "%.1f mm", minimumClearance))
                    }
                }
                openingDiagnostics.add(
                    WallJoinDiagnostic(
                        code = WallJoinDiagnosticCode.OPENING_NEAR_JOIN,
                        elementIds = listOf(opening.id, wall.id),
                        message = message,
                        wallId = wall.id,
                        openingId = opening.id,
                        coverageFraction = coverage
                    )
                )
            }
        }
        diagnostics.addAll(openingDiagnostics)
        val sortedDiagnostics = diagnostics.sortedWith(diagnosticComparator())
        if (options.openingJoinPolicy == OpeningJoinPolicy.FAIL &&
            sortedDiagnostics.any { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN }
        ) {
            return WallJoinResult.Failure(
                sortedDiagnostics,
                buildFallbackGeometry(elements, sortedDiagnostics)
            )
        }

        val geometry = WallJoinGeometry(
            outlines = outlines.toList(),
            boundaryLoops = boundaryLoops.toList(),
            roomRelations = roomRelations,
            diagnostics = sortedDiagnostics,
            unionAreaMm2 = overlay.unionAreaMm2,
            isFallback = false
        )
        return WallJoinResult.Success(geometry)
    }

    private fun buildFallbackGeometry(
        elements: Map<GeometryId, GeometryElement>,
        diagnostics: List<WallJoinDiagnostic>
    ): WallJoinGeometry {
        val walls = elements.values
            .filterIsInstance<WallElement>()
            .filter { it.visible }
            .sortedBy { it.id.value }
        val outlines = ArrayList<WallOutline>(walls.size)
        val loops = ArrayList<BoundaryLoop>(walls.size)
        for (wall in walls) {
            val profile = rawWallProfile(wall)
            val polygon = WallPolygon(profile)
            val outline = WallOutline(wall.id, listOf(polygon))
            outlines.add(outline)
            loops.add(
                BoundaryLoop(
                    points = polygon.exterior,
                    isHole = false,
                    wallIds = setOf(wall.id)
                )
            )
        }
        val rooms = elements.values
            .filterIsInstance<RoomElement>()
            .sortedBy { it.id.value }
            .map { room -> RoomWallRelation(room.id, room.wallIds.toList()) }
        return WallJoinGeometry(
            outlines = outlines,
            boundaryLoops = loops,
            roomRelations = rooms,
            diagnostics = diagnostics,
            unionAreaMm2 = null,
            isFallback = true
        )
    }

    /**
     * Extensiones de perfil en vértices con exactamente dos paredes visibles
     * que forman una esquina L ortogonal (o dentro de la tolerancia de L de
     * `IntersectionDetector`). Cada perfil se prolonga hasta la cara exterior
     * de la pared concurrente, de modo que la unión L sea homogénea y sin
     * huecos en la esquina convexa. Los encuentros T, cruz, oblicuos y las
     * continuaciones colineales (más de dos paredes o ángulo no ortogonal) no
     * se alteran. El modelo, IDs, medidas y propietarios no cambian.
     */
    private fun lCornerEndpointExtensions(
        walls: List<WallElement>
    ): Map<GeometryId, WallEndpointExtensions> {
        if (walls.size < 2) return emptyMap()
        val incidentByVertex = LinkedHashMap<GeometryId, MutableList<WallElement>>()
        for (wall in walls) {
            incidentByVertex.getOrPut(wall.startVertexId) { ArrayList() }.add(wall)
            incidentByVertex.getOrPut(wall.endVertexId) { ArrayList() }.add(wall)
        }
        val startExtensions = HashMap<GeometryId, Double>()
        val endExtensions = HashMap<GeometryId, Double>()
        fun addAtVertex(wall: WallElement, vertexId: GeometryId, extensionMm: Double) {
            if (wall.startVertexId == vertexId) {
                startExtensions[wall.id] = (startExtensions[wall.id] ?: 0.0) + extensionMm
            }
            if (wall.endVertexId == vertexId) {
                endExtensions[wall.id] = (endExtensions[wall.id] ?: 0.0) + extensionMm
            }
        }
        for ((vertexId, incident) in incidentByVertex) {
            if (incident.size != 2) continue
            val first = incident[0]
            val second = incident[1]
            if (first.id == second.id) continue
            val angleDeg = PlanGeometry.acuteAngleDegrees(first.axis, second.axis)
            if (abs(angleDeg - 90.0) > L_CORNER_ANGLE_TOLERANCE_DEG) continue
            val sinAngle = sin(Math.toRadians(angleDeg))
            if (sinAngle <= CLEARANCE_EPS) continue
            addAtVertex(first, vertexId, second.thicknessMm / (2.0 * sinAngle))
            addAtVertex(second, vertexId, first.thicknessMm / (2.0 * sinAngle))
        }
        val result = LinkedHashMap<GeometryId, WallEndpointExtensions>()
        for (wall in walls) {
            val start = startExtensions[wall.id] ?: 0.0
            val end = endExtensions[wall.id] ?: 0.0
            if (start > 0.0 || end > 0.0) {
                result[wall.id] = WallEndpointExtensions(startMm = start, endMm = end)
            }
        }
        return result
    }

    private fun rawWallProfile(
        wall: WallElement,
        endpointExtensions: WallEndpointExtensions? = null
    ): List<Point2D> {
        val startExtension = endpointExtensions?.startMm ?: 0.0
        val endExtension = endpointExtensions?.endMm ?: 0.0
        val corners = if (startExtension == 0.0 && endExtension == 0.0) {
            PlanGeometry.corners(wall)
        } else {
            val direction = PlanGeometry.direction(wall)
            val normal = Point2D(-direction.y, direction.x)
            val half = wall.thicknessMm / 2.0
            val effectiveStart = Point2D(
                wall.axis.start.x - direction.x * startExtension,
                wall.axis.start.y - direction.y * startExtension
            )
            val effectiveEnd = Point2D(
                wall.axis.end.x + direction.x * endExtension,
                wall.axis.end.y + direction.y * endExtension
            )
            listOf(
                Point2D(
                    effectiveStart.x + normal.x * half,
                    effectiveStart.y + normal.y * half
                ),
                Point2D(
                    effectiveEnd.x + normal.x * half,
                    effectiveEnd.y + normal.y * half
                ),
                Point2D(
                    effectiveEnd.x - normal.x * half,
                    effectiveEnd.y - normal.y * half
                ),
                Point2D(
                    effectiveStart.x - normal.x * half,
                    effectiveStart.y - normal.y * half
                )
            )
        }
        val normalized = normalizeRing(corners, wantCounterClockwise = true)
        require(normalized != null) { "Perfil degenerado para pared ${wall.id.value}" }
        return normalized
    }

    private fun openingFootprint(
        wall: WallElement,
        opening: WallOpeningElement
    ): List<Point2D> {
        val dir = PlanGeometry.direction(wall)
        val normal = Point2D(-dir.y, dir.x)
        val half = wall.thicknessMm / 2.0
        val start = opening.placement.start
        val end = opening.placement.end
        val points = listOf(
            Point2D(start.x - normal.x * half, start.y - normal.y * half),
            Point2D(end.x - normal.x * half, end.y - normal.y * half),
            Point2D(end.x + normal.x * half, end.y + normal.y * half),
            Point2D(start.x + normal.x * half, start.y + normal.y * half)
        )
        return normalizeRing(points, wantCounterClockwise = true) ?: points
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

    private fun normalizeRing(
        rawPoints: List<Point2D>,
        wantCounterClockwise: Boolean
    ): List<Point2D>? {
        if (rawPoints.size < 3) return null
        val points = ArrayList<Point2D>(rawPoints.size)
        for (p in rawPoints) {
            if (points.isEmpty() || points.last().distanceTo(p) > GeometryTolerances.OUTLINE_EPSILON) {
                points.add(p)
            }
        }
        if (points.size >= 2 && points.first().distanceTo(points.last()) <= GeometryTolerances.OUTLINE_EPSILON) {
            points.removeAt(points.lastIndex)
        }
        if (points.size < 3) return null
        val signed = signedDoubleArea(points)
        if (abs(signed) <= GeometryTolerances.OUTLINE_EPSILON) return null
        val isCounterClockwise = signed > 0.0
        return if (isCounterClockwise == wantCounterClockwise) points.toList() else points.reversed()
    }

    private fun signedDoubleArea(points: List<Point2D>): Double {
        var sum = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            sum += points[i].x * points[j].y - points[j].x * points[i].y
        }
        return sum
    }

    private fun diagnosticComparator(): Comparator<WallJoinDiagnostic> =
        compareBy<WallJoinDiagnostic>(
            { it.code.ordinal },
            { it.openingId?.value ?: "" },
            { it.wallId?.value ?: "" },
            { it.elementIds.joinToString(",") { id -> id.value } },
            { it.message }
        )
}
