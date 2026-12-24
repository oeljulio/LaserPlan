package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.bim.BimLevelId
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.bim.Bim3ProvenancePredicates
import com.personal.laserplan.geometry.bim.Bim3PlanarFaces
import com.personal.laserplan.geometry.bim.Bim3PlanarGroup
import org.locationtech.jts.algorithm.RobustLineIntersector
import org.locationtech.jts.algorithm.distance.DiscreteHausdorffDistance
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.TopologyException
import org.locationtech.jts.operation.overlayng.OverlayNG
import org.locationtech.jts.operation.overlayng.OverlayNGRobust
import org.locationtech.jts.operation.valid.IsValidOp
import java.util.Collections
import kotlin.math.abs

/** Perfil 2D de muro que entra en el adaptador; no contiene ni expone tipos JTS. */
internal data class BimJtsWallProfile(
    val wallId: BimWallId,
    val outline: List<BimPoint2>,
    val cutouts: List<List<BimPoint2>> = emptyList(),
    /** Solicita atribución semántica estricta para el kernel BIM-3; proyecciones 2D no la consumen. */
    val trackProvenance: Boolean = false,
    /** Identidades de nodos del eje; coordenadas coincidentes no sustituyen esta relación. */
    val sourceNodeIds: List<String> = emptyList(),
    /**
     * Identidad semántica de cada recorte (ID del hueco), alineada con [cutouts].
     * La posición en la lista cambia entre bandas Z y no puede servir de identidad.
     */
    val cutoutKeys: List<String> = emptyList(),
    /** Arreglo exacto común del grupo; si existe, la partición no usa overlay JTS. */
    val planarGroup: Bim3PlanarGroup? = null
) {
    init {
        require(!trackProvenance || (cutoutKeys.size == cutouts.size &&
            cutoutKeys.distinct().size == cutoutKeys.size)) {
            "Cada recorte con procedencia necesita una identidad propia."
        }
    }
}

/** Eje topológico de muro y su intervalo vertical para validar encuentros. */
internal data class BimJtsWallAxis(
    val wallId: BimWallId,
    val levelId: BimLevelId,
    val startNodeId: BimNodeId,
    val endNodeId: BimNodeId,
    val start: BimPoint2,
    val end: BimPoint2,
    val zBaseMm: Double,
    val zTopMm: Double
)

/** Par de muros que se intersectan sin compartir el nodo topológico del encuentro. */
internal data class BimUnsharedWallIntersection(val firstWallId: BimWallId, val secondWallId: BimWallId)

/** Región 2D derivada con la atribución completa de muros contribuyentes. */
internal data class BimJtsRegion(
    val outerRing: List<BimPoint2>,
    val holes: List<List<BimPoint2>>,
    val contributingWallIds: List<BimWallId>,
    val areaMm2: Double,
    /** Procedencia de cada segmento del contorno, en el mismo orden del anillo. */
    val outerSegmentFeatureKeys: List<List<String>> = emptyList(),
    /** Procedencia por segmento de cada anillo interior. */
    val holeSegmentFeatureKeys: List<List<List<String>>> = emptyList(),
    /** Nodos BIM fuente que autorizan compartir una frontera entre features coincidentes. */
    val featureSourceNodeIds: Map<String, List<String>> = emptyMap(),
    /** Caras del arreglo exacto que forman la región, cuando procede de él. */
    val planarFaces: Bim3PlanarFaces? = null
)

/** Fallo acotado de una operación geométrica JTS; no representa errores de programación o entrada. */
internal class Bim3OverlayFailure(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/** Operaciones planas que consume el kernel; permite probar fallos deterministas sin estado global. */
internal interface Bim3PlanarOverlayOperations {
    fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion>
    /** Las dos celdas, de cualquier grupo o banda, comparten área XY positiva. */
    fun hasPositiveAreaOverlap(first: Bim3PlanarFaces, second: Bim3PlanarFaces): Boolean
    /** Las fronteras de dos celdas disjuntas de un mismo grupo comparten longitud positiva. */
    fun hasPositiveLengthBoundaryIntersection(first: Bim3PlanarFaces, second: Bim3PlanarFaces): Boolean
    fun hasPositiveAreaIntersection(first: List<BimPoint2>, second: BimJtsWallProfile): Boolean
    fun unionRegions(regions: List<BimJtsRegion>): List<BimJtsRegion>
    fun differenceRegions(first: List<BimJtsRegion>, second: List<BimJtsRegion>): List<BimJtsRegion>
    fun symmetricDifferenceRegions(first: List<BimJtsRegion>, second: List<BimJtsRegion>): List<BimJtsRegion>
    fun nodeRing(ring: List<BimPoint2>, splitPoints: List<BimPoint2>): List<BimPoint2>
}

/**
 * Frontera exclusiva de JTS para la proyección BIM 2D.
 *
 * Usa OverlayNGRobust sin rejilla fija global. JTS puede recurrir internamente
 * a estrategias de snapping de robustez; todos los resultados se validan y
 * cualquier fallo se propaga al núcleo como fallo de derivación.
 */
internal object BimPlanarOverlayAdapter : Bim3PlanarOverlayOperations {
    private val factory = GeometryFactory()

    private data class Cell(val geometry: Geometry, val owners: Set<BimWallId>)

    /** Particiona perfiles por conjunto exacto de propietarios, sin doble área. */
    override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> {
        val ordered = profiles.sortedBy { it.wallId.value }
        if (ordered.map { it.wallId }.distinct().size != ordered.size) {
            throw IllegalArgumentException("La proyección contiene wallId duplicados.")
        }
        ordered.firstOrNull()?.planarGroup?.let { return partitionExact(it, ordered) }
        val geometries = ordered.map { it.wallId to profileGeometry(it) }
        var cells = emptyList<Cell>()

        for ((wallId, profile) in geometries) {
            var remaining: Geometry = profile
            val next = ArrayList<Cell>()
            for (cell in cells) {
                val intersection = overlay(cell.geometry, profile, OverlayNG.INTERSECTION)
                val difference = overlay(cell.geometry, profile, OverlayNG.DIFFERENCE)
                if (!intersection.isEmpty && intersection.area > 0.0) {
                    validateOverlayResult(intersection)
                    next += Cell(intersection, cell.owners + wallId)
                }
                if (!difference.isEmpty && difference.area > 0.0) {
                    validateOverlayResult(difference)
                    next += Cell(difference, cell.owners)
                }
                remaining = overlay(remaining, cell.geometry, OverlayNG.DIFFERENCE)
            }
            if (!remaining.isEmpty && remaining.area > 0.0) {
                validateOverlayResult(remaining)
                next += Cell(remaining, setOf(wallId))
            }
            cells = next
        }

        val expectedUnion = if (geometries.isEmpty()) factory.createPolygon()
            else robustUnion(geometries.map { it.second })
        val actualUnion = if (cells.isEmpty()) factory.createPolygon()
            else robustUnion(cells.map { it.geometry })
        validateOverlayResult(expectedUnion)
        validateOverlayResult(actualUnion)
        if (!expectedUnion.equalsTopo(actualUnion)) {
            val symmetricDifference = overlay(
                expectedUnion, actualUnion, OverlayNG.SYMDIFFERENCE
            )
            validateOverlayResult(symmetricDifference)
            val maxAbsCoordinate = maxOf(
                1.0,
                geometries.maxOfOrNull { (_, geometry) ->
                    geometry.coordinates.maxOfOrNull { coordinate ->
                        maxOf(abs(coordinate.x), abs(coordinate.y))
                    } ?: 0.0
                } ?: 0.0
            )
            // Cota de comparación numérica derivada de ULP, no tolerancia geométrica
            // ni rejilla de snapping. Permanece varios órdenes bajo el rasgo mínimo de 1 mm.
            val floatingBoundMm = Math.ulp(maxAbsCoordinate) * 16.0
            val perimeter = expectedUnion.length + actualUnion.length
            val areaBoundMm2 = floatingBoundMm * maxOf(1.0, perimeter) * 2.0
            val hausdorffDistanceMm = DiscreteHausdorffDistance.distance(expectedUnion, actualUnion, 0.25)
            if (!hausdorffDistanceMm.isFinite() || hausdorffDistanceMm > floatingBoundMm ||
                symmetricDifference.area > areaBoundMm2
            ) {
                throw IllegalStateException(
                    "La partición física no conserva la unión de perfiles: " +
                        "área esperada=" + expectedUnion.area +
                        ", área obtenida=" + actualUnion.area +
                        ", diferencia simétrica=" + symmetricDifference.area +
                        ", Hausdorff=" + hausdorffDistanceMm +
                        ", cota ULP=" + floatingBoundMm + "."
                )
            }
        }

        data class OrderedRegion(val canonicalKey: String, val region: BimJtsRegion)
        val result = cells.flatMap { cell ->
            polygons(cell.geometry).map { polygon ->
                val normalized = polygon.copy() as Polygon
                normalized.normalize()
                val outer = ring(normalized.exteriorRing.coordinates)
                val holes = (0 until normalized.numInteriorRing).map { index ->
                    ring(normalized.getInteriorRingN(index).coordinates)
                }
                val sourceSegments = if (ordered.all { it.trackProvenance }) {
                    profileSourceSegments(ordered)
                } else {
                    emptyList()
                }
                val region = BimJtsRegion(
                    outerRing = immutableList(outer),
                    holes = immutableList(holes.map(::immutableList)),
                    contributingWallIds = immutableList(cell.owners.sortedBy { it.value }),
                    areaMm2 = normalized.area,
                    outerSegmentFeatureKeys = if (sourceSegments.isEmpty()) emptyList()
                        else segmentFeatureKeys(outer, sourceSegments),
                    holeSegmentFeatureKeys = if (sourceSegments.isEmpty()) emptyList()
                        else holes.map { segmentFeatureKeys(it, sourceSegments) },
                    featureSourceNodeIds = sourceSegments.associate { it.featureKey to it.sourceNodeIds }
                )
                OrderedRegion(normalized.toText(), region)
            }
        }
        return immutableList(result.sortedBy { it.canonicalKey }.map { it.region })
    }

    /**
     * Partición sobre el arreglo exacto del grupo: una celda por componente con
     * el mismo conjunto de propietarios. Las intersecciones y la procedencia de
     * cada arista vienen del arreglo; no se atribuyen por geometría.
     */
    private fun partitionExact(
        group: Bim3PlanarGroup,
        profiles: List<BimJtsWallProfile>
    ): List<BimJtsRegion> = try {
        require(profiles.all { it.planarGroup === group && group.contains(it.wallId) }) {
            "Perfiles de grupos distintos en una misma partición."
        }
        val arrangement = group.arrangement
        val active = profiles.associate { it.wallId to it.cutoutKeys }
        val owned = group.owners(active)
        val cells = owned.entries.groupBy({ entry -> entry.value.map { it.value }.sorted() }, { it.key })
            .entries.sortedBy { it.key.joinToString("\u0000") }
            .flatMap { (_, faces) ->
                arrangement.polygons(faces.toSet()).map { owned.getValue(faces.first()) to it }
            }
        group.requireCoverage(
            cells.map { (owners, polygon) -> owners to polygon.holes + listOf(polygon.outer) }, active
        )
        cells.map { (owners, polygon) ->
            fun points(loop: List<Int>) = loop.map { arrangement.points[it] }
            fun keys(loop: List<Int>) = loop.indices.map { index ->
                val features = arrangement.edgeFeatures(loop[index], loop[(index + 1) % loop.size])
                    .filter { group.isActive(it, active.keys) }
                if (features.isEmpty() || !group.explicitlyConnected(features)) {
                    val from = arrangement.points[loop[index]]
                    throw Bim3OverlayFailure(
                        "Una arista tiene procedencia ausente o ambigua en " +
                            "(${from.xMm},${from.yMm}): features=$features."
                    )
                }
                immutableList(features)
            }
            val outer = points(polygon.outer)
            val holes = polygon.holes.map(::points)
            val outerKeys = keys(polygon.outer)
            val holeKeys = polygon.holes.map(::keys)
            BimJtsRegion(
                outerRing = immutableList(outer),
                holes = immutableList(holes.map(::immutableList)),
                contributingWallIds = immutableList(owners.sortedBy { it.value }),
                areaMm2 = arrangement.areaMm2(listOf(polygon.outer) + polygon.holes),
                outerSegmentFeatureKeys = outerKeys,
                holeSegmentFeatureKeys = holeKeys,
                featureSourceNodeIds = (outerKeys + holeKeys.flatten()).flatten().distinct()
                    .associateWith { group.nodeIds(it) },
                planarFaces = Bim3PlanarFaces(group, polygon.faces)
            )
        }
    } catch (failure: IllegalArgumentException) {
        throw Bim3OverlayFailure("No se pudo construir el arreglo planar exacto: ${failure.message}", failure)
    } catch (failure: IllegalStateException) {
        throw Bim3OverlayFailure("No se pudo construir el arreglo planar exacto: ${failure.message}", failure)
    }

    /**
     * Detecta cruces de ejes con solape vertical que no estén representados
     * por un nodo compartido en ambos segmentos. Los muros no conectados por
     * un mismo ID no se enlazan por mera proximidad o coincidencia XY.
     */
    fun findUnsharedIntersections(axes: List<BimJtsWallAxis>): List<BimUnsharedWallIntersection> {
        val orderedAxes = axes.sortedBy { it.wallId.value }
        val result = LinkedHashMap<Pair<String, String>, BimUnsharedWallIntersection>()
        for (i in orderedAxes.indices) {
            val first = orderedAxes[i]
            for (j in i + 1 until orderedAxes.size) {
                val second = orderedAxes[j]
                if (first.levelId != second.levelId) continue
                if (first.zBaseMm >= second.zTopMm || second.zBaseMm >= first.zTopMm) continue
                val intersector = RobustLineIntersector()
                intersector.computeIntersection(
                    Coordinate(first.start.xMm, first.start.yMm),
                    Coordinate(first.end.xMm, first.end.yMm),
                    Coordinate(second.start.xMm, second.start.yMm),
                    Coordinate(second.end.xMm, second.end.yMm)
                )
                if (!intersector.hasIntersection()) continue
                var shared = true
                for (index in 0 until intersector.intersectionNum) {
                    val point = intersector.getIntersection(index)
                    val firstNode = endpointAt(first, point)
                    val secondNode = endpointAt(second, point)
                    if (firstNode == null || secondNode == null || firstNode != secondNode) {
                        shared = false
                        break
                    }
                }
                if (!shared) {
                    val ids = listOf(first.wallId.value, second.wallId.value).sorted()
                    result[ids[0] to ids[1]] = BimUnsharedWallIntersection(
                        if (first.wallId.value <= second.wallId.value) first.wallId else second.wallId,
                        if (first.wallId.value <= second.wallId.value) second.wallId else first.wallId
                    )
                }
            }
        }
        return immutableList(result.values)
    }

    /** Devuelve el ID del nodo extremo que coincide con la intersección. */
    private fun endpointAt(axis: BimJtsWallAxis, point: Coordinate): BimNodeId? =
        when {
            axis.start.xMm == point.x && axis.start.yMm == point.y -> axis.startNodeId
            axis.end.xMm == point.x && axis.end.yMm == point.y -> axis.endNodeId
            else -> null
        }

    /** Valida un anillo simple de espacio y devuelve su área derivada en mm². */
    fun validateSimplePolygon(points: List<BimPoint2>): Double {
        val polygon = polygon(points)
        validatePolygonal(polygon)
        if (polygon.area <= 0.0) throw IllegalArgumentException("El contorno del espacio tiene área nula.")
        return polygon.area
    }

    override fun hasPositiveAreaOverlap(first: Bim3PlanarFaces, second: Bim3PlanarFaces): Boolean {
        // En un mismo arreglo las caras no se solapan: basta con compartir alguna.
        if (first.group === second.group) return first.faces.any { it in second.faces }
        return first.group.overlaps(first.faces, second.group, second.faces)
    }

    override fun hasPositiveLengthBoundaryIntersection(
        first: Bim3PlanarFaces, second: Bim3PlanarFaces
    ): Boolean {
        require(first.group === second.group) { "La adyacencia exige un arreglo común." }
        return first.group.arrangement.shareEdge(first.faces, second.faces)
    }

    /** Comprueba área positiva contra el perfil efectivo del muro, incluidos sus propios huecos. */
    override fun hasPositiveAreaIntersection(first: List<BimPoint2>, second: BimJtsWallProfile): Boolean {
        val intersection = overlay(polygon(first), profileGeometry(second), OverlayNG.INTERSECTION)
        validateOverlayResult(intersection)
        return intersection.area > 0.0
    }

    /** Unión XY de regiones ya particionadas; conserva los anillos interiores. */
    override fun unionRegions(regions: List<BimJtsRegion>): List<BimJtsRegion> {
        if (regions.isEmpty()) return emptyList()
        val geometries = regions.map(::regionGeometry)
        val union = robustUnion(geometries)
        validateOverlayResult(union)
        return toRegions(union, regions.flatMap { it.contributingWallIds }.distinct(), regionSourceSegments(regions))
    }

    /** Diferencia regularizada A\\B entre dos conjuntos de regiones XY. */
    override fun differenceRegions(
        first: List<BimJtsRegion>,
        second: List<BimJtsRegion>
    ): List<BimJtsRegion> {
        if (first.isEmpty()) return emptyList()
        if (second.isEmpty()) return unionRegions(first)
        val result = overlay(unionGeometry(first), unionGeometry(second), OverlayNG.DIFFERENCE)
        validateOverlayResult(result)
        return toRegions(result, first.flatMap { it.contributingWallIds }.distinct(), regionSourceSegments(first + second))
    }

    /** Diferencia simétrica XY, usada para superficies expuestas entre bandas. */
    override fun symmetricDifferenceRegions(
        first: List<BimJtsRegion>,
        second: List<BimJtsRegion>
    ): List<BimJtsRegion> {
        if (first.isEmpty()) return unionRegions(second)
        if (second.isEmpty()) return unionRegions(first)
        val result = overlay(unionGeometry(first), unionGeometry(second), OverlayNG.SYMDIFFERENCE)
        validateOverlayResult(result)
        return toRegions(result, (first + second).flatMap { it.contributingWallIds }.distinct(), regionSourceSegments(first + second))
    }

    /** Inserta vértices de interfaz que pertenecen a cada segmento del anillo según la procedencia ULP. */
    override fun nodeRing(ring: List<BimPoint2>, splitPoints: List<BimPoint2>): List<BimPoint2> {
        if (ring.size < 3 || splitPoints.isEmpty()) return ring.toList()
        val candidates = splitPoints.distinct()
        val result = ArrayList<BimPoint2>()
        for (index in ring.indices) {
            val start = ring[index]
            val end = ring[(index + 1) % ring.size]
            result += start
            val dx = end.xMm - start.xMm
            val dy = end.yMm - start.yMm
            val denominator = dx * dx + dy * dy
            if (denominator == 0.0) continue
            val onSegment = ArrayList<Pair<Double, BimPoint2>>()
            for (candidate in candidates) {
                if (candidate == start || candidate == end) continue
                if (Bim3ProvenancePredicates.pointOnSourceSegment(
                        candidate.xMm, candidate.yMm,
                        start.xMm, start.yMm, end.xMm, end.yMm
                    )
                ) {
                    val t = ((candidate.xMm - start.xMm) * dx +
                        (candidate.yMm - start.yMm) * dy) / denominator
                    if (t > 0.0 && t < 1.0) onSegment += t to candidate
                }
            }
            result += onSegment.sortedBy { it.first }.map { it.second }
        }
        return result.distinctConsecutive()
    }

    private data class SourceSegment(
        val start: BimPoint2,
        val end: BimPoint2,
        val featureKey: String,
        val sourceNodeIds: List<String>
    )

    private fun profileSourceSegments(profiles: List<BimJtsWallProfile>): List<SourceSegment> =
        profiles.flatMap { profile ->
            fun segments(points: List<BimPoint2>, ringKey: String) =
                points.indices.map { index ->
                    SourceSegment(
                        points[index], points[(index + 1) % points.size],
                        "${profile.wallId.value.length}:${profile.wallId.value}:$ringKey:$index",
                        profile.sourceNodeIds.distinct().sorted()
                    )
                }
            segments(profile.outline, "outline") +
                profile.cutouts.flatMapIndexed { index, ring ->
                    val key = profile.cutoutKeys[index]
                    segments(ring, "cutout:${key.length}:$key")
                }
        }

    private fun regionSourceSegments(regions: List<BimJtsRegion>): List<SourceSegment> =
        regions.flatMap { region ->
            fun segments(points: List<BimPoint2>, keys: List<List<String>>) : List<SourceSegment> {
                require(keys.size == points.size && keys.all { it.isNotEmpty() }) {
                    "Una región sin procedencia de segmentos no puede alimentar otra operación topológica."
                }
                return points.indices.flatMap { index ->
                    val start = points[index]
                    val end = points[(index + 1) % points.size]
                    keys[index].map { key ->
                        SourceSegment(start, end, key, region.featureSourceNodeIds[key].orEmpty())
                    }
                }
            }
            segments(region.outerRing, region.outerSegmentFeatureKeys) +
                region.holes.flatMapIndexed { index, ring ->
                    segments(ring, region.holeSegmentFeatureKeys.getOrNull(index).orEmpty())
                }
        }

    /** Atribuye puntos del overlay usando solo su cota de redondeo ULP, sin soldar topologia. */
    private fun liesOnSegment(point: BimPoint2, segment: SourceSegment): Boolean =
        Bim3ProvenancePredicates.pointOnSourceSegment(
            point.xMm, point.yMm,
            segment.start.xMm, segment.start.yMm,
            segment.end.xMm, segment.end.yMm
        )

    /** Atribuye cada segmento de salida a features fuente; nunca inventa identidad por coordenadas. */
    private fun segmentFeatureKeys(
        ring: List<BimPoint2>,
        sourceSegments: List<SourceSegment>
    ): List<List<String>> = ring.indices.map { index ->
        val start = ring[index]
        val end = ring[(index + 1) % ring.size]
        val matchingSegments = sourceSegments.filter { source ->
            liesOnSegment(start, source) && liesOnSegment(end, source)
        }.distinctBy { it.featureKey }
        val matches = matchingSegments.map { it.featureKey }.distinct().sorted()
        val explicitlyConnected = matchingSegments.map { it.sourceNodeIds.toSet() }
            .reduceOrNull { common, nodes -> common intersect nodes }.orEmpty().isNotEmpty()
        if (matches.isEmpty() || (matches.size > 1 && !explicitlyConnected)) {
            throw Bim3OverlayFailure(
                "Un segmento del overlay tiene procedencia ausente o ambigua: " +
                    "inicio=(${start.xMm},${start.yMm}), fin=(${end.xMm},${end.yMm}), " +
                    "features=${matchingSegments.joinToString { "${it.featureKey} nodes=${it.sourceNodeIds}" }}."
            )
        }
        immutableList(matches)
    }

    private fun unionGeometry(regions: List<BimJtsRegion>): Geometry {
        if (regions.isEmpty()) return factory.createPolygon()
        val result = robustUnion(regions.map(::regionGeometry))
        validateOverlayResult(result)
        return result
    }

    private fun regionGeometry(region: BimJtsRegion): Geometry =
        polygon(region.outerRing, region.holes)

    private fun toRegions(
        geometry: Geometry,
        owners: List<BimWallId>,
        sourceSegments: List<SourceSegment>
    ): List<BimJtsRegion> =
        polygons(geometry).map { source ->
            val normalized = source.copy() as Polygon
            normalized.normalize()
            val outer = ring(normalized.exteriorRing.coordinates)
            val holes = (0 until normalized.numInteriorRing).map { index ->
                ring(normalized.getInteriorRingN(index).coordinates)
            }
            BimJtsRegion(
                outerRing = immutableList(outer),
                holes = immutableList(holes.map(::immutableList)),
                contributingWallIds = immutableList(owners.sortedBy { it.value }),
                areaMm2 = normalized.area,
                outerSegmentFeatureKeys = segmentFeatureKeys(outer, sourceSegments),
                holeSegmentFeatureKeys = holes.map { segmentFeatureKeys(it, sourceSegments) },
                featureSourceNodeIds = sourceSegments.associate { it.featureKey to it.sourceNodeIds }
            )
        }.sortedBy { it.outerRing.joinToString(";") { point -> "${point.xMm},${point.yMm}" } }

    private fun List<BimPoint2>.distinctConsecutive(): List<BimPoint2> {
        if (isEmpty()) return this
        val result = ArrayList<BimPoint2>()
        for (point in this) if (result.lastOrNull() != point) result += point
        if (result.size > 1 && result.first() == result.last()) result.removeAt(result.lastIndex)
        return result
    }

    /** Resta los recortes locales de un único anfitrión antes de particionar propietarios. */
    private fun profileGeometry(profile: BimJtsWallProfile): Geometry {
        var result: Geometry = polygon(profile.outline)
        for (cutout in profile.cutouts) {
            val cutter = polygon(cutout)
            result = overlay(result, cutter, OverlayNG.DIFFERENCE)
            validateOverlayResult(result)
        }
        return result
    }

    private fun polygon(points: List<BimPoint2>): Polygon = polygon(points, emptyList())

    private fun polygon(outer: List<BimPoint2>, holes: List<List<BimPoint2>>): Polygon {
        fun linearRing(points: List<BimPoint2>): org.locationtech.jts.geom.LinearRing {
            if (points.size < 3) throw IllegalArgumentException("Un anillo necesita al menos tres puntos.")
            val coordinates = points.map { Coordinate(it.xMm, it.yMm) }.toMutableList()
            coordinates += Coordinate(coordinates.first())
            return factory.createLinearRing(coordinates.toTypedArray())
        }
        val shell = linearRing(outer)
        val interiors = holes.map(::linearRing).toTypedArray()
        val result = factory.createPolygon(shell, interiors)
        validatePolygonal(result)
        return result
    }

    private fun overlay(left: Geometry, right: Geometry, operation: Int): Geometry =
        try {
            OverlayNGRobust.overlay(left, right, operation)
        } catch (failure: TopologyException) {
            throw Bim3OverlayFailure("JTS no pudo completar una operación de overlay.", failure)
        }

    private fun robustUnion(geometries: Collection<Geometry>): Geometry =
        try {
            OverlayNGRobust.union(geometries)
        } catch (failure: TopologyException) {
            throw Bim3OverlayFailure("JTS no pudo completar la unión de perfiles.", failure)
        }

    private fun validateOverlayResult(geometry: Geometry) {
        if (!geometry.isValid || !IsValidOp(geometry).isValid) {
            throw Bim3OverlayFailure("JTS devolvió una geometría poligonal inválida.")
        }
        if (!geometry.area.isFinite() || geometry.area < 0.0) {
            throw Bim3OverlayFailure("La derivación produjo un área no finita o negativa.")
        }
    }

    private fun validatePolygonal(geometry: Geometry) {
        if (!geometry.isValid || !IsValidOp(geometry).isValid) {
            throw IllegalArgumentException("JTS devolvió una geometría poligonal inválida.")
        }
        if (!geometry.area.isFinite() || geometry.area < 0.0) {
            throw IllegalArgumentException("La derivación produjo un área no finita o negativa.")
        }
    }

    private fun polygons(geometry: Geometry): List<Polygon> {
        if (geometry.isEmpty) return emptyList()
        if (geometry is Polygon) return listOf(geometry)
        val result = ArrayList<Polygon>()
        for (index in 0 until geometry.numGeometries) {
            val child = geometry.getGeometryN(index)
            if (child is Polygon) result += child
            else if (!child.isEmpty) result += polygons(child)
        }
        return result
    }

    private fun ring(coordinates: Array<Coordinate>): List<BimPoint2> =
        coordinates.dropLast(1).map { BimPoint2(it.x, it.y) }

    private fun <T> immutableList(values: Collection<T>): List<T> =
        Collections.unmodifiableList(ArrayList(values))
}
