package com.personal.laserplan.geometry

import com.personal.laserplan.geometry.jts.JtsOverlayAdapter
import com.personal.laserplan.geometry.jts.OverlayOutcome
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.min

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
    /**
     * Índice de solo lectura derivado de [outlines]. La geometría de unión es
     * inmutable y se reutiliza desde la caché por revisión; indexar evita un
     * recorrido lineal en cada consulta de render y de hit-testing.
     *
     * Si existieran IDs repetidos se conserva el primer contorno, igual que el
     * recorrido lineal anterior.
     */
    private val outlinesByWallId: Map<GeometryId, WallOutline> by lazy {
        buildMap {
            for (outline in outlines) {
                if (!containsKey(outline.wallId)) put(outline.wallId, outline)
            }
        }
    }

    fun outlineFor(wallId: GeometryId): WallOutline? = outlinesByWallId[wallId]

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
    private val boundarySegmentsCache = HashMap<GeometryId, List<Segment>>()

    @Synchronized
    fun boundarySegmentsForWall(wallId: GeometryId): List<Segment> {
        val outline = outlineFor(wallId) ?: return emptyList()
        if (outline.polygons.isEmpty()) return emptyList()
        return boundarySegmentsCache.getOrPut(wallId) {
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
            result
        }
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
 * - En vértices con exactamente dos paredes visibles y ángulo no colineal,
 *   los perfiles derivados se recortan por la recta de inglete determinada
 *   por la intersección de las caras exteriores (válida solo si el corte cabe
 *   dentro de la longitud de ambas paredes), cerrando la esquina convexa y la
 *   cóncava sin prolongar perfiles más allá de los extremos reales.
 * - En vértices con tres o más paredes visibles se ordenan las direcciones
 *   salientes y se intersecan las caras adyacentes de cada sector angular:
 *   cada pared recibe esos puntos en sus caras y el polígono central entre
 *   sectores completa el núcleo del vértice. T/continuaciones colineales y
 *   configuraciones fuera de longitud conservan la unión directa.
 * - No implementa NOMINAL_SUM global, ingletes constructivos generales,
 *   biseles ni prioridades de materiales.
 */
object WallJoinResolver {

    private const val CLEARANCE_EPS = 1e-9

    private data class WallEndpointMiter(
        val leftCorner: Point2D,
        val rightCorner: Point2D
    )

    private data class WallEndpointMiters(
        val start: WallEndpointMiter? = null,
        val end: WallEndpointMiter? = null
    )

    private data class CornerEndpoint(
        val wall: WallElement,
        val position: Point2D,
        val outgoing: Point2D,
        val lengthMm: Double
    )

    private data class CornerMiterCandidate(
        val vertexId: GeometryId,
        val first: CornerEndpoint,
        val firstMiter: WallEndpointMiter,
        val firstExtentMm: Double,
        val second: CornerEndpoint,
        val secondMiter: WallEndpointMiter,
        val secondExtentMm: Double
    ) {
        fun extentFor(wallId: GeometryId): Double? = when (wallId) {
            first.wall.id -> firstExtentMm
            second.wall.id -> secondExtentMm
            else -> null
        }
    }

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

        val twoWallMiters = cornerEndpointMiters(visibleWalls)
        val multiWall = multiWallVertexMiters(visibleWalls)
        val endpointMiters = mergeEndpointMiters(twoWallMiters, multiWall.miters)
        val profilesById = LinkedHashMap<GeometryId, List<Point2D>>()
        for (wall in visibleWalls) {
            profilesById[wall.id] = rawWallProfile(wall, endpointMiters[wall.id])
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

        val overlayOutcome = JtsOverlayAdapter.resolve(
            orderedProfiles,
            options.precisionGridMm,
            multiWall.coreProfiles
        )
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
     * Cortes de inglete derivados en vértices con exactamente dos paredes
     * visibles y ángulo no colineal.
     *
     * Para cada vértice se toman las direcciones salientes de ambas paredes
     * (desde el vértice hacia el otro extremo) y se ordenan para que el cruce
     * sea positivo. Las caras exteriores son la cara derecha de la primera
     * dirección y la cara izquierda de la segunda; su intersección P define,
     * junto con su opuesta Q = 2V - P sobre las caras interiores, la recta de
     * inglete que pasa por V. Cada perfil se recorta por esa recta en el lado
     * que contiene su extremo lejano, reemplazando el cap cuadrado por el
     * segmento P-Q. El corte solo se aplica si sus intersecciones con las
     * caras caen estrictamente dentro de la longitud de ambas paredes; así no
     * se prolonga ninguna pared más allá de su extremo real y los casos casi
     * paralelos o colineales conservan la unión directa de perfiles.
     *
     * La construcción es exacta para cualquier ángulo y combinación de
     * espesores, cubre tanto giros convexos como cóncavos y preserva el área
     * de cada perfil rectangular original. Si una pared recibiría inglete en
     * ambos extremos y los cortes se solapan (`|t_start| + |t_end| > L`), se
     * descartan esas esquinas para no producir perfiles inválidos ni recortar
     * la pared más allá de su longitud real. Este cálculo P-Q solo se aplica a
     * vértices con exactamente dos paredes; los de tres o más se tratan en
     * `multiWallVertexMiters` y los colineales no se alteran. El modelo, IDs,
     * medidas y propietarios no cambian.
     */
    private fun cornerEndpointMiters(
        walls: List<WallElement>
    ): Map<GeometryId, WallEndpointMiters> {
        if (walls.size < 2) return emptyMap()
        val incidentByVertex = LinkedHashMap<GeometryId, MutableList<WallElement>>()
        for (wall in walls) {
            incidentByVertex.getOrPut(wall.startVertexId) { ArrayList() }.add(wall)
            incidentByVertex.getOrPut(wall.endVertexId) { ArrayList() }.add(wall)
        }
        val candidates = ArrayList<CornerMiterCandidate>()
        for ((vertexId, incident) in incidentByVertex) {
            if (incident.size != 2) continue
            val first = incident[0]
            val second = incident[1]
            if (first.id == second.id) continue
            val firstEndpoint = endpointAt(first, vertexId) ?: continue
            val secondEndpoint = endpointAt(second, vertexId) ?: continue
            if (firstEndpoint.position.distanceTo(secondEndpoint.position) >
                GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            ) {
                continue
            }
            val vertex = firstEndpoint.position
            var a = firstEndpoint
            var b = secondEndpoint
            var denominator = cross(a.outgoing, b.outgoing)
            if (!denominator.isFinite() ||
                abs(denominator) <= GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                continue
            }
            if (denominator < 0.0) {
                val swap = a
                a = b
                b = swap
                denominator = -denominator
            }
            val halfA = a.wall.thicknessMm / 2.0
            val halfB = b.wall.thicknessMm / 2.0
            // Cara exterior de la primera pared: derecha; de la segunda: izquierda.
            val outerNormalA = Point2D(a.outgoing.y, -a.outgoing.x)
            val outerNormalB = Point2D(-b.outgoing.y, b.outgoing.x)
            val offsetA = Point2D(
                outerNormalA.x * halfA,
                outerNormalA.y * halfA
            )
            val offsetB = Point2D(
                outerNormalB.x * halfB,
                outerNormalB.y * halfB
            )
            val delta = Point2D(
                offsetB.x - offsetA.x,
                offsetB.y - offsetA.y
            )
            val tA = cross(delta, b.outgoing) / denominator
            val tB = cross(delta, a.outgoing) / denominator
            if (!tA.isFinite() || !tB.isFinite()) continue
            val extentA = abs(tA)
            val extentB = abs(tB)
            if (extentA >= a.lengthMm - GeometryTolerances.GEOMETRIC_EPSILON) continue
            if (extentB >= b.lengthMm - GeometryTolerances.GEOMETRIC_EPSILON) continue
            val p = Point2D(
                vertex.x + offsetA.x + a.outgoing.x * tA,
                vertex.y + offsetA.y + a.outgoing.y * tA
            )
            val q = Point2D(
                2.0 * vertex.x - p.x,
                2.0 * vertex.y - p.y
            )
            candidates.add(
                CornerMiterCandidate(
                    vertexId = vertexId,
                    first = a,
                    firstMiter = endpointMiterFor(a.wall, outerNormalA, p, q),
                    firstExtentMm = extentA,
                    second = b,
                    secondMiter = endpointMiterFor(b.wall, outerNormalB, p, q),
                    secondExtentMm = extentB
                )
            )
        }

        // Una pared con inglete en ambos extremos requiere que los cortes no
        // se crucen: |t_start| + |t_end| < longitud. Si se solapan, se
        // descartan las esquinas afectadas y se conserva la unión directa.
        val active = BooleanArray(candidates.size) { true }
        var changed = true
        while (changed) {
            changed = false
            for (wall in walls) {
                val activeForWall = candidates.indices.filter { index ->
                    active[index] && candidates[index].extentFor(wall.id) != null
                }
                if (activeForWall.size < 2) continue
                val totalExtent = activeForWall.sumOf { index ->
                    candidates[index].extentFor(wall.id) ?: 0.0
                }
                if (totalExtent > wall.lengthMm + GeometryTolerances.GEOMETRIC_EPSILON) {
                    for (index in activeForWall) active[index] = false
                    changed = true
                }
            }
        }

        val startMiters = HashMap<GeometryId, WallEndpointMiter>()
        val endMiters = HashMap<GeometryId, WallEndpointMiter>()
        for (index in candidates.indices) {
            if (!active[index]) continue
            val candidate = candidates[index]
            setEndpointMiter(
                wall = candidate.first.wall,
                vertexId = candidate.vertexId,
                miter = candidate.firstMiter,
                startMiters = startMiters,
                endMiters = endMiters
            )
            setEndpointMiter(
                wall = candidate.second.wall,
                vertexId = candidate.vertexId,
                miter = candidate.secondMiter,
                startMiters = startMiters,
                endMiters = endMiters
            )
        }
        val result = LinkedHashMap<GeometryId, WallEndpointMiters>()
        for (wall in walls) {
            val start = startMiters[wall.id]
            val end = endMiters[wall.id]
            if (start != null || end != null) {
                result[wall.id] = WallEndpointMiters(start = start, end = end)
            }
        }
        return result
    }

    /**
     * Datos derivados de los vértices con tres o más paredes visibles.
     */
    private data class MultiWallJoinData(
        val miters: Map<GeometryId, WallEndpointMiters>,
        val coreProfiles: Map<GeometryId, List<List<Point2D>>>
    )

    /**
     * Ingletes generales por sector angular para vértices con tres o más
     * paredes visibles.
     *
     * En cada vértice se ordenan las direcciones salientes de las paredes y,
     * para cada sector entre paredes adyacentes, se intersecan la cara
     * izquierda de la pared inicial con la cara derecha de la pared final.
     * Cada pared recibe en sus caras los puntos de los sectores que la
     * flanquean. Los polígonos centrales entre esos puntos completan el
     * núcleo del vértice sin depender de configuración, ángulo o espesor.
     * Si algún sector es degenerado (paralelo no coincidente, intersección
     * fuera de la longitud de alguna pared, etc.) el vértice conserva la
     * unión directa de perfiles.
     */
    private fun multiWallVertexMiters(walls: List<WallElement>): MultiWallJoinData {
        val incidentByVertex = LinkedHashMap<GeometryId, MutableList<WallElement>>()
        for (wall in walls) {
            incidentByVertex.getOrPut(wall.startVertexId) { ArrayList() }.add(wall)
            incidentByVertex.getOrPut(wall.endVertexId) { ArrayList() }.add(wall)
        }
        data class Candidate(
            val vertexId: GeometryId,
            val result: MultiWallVertexResult
        )
        val candidates = ArrayList<Candidate>()
        for ((vertexId, incident) in incidentByVertex) {
            if (incident.size < 3) continue
            val result = multiWallVertexResult(vertexId, incident) ?: continue
            candidates.add(Candidate(vertexId, result))
        }
        // Una pared con ingletes en ambos extremos exige que la suma de
        // extensiones no supere su longitud; si se solapan, se descartan los
        // vértices afectados y se conserva la unión directa.
        val active = BooleanArray(candidates.size) { true }
        var changed = true
        while (changed) {
            changed = false
            for (wall in walls) {
                val indices = candidates.indices.filter { index ->
                    active[index] && wall.id in candidates[index].result.extentsByWall
                }
                if (indices.size < 2) continue
                val totalExtent = indices.sumOf { index ->
                    candidates[index].result.extentsByWall.getValue(wall.id)
                }
                if (totalExtent > wall.lengthMm + GeometryTolerances.GEOMETRIC_EPSILON) {
                    for (index in indices) active[index] = false
                    changed = true
                }
            }
        }
        val startMiters = HashMap<GeometryId, WallEndpointMiter>()
        val endMiters = HashMap<GeometryId, WallEndpointMiter>()
        val coreProfiles = LinkedHashMap<GeometryId, MutableList<List<Point2D>>>()
        for (index in candidates.indices) {
            if (!active[index]) continue
            val candidate = candidates[index]
            val result = candidate.result
            val incident = walls.filter {
                it.startVertexId == candidate.vertexId || it.endVertexId == candidate.vertexId
            }
            for ((wallId, miter) in result.miters) {
                val wall = incident.first { it.id == wallId }
                setEndpointMiter(
                    wall = wall,
                    vertexId = candidate.vertexId,
                    miter = miter,
                    startMiters = startMiters,
                    endMiters = endMiters
                )
            }
            coreProfiles.getOrPut(result.coreOwnerWallId) { ArrayList() }
                .add(result.coreProfile)
        }
        val miters = LinkedHashMap<GeometryId, WallEndpointMiters>()
        for (wall in walls) {
            val start = startMiters[wall.id]
            val end = endMiters[wall.id]
            if (start != null || end != null) {
                miters[wall.id] = WallEndpointMiters(start = start, end = end)
            }
        }
        return MultiWallJoinData(miters, coreProfiles)
    }

    private data class MultiWallVertexResult(
        val miters: Map<GeometryId, WallEndpointMiter>,
        val coreProfile: List<Point2D>,
        val coreOwnerWallId: GeometryId,
        val extentsByWall: Map<GeometryId, Double>
    )

    private fun multiWallVertexResult(
        vertexId: GeometryId,
        incident: List<WallElement>
    ): MultiWallVertexResult? {
        val endpoints = ArrayList<CornerEndpoint>(incident.size)
        for (wall in incident) {
            val endpoint = endpointAt(wall, vertexId) ?: return null
            endpoints.add(endpoint)
        }
        if (endpoints.map { it.wall.id }.toSet().size != endpoints.size) return null
        val vertex = endpoints[0].position
        if (endpoints.any {
                it.position.distanceTo(vertex) >
                    GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
            }
        ) {
            return null
        }
        val sorted = endpoints.sortedWith(
            compareBy<CornerEndpoint>(
                {
                    val angle = atan2(it.outgoing.y, it.outgoing.x)
                    if (angle < 0.0) angle + 2.0 * PI else angle
                },
                { it.wall.id.value }
            )
        )
        val n = sorted.size
        val sectors = ArrayList<Point2D>(n)
        for (index in 0 until n) {
            val a = sorted[index]
            val b = sorted[(index + 1) % n]
            val halfA = a.wall.thicknessMm / 2.0
            val halfB = b.wall.thicknessMm / 2.0
            val leftA = Point2D(-a.outgoing.y, a.outgoing.x)
            val rightB = Point2D(b.outgoing.y, -b.outgoing.x)
            val offsetA = Point2D(
                vertex.x + leftA.x * halfA,
                vertex.y + leftA.y * halfA
            )
            val offsetB = Point2D(
                vertex.x + rightB.x * halfB,
                vertex.y + rightB.y * halfB
            )
            val denominator = cross(a.outgoing, b.outgoing)
            if (!denominator.isFinite() ||
                abs(denominator) <= GeometryTolerances.GEOMETRIC_EPSILON
            ) {
                // Continuación colineal (T) o caras paralelas: se conserva la
                // unión directa de perfiles ya validada para el vértice.
                return null
            }
            val delta = Point2D(offsetB.x - offsetA.x, offsetB.y - offsetA.y)
            val tA = cross(delta, b.outgoing) / denominator
            val tB = cross(delta, a.outgoing) / denominator
            if (!tA.isFinite() || !tB.isFinite()) return null
            if (abs(tA) >= a.lengthMm - GeometryTolerances.GEOMETRIC_EPSILON) return null
            if (abs(tB) >= b.lengthMm - GeometryTolerances.GEOMETRIC_EPSILON) return null
            val point = Point2D(
                offsetA.x + a.outgoing.x * tA,
                offsetA.y + a.outgoing.y * tA
            )
            if (!point.x.isFinite() || !point.y.isFinite()) return null
            sectors.add(point)
        }
        val core = normalizeRing(sectors, wantCounterClockwise = true) ?: return null
        if (!PlanGeometry.isSimplePolygon(core)) return null

        val wallMiters = LinkedHashMap<GeometryId, WallEndpointMiter>()
        val wallExtents = LinkedHashMap<GeometryId, Double>()
        for (index in sorted.indices) {
            val endpoint = sorted[index]
            val after = sectors[index]
            val before = sectors[(index - 1 + n) % n]
            val miter = if (endpoint.wall.startVertexId == vertexId) {
                WallEndpointMiter(leftCorner = after, rightCorner = before)
            } else {
                WallEndpointMiter(leftCorner = before, rightCorner = after)
            }
            wallMiters[endpoint.wall.id] = miter
            val afterProjection =
                (after.x - vertex.x) * endpoint.outgoing.x +
                    (after.y - vertex.y) * endpoint.outgoing.y
            val beforeProjection =
                (before.x - vertex.x) * endpoint.outgoing.x +
                    (before.y - vertex.y) * endpoint.outgoing.y
            val extent = maxOf(abs(afterProjection), abs(beforeProjection))
            if (!extent.isFinite()) return null
            wallExtents[endpoint.wall.id] = extent
        }
        val owner = incident.sortedWith(
            compareBy<WallElement>(
                { -it.thicknessMm },
                { -it.lengthMm },
                { it.id.value }
            )
        ).first().id
        return MultiWallVertexResult(wallMiters, core, owner, wallExtents)
    }

    private fun mergeEndpointMiters(
        first: Map<GeometryId, WallEndpointMiters>,
        second: Map<GeometryId, WallEndpointMiters>
    ): Map<GeometryId, WallEndpointMiters> {
        val ids = LinkedHashSet<GeometryId>()
        ids.addAll(first.keys)
        ids.addAll(second.keys)
        val merged = LinkedHashMap<GeometryId, WallEndpointMiters>()
        for (id in ids) {
            val a = first[id]
            val b = second[id]
            val start = a?.start ?: b?.start
            val end = a?.end ?: b?.end
            if (start != null || end != null) {
                merged[id] = WallEndpointMiters(start = start, end = end)
            }
        }
        return merged
    }

    private fun endpointAt(
        wall: WallElement,
        vertexId: GeometryId
    ): CornerEndpoint? {
        val direction = PlanGeometry.direction(wall)
        return when (vertexId) {
            wall.startVertexId -> CornerEndpoint(
                wall = wall,
                position = wall.axis.start,
                outgoing = direction,
                lengthMm = wall.lengthMm
            )
            wall.endVertexId -> CornerEndpoint(
                wall = wall,
                position = wall.axis.end,
                outgoing = Point2D(-direction.x, -direction.y),
                lengthMm = wall.lengthMm
            )
            else -> null
        }
    }

    private fun endpointMiterFor(
        wall: WallElement,
        outerNormal: Point2D,
        p: Point2D,
        q: Point2D
    ): WallEndpointMiter {
        val leftNormal = PlanGeometry.leftNormal(wall)
        val exteriorIsLeft = outerNormal.x * leftNormal.x +
            outerNormal.y * leftNormal.y >= 0.0
        return if (exteriorIsLeft) {
            WallEndpointMiter(leftCorner = p, rightCorner = q)
        } else {
            WallEndpointMiter(leftCorner = q, rightCorner = p)
        }
    }

    private fun setEndpointMiter(
        wall: WallElement,
        vertexId: GeometryId,
        miter: WallEndpointMiter,
        startMiters: MutableMap<GeometryId, WallEndpointMiter>,
        endMiters: MutableMap<GeometryId, WallEndpointMiter>
    ) {
        if (wall.startVertexId == vertexId) {
            startMiters[wall.id] = miter
        }
        if (wall.endVertexId == vertexId) {
            endMiters[wall.id] = miter
        }
    }

    private fun cross(a: Point2D, b: Point2D): Double =
        a.x * b.y - a.y * b.x

    private fun rawWallProfile(
        wall: WallElement,
        endpointMiters: WallEndpointMiters? = null
    ): List<Point2D> {
        val direction = PlanGeometry.direction(wall)
        val normal = Point2D(-direction.y, direction.x)
        val half = wall.thicknessMm / 2.0
        val startLeft = endpointMiters?.start?.leftCorner ?: Point2D(
            wall.axis.start.x + normal.x * half,
            wall.axis.start.y + normal.y * half
        )
        val startRight = endpointMiters?.start?.rightCorner ?: Point2D(
            wall.axis.start.x - normal.x * half,
            wall.axis.start.y - normal.y * half
        )
        val endLeft = endpointMiters?.end?.leftCorner ?: Point2D(
            wall.axis.end.x + normal.x * half,
            wall.axis.end.y + normal.y * half
        )
        val endRight = endpointMiters?.end?.rightCorner ?: Point2D(
            wall.axis.end.x - normal.x * half,
            wall.axis.end.y - normal.y * half
        )
        val corners = listOf(startLeft, endLeft, endRight, startRight)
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
