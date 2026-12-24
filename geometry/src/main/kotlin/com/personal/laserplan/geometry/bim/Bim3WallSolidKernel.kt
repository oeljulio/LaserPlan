package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimJtsRegion
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import java.math.BigDecimal

/** Vértice 3D del resultado derivado; las coordenadas permanecen en milímetros. */
data class Bim3Point3(val xMm: Double, val yMm: Double, val zMm: Double) {
    init { require(xMm.isFinite() && yMm.isFinite() && zMm.isFinite()) }
}

enum class Bim3VolumeOrientation { NOT_CHECKED, OUTWARD, INWARD, DEGENERATE }

enum class Bim3SolidFaceKind {
    BOTTOM_CAP,
    TOP_CAP,
    HORIZONTAL_POSITIVE_Z,
    HORIZONTAL_NEGATIVE_Z,
    VERTICAL_OUTER,
    VERTICAL_INNER
}

/** Cara planar poligonal con un contorno exterior y cero o más anillos interiores. */
data class Bim3SolidFace(
    val kind: Bim3SolidFaceKind,
    val outerLoop: List<Bim3Point3>,
    val innerLoops: List<List<Bim3Point3>>,
    /** Features fuente de cada arista de los bucles, alineados con sus vértices iniciales. */
    val outerSegmentFeatureKeys: List<List<String>> = emptyList(),
    val innerSegmentFeatureKeys: List<List<List<String>>> = emptyList(),
    /** Procedencia de cada vértice, alineada con los puntos de cada bucle. */
    val outerVertexFeatureKeys: List<List<String>> = emptyList(),
    val innerVertexFeatureKeys: List<List<List<String>>> = emptyList()
)

/** Cuerpo candidato; el manifold se declara solo después de comprobar todas sus aristas. */
data class Bim3WallSolidBody(
    val topologyGroupId: String,
    val componentIndex: Int,
    val contributingWallIds: List<BimWallId>,
    val faces: List<Bim3SolidFace>,
    val undirectedEdgeCount: Int,
    /** La incidencia de aristas es doble y orientada; no certifica por sí sola el manifold 3D. */
    val hasClosedOrientedEdgeIncidence: Boolean,
    /** Cada enlace local de vértice forma un único ciclo. */
    val hasSingleCycleVertexLinks: Boolean,
    /** Orientación global según el volumen firmado de la frontera. */
    val volumeOrientation: Bim3VolumeOrientation,
    /** Permanece false hasta validar también autointersecciones. */
    val isClosedManifold: Boolean,
    val quality: Bim3DerivationQuality
)

/** Resultado ligado al mismo documento/revisión que la derivación planar. */
data class Bim3WallSolidKernelResult(
    val documentId: BimDocumentId,
    val sourceRevision: Long,
    val sourceAlgorithmVersion: Int,
    val bodies: List<Bim3WallSolidBody>,
    val diagnostics: List<Bim3KernelDiagnostic>,
    val quality: Bim3DerivationQuality
)

/**
 * Construye la frontera poligonal de cuerpos de muros a partir de las regiones
 * particionadas. No triangula ni habilita cantidades: primero verifica cierre,
 * incidencia doble y orientación opuesta de cada arista de la B-rep poligonal.
 */
object Bim3WallSolidKernel {
    fun derive(source: Bim3WallKernelResult): Bim3WallSolidKernelResult =
        derive(source, BimPlanarOverlayAdapter)

    internal fun derive(
        source: Bim3WallKernelResult,
        overlay: Bim3PlanarOverlayOperations
    ): Bim3WallSolidKernelResult {
        val diagnostics = ArrayList<Bim3KernelDiagnostic>()
        val bodies = ArrayList<Bim3WallSolidBody>()
        val qualityByGroup = source.groupQualities.associate { it.topologyGroupId to it.quality }
        val components = source.connectedComponents

        for ((componentIndex, component) in components.withIndex()) {
            val refs = component.cells
            if (refs.isEmpty()) continue
            val groupIds = refs.map { source.bands[it.bandIndex].cells[it.cellIndex].topologyGroupId }.distinct()
            require(groupIds.size == 1) { "Un componente no puede mezclar grupos topológicos." }
            val groupId = groupIds.single()
            val sourceQuality = qualityByGroup[groupId] ?: Bim3DerivationQuality.INVALID
            val wallIds = refs.flatMap { source.bands[it.bandIndex].cells[it.cellIndex].contributingWallIds }
                .distinct().sortedBy { it.value }

            if (sourceQuality != Bim3DerivationQuality.VALID) {
                bodies += Bim3WallSolidBody(
                    groupId, componentIndex, wallIds, emptyList(), 0, false, false, Bim3VolumeOrientation.NOT_CHECKED, false, sourceQuality
                )
                continue
            }

            try {
                val cellsByBand = refs.groupBy { it.bandIndex }.toSortedMap()
                val regionsByBand = cellsByBand.mapValues { (bandIndex, bandRefs) ->
                    val cells = bandRefs.map { source.bands[bandIndex].cells[it.cellIndex] }
                    overlay.unionRegions(cells.map { cell ->
                        BimJtsRegion(
                            cell.outerRing, cell.innerRings, cell.contributingWallIds, cell.areaMm2,
                            cell.outerSegmentFeatureKeys, cell.innerSegmentFeatureKeys,
                            cell.featureSourceNodeIds
                        )
                    })
                }
                val bandIndices = regionsByBand.keys.toList()
                require(bandIndices.isNotEmpty())
                for (pair in bandIndices.zipWithNext()) {
                    val lower = source.bands[pair.first].interval
                    val upper = source.bands[pair.second].interval
                    require(lower.topMm == upper.bottomMm) {
                        "Un componente conectado contiene un salto vertical no adyacente."
                    }
                }

                data class InterfaceRegions(
                    val lowerOnly: List<BimJtsRegion>,
                    val upperOnly: List<BimJtsRegion>
                )
                val interfaces = HashMap<Pair<Int, Int>, InterfaceRegions>()
                for ((lowerIndex, upperIndex) in bandIndices.zipWithNext()) {
                    val lower = regionsByBand.getValue(lowerIndex)
                    val upper = regionsByBand.getValue(upperIndex)
                    interfaces[lowerIndex to upperIndex] = InterfaceRegions(
                        overlay.differenceRegions(lower, upper),
                        overlay.differenceRegions(upper, lower)
                    )
                }

                val faces = ArrayList<Bim3SolidFace>()
                val firstBandIndex = bandIndices.first()
                val lastBandIndex = bandIndices.last()
                val interfaceSplitPoints = interfaces.mapValues { (_, regions) ->
                    boundaryPoints(regions.lowerOnly + regions.upperOnly)
                }
                // Una misma intersección planar puede ser vértice en una cara y
                // punto interior de un segmento en otra. La identidad debe incluir
                // las features relacionadas explícitamente por nodos BIM.
                val vertexFeatureContext = buildVertexFeatureContext(
                    regionsByBand.values.flatten() +
                        interfaces.values.flatMap { it.lowerOnly + it.upperOnly }
                )
                val firstBottomSplitPoints = interfaceSplitPoints.entries
                    .filter { it.key.second == firstBandIndex }.flatMap { it.value }
                val lastTopSplitPoints = interfaceSplitPoints.entries
                    .filter { it.key.first == lastBandIndex }.flatMap { it.value }
                addHorizontalFaces(
                    faces, regionsByBand.getValue(firstBandIndex),
                    source.bands[firstBandIndex].interval.bottomMm,
                    Bim3SolidFaceKind.BOTTOM_CAP, positiveZ = false,
                    firstBottomSplitPoints, overlay, vertexFeatureContext
                )
                addHorizontalFaces(
                    faces, regionsByBand.getValue(lastBandIndex),
                    source.bands[lastBandIndex].interval.topMm,
                    Bim3SolidFaceKind.TOP_CAP, positiveZ = true,
                    lastTopSplitPoints, overlay, vertexFeatureContext
                )
                for ((pair, regions) in interfaces) {
                    val z = source.bands[pair.first].interval.topMm
                    val splitPoints = interfaceSplitPoints.getValue(pair)
                    addHorizontalFaces(
                        faces, regions.lowerOnly, z,
                        Bim3SolidFaceKind.HORIZONTAL_POSITIVE_Z, positiveZ = true,
                        splitPoints, overlay, vertexFeatureContext
                    )
                    addHorizontalFaces(
                        faces, regions.upperOnly, z,
                        Bim3SolidFaceKind.HORIZONTAL_NEGATIVE_Z, positiveZ = false,
                        splitPoints, overlay
                    )
                }

                for (bandIndex in bandIndices) {
                    val interval = source.bands[bandIndex].interval
                    val bottomPoints = interfaces.entries
                        .filter { it.key.second == bandIndex }
                        .flatMap { (_, value) -> boundaryPoints(value.lowerOnly + value.upperOnly) }
                    val topPoints = interfaces.entries
                        .filter { it.key.first == bandIndex }
                        .flatMap { (_, value) -> boundaryPoints(value.lowerOnly + value.upperOnly) }
                    for (region in regionsByBand.getValue(bandIndex)) {
                        addVerticalFaces(
                            faces, region, interval.bottomMm, interval.topMm,
                            bottomPoints, topPoints, overlay, vertexFeatureContext
                        )
                    }
                }

                // La identidad topológica se construye solo desde procedencia semántica
                // conservada por el overlay. No se sueldan ni subdividen aristas por coordenadas.
                val topology = buildTopology(
                    faces, Bim3TopologyScope(source.documentId, source.sourceRevision, source.algorithmVersion)
                )
                val manifold = ManifoldCheck(
                    topology.registry.hasClosedOrientedEdgeIncidence(),
                    topology.registry.edges().size,
                    topology.registry.hasSingleCycleVertexLinks()
                )
                val volumeOrientation = if (manifold.closed && manifold.vertexLinksClosed) validateVolumeOrientation(faces)
                    else Bim3VolumeOrientation.NOT_CHECKED
                val selfIntersections = if (
                    manifold.closed && manifold.vertexLinksClosed &&
                    volumeOrientation == Bim3VolumeOrientation.OUTWARD
                ) Bim3SelfIntersectionValidator.hasSelfIntersections(
                    faces, topology.vertexIdsByFace, topology.edgeIdsByFace
                ) else false
                val bodyQuality = if (
                    manifold.closed && manifold.vertexLinksClosed &&
                    volumeOrientation == Bim3VolumeOrientation.OUTWARD && !selfIntersections
                ) Bim3DerivationQuality.DEGRADED else Bim3DerivationQuality.INVALID
                if (!manifold.closed) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_BOUNDARY_NOT_MANIFOLD",
                        wallIds.map { it.value },
                        "La frontera del grupo $groupId no tiene incidencia doble y orientación coherente en todas sus aristas. " +
                            nonManifoldEdgeSummary(topology.registry)
                    )
                } else if (!manifold.vertexLinksClosed) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_VERTEX_LINK_NOT_CYCLE",
                        wallIds.map { it.value },
                        "Al menos un vértice tiene un enlace local que no forma un único ciclo."
                    )
                } else if (volumeOrientation != Bim3VolumeOrientation.OUTWARD) {
                    val code = when (volumeOrientation) {
                        Bim3VolumeOrientation.INWARD -> "SOLID_VOLUME_ORIENTATION_INVERTED"
                        Bim3VolumeOrientation.DEGENERATE -> "SOLID_VOLUME_DEGENERATE"
                        else -> "SOLID_VOLUME_ORIENTATION_UNCHECKED"
                    }
                    diagnostics += Bim3KernelDiagnostic(code, wallIds.map { it.value },
                        "La frontera del grupo $groupId no demuestra una orientación volumétrica exterior positiva.")
                } else if (selfIntersections) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_SELF_INTERSECTION",
                        wallIds.map { it.value },
                        "La triangulación de caras detecta intersección entre superficies que excede sus características topológicas compartidas."
                    )
                } else {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_MANIFOLD_VALIDATION_INCOMPLETE",
                        wallIds.map { it.value },
                        "La frontera supera las comprobaciones implementadas de aristas, vértices, orientación volumétrica y autointersecciones; faltan otras pruebas de validez volumétrica."
                    )
                }
                bodies += Bim3WallSolidBody(
                    groupId, componentIndex, wallIds, faces,
                    manifold.edgeCount, manifold.closed, manifold.vertexLinksClosed, volumeOrientation, false, bodyQuality
                )
            } catch (failure: Bim3OverlayFailure) {
                diagnostics += Bim3KernelDiagnostic(
                    "SOLID_OVERLAY_FAILED",
                    wallIds.map { it.value },
                    "Falló una operación planar necesaria para cerrar la frontera del cuerpo $groupId."
                )
                bodies += Bim3WallSolidBody(
                    groupId, componentIndex, wallIds, emptyList(), 0, false, false, Bim3VolumeOrientation.NOT_CHECKED, false,
                    Bim3DerivationQuality.INVALID
                )
            } catch (failure: RuntimeException) {
                diagnostics += Bim3KernelDiagnostic(
                    "SOLID_VALIDATION_FAILED",
                    wallIds.map { it.value },
                    "No se pudo completar una validación geométrica del cuerpo $groupId; se rechaza como no válido."
                )
                bodies += Bim3WallSolidBody(
                    groupId, componentIndex, wallIds, emptyList(), 0, false, false, Bim3VolumeOrientation.NOT_CHECKED, false,
                    Bim3DerivationQuality.INVALID
                )
            }
        }

        val quality = when {
            bodies.any { it.quality == Bim3DerivationQuality.INVALID } -> Bim3DerivationQuality.INVALID
            bodies.any { it.quality == Bim3DerivationQuality.DEGRADED } -> Bim3DerivationQuality.DEGRADED
            source.quality != Bim3DerivationQuality.VALID -> source.quality
            else -> Bim3DerivationQuality.VALID
        }
        return Bim3WallSolidKernelResult(
            source.documentId, source.sourceRevision, source.algorithmVersion,
            bodies.toList(), diagnostics.toList(), quality
        )
    }

    private data class ManifoldCheck(
        val closed: Boolean,
        val edgeCount: Int,
        val vertexLinksClosed: Boolean
    )

    private data class BuiltTopology(
        val registry: Bim3TopologyRegistry,
        val vertexIdsByFace: List<Map<Bim3Point3, Bim3VertexId>>,
        val edgeIdsByFace: List<Map<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>>
    )

    /** Construye la B-rep topológica a partir de procedencia planar explícita. */
    private fun buildTopology(
        faces: List<Bim3SolidFace>,
        scope: Bim3TopologyScope
    ): BuiltTopology {
        val registry = Bim3TopologyRegistry(scope)
        val vertexMaps = ArrayList<Map<Bim3Point3, Bim3VertexId>>()
        val edgeMaps = ArrayList<Map<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>>()
        val faceIds = HashSet<Bim3FaceId>()

        fun zKey(z: Double): String =
            "z:${java.lang.Double.toHexString(if (z == 0.0) 0.0 else z)}"

        fun canonicalPair(
            first: Bim3VertexId,
            second: Bim3VertexId
        ): Pair<Bim3VertexId, Bim3VertexId> =
            if (first.value <= second.value) first to second else second to first

        for (face in faces) {
            val pointMap = LinkedHashMap<Bim3Point3, Bim3VertexId>()
            val edgeMap = LinkedHashMap<Pair<Bim3VertexId, Bim3VertexId>, Bim3EdgeId>()
            val topologicalLoops = ArrayList<Bim3TopologicalLoop>()

            val loops = listOf(
                Triple(face.outerLoop, face.outerSegmentFeatureKeys, face.outerVertexFeatureKeys)
            ) + face.innerLoops.mapIndexed { index, loop ->
                Triple(
                    loop,
                    face.innerSegmentFeatureKeys.getOrNull(index).orEmpty(),
                    face.innerVertexFeatureKeys.getOrNull(index).orEmpty()
                )
            }

            for ((points, segmentFeatures, vertexFeatures) in loops) {
                require(points.size >= 3 && segmentFeatures.size == points.size &&
                    segmentFeatures.all { it.isNotEmpty() && it.all { key -> key.isNotBlank() } } &&
                    vertexFeatures.size == points.size &&
                    vertexFeatures.all { it.isNotEmpty() && it == it.distinct().sorted() }) {
                    "Una cara carece de procedencia explícita y completa para sus vértices o aristas."
                }
                val vertexRecords = points.indices.map { index ->
                    val explicitFeatures = vertexFeatures[index]
                    val provenance = if (explicitFeatures.size >= 2) {
                        Bim3VertexProvenance.PlanarJunction(explicitFeatures, zKey(points[index].zMm))
                    } else {
                        Bim3VertexProvenance.BandBoundary(
                            explicitFeatures.single(), zKey(points[index].zMm)
                        )
                    }
                    registry.registerVertex(provenance, points[index])
                }

                val uses = ArrayList<Bim3OrientedEdgeUse>()
                for (index in points.indices) {
                    val startId = vertexRecords[index].id
                    val endId = vertexRecords[(index + 1) % points.size].id
                    require(startId != endId) { "Una cara contiene una arista topológica degenerada." }
                    val pair = canonicalPair(startId, endId)
                    val boundaryKey = if (points[index].zMm == points[(index + 1) % points.size].zMm) {
                        zKey(points[index].zMm)
                    } else {
                        val low = minOf(points[index].zMm, points[(index + 1) % points.size].zMm)
                        val high = maxOf(points[index].zMm, points[(index + 1) % points.size].zMm)
                        "z-span:${java.lang.Double.toHexString(low)}:${java.lang.Double.toHexString(high)}"
                    }
                    val provenance = Bim3EdgeProvenance.DerivedBoundary(
                        segmentFeatures[index].distinct().sorted(),
                        boundaryKey, pair.first.value, pair.second.value
                    )
                    val edge = registry.registerEdge(provenance, pair.first, pair.second)
                    val previous = edgeMap.put(pair, edge.id)
                    require(previous == null || previous == edge.id) {
                        "Una cara contiene aristas topológicas duplicadas entre los mismos vértices."
                    }
                    uses += Bim3OrientedEdgeUse(edge.id, startId == pair.first)
                }
                topologicalLoops += Bim3TopologicalLoop(uses)

                for (record in vertexRecords) {
                    val previous = pointMap.put(record.point, record.id)
                    require(previous == null || previous == record.id) {
                        "Una misma cara contiene identidades topológicas distintas en una coordenada coincidente."
                    }
                }
            }

            val edgeKey = topologicalLoops.joinToString("/") { loop ->
                loop.uses.map { it.edgeId.value }.sorted().joinToString("") { "${it.length}:$it" }
            }
            val faceId = Bim3FaceId(scope.identity("face:${face.kind.name}:$edgeKey"))
            require(faceIds.add(faceId)) { "La derivación contiene caras duplicadas con la misma identidad." }
            registry.registerFace(Bim3TopologicalFace(faceId, face.kind, topologicalLoops))
            vertexMaps += pointMap
            edgeMaps += edgeMap
        }
        return BuiltTopology(registry, vertexMaps, edgeMaps)
    }


    /**
     * El signo del volumen orientado se calcula con determinantes triangulares
     * algebraicos. BigDecimal.valueOf evita que la cancelación binaria altere
     * el signo de las coordenadas Double almacenadas. Los huecos ya vienen
     * orientados en sentido opuesto al contorno exterior.
     */
    internal fun validateVolumeOrientation(faces: List<Bim3SolidFace>): Bim3VolumeOrientation {
        val origin = faces.asSequence()
            .flatMap { face -> (listOf(face.outerLoop) + face.innerLoops).asSequence().flatten() }
            .firstOrNull() ?: return Bim3VolumeOrientation.DEGENERATE

        fun vector(point: Bim3Point3): Triple<BigDecimal, BigDecimal, BigDecimal> =
            Triple(
                BigDecimal.valueOf(point.xMm).subtract(BigDecimal.valueOf(origin.xMm)),
                BigDecimal.valueOf(point.yMm).subtract(BigDecimal.valueOf(origin.yMm)),
                BigDecimal.valueOf(point.zMm).subtract(BigDecimal.valueOf(origin.zMm))
            )

        fun determinant(
            a: Triple<BigDecimal, BigDecimal, BigDecimal>,
            b: Triple<BigDecimal, BigDecimal, BigDecimal>,
            c: Triple<BigDecimal, BigDecimal, BigDecimal>
        ): BigDecimal {
            val x = b.second.multiply(c.third).subtract(b.third.multiply(c.second))
            val y = b.third.multiply(c.first).subtract(b.first.multiply(c.third))
            val z = b.first.multiply(c.second).subtract(b.second.multiply(c.first))
            return a.first.multiply(x).add(a.second.multiply(y)).add(a.third.multiply(z))
        }

        var signedVolumeSix = BigDecimal.ZERO
        for (face in faces) {
            for (loop in listOf(face.outerLoop) + face.innerLoops) {
                if (loop.size < 3) return Bim3VolumeOrientation.DEGENERATE
                val anchor = vector(loop.first())
                for (index in 1 until loop.lastIndex) {
                    signedVolumeSix = signedVolumeSix.add(
                        determinant(anchor, vector(loop[index]), vector(loop[index + 1]))
                    )
                }
            }
        }
        return when (signedVolumeSix.signum()) {
            1 -> Bim3VolumeOrientation.OUTWARD
            -1 -> Bim3VolumeOrientation.INWARD
            else -> Bim3VolumeOrientation.DEGENERATE
        }
    }

    /**
     * En una 2-variedad cerrada, el enlace de cada vértice debe ser un único ciclo.
     * Se conserva la multiplicidad de aristas del enlace para admitir subdivisiones
     * colineales conformes sin colapsar dos incidencias distintas.
     */
    internal fun validateVertexLinks(faces: List<Bim3SolidFace>): Boolean {
        val links = HashMap<Bim3Point3, MutableMap<Bim3Point3, MutableList<Bim3Point3>>>()
        for (face in faces) {
            for (loop in listOf(face.outerLoop) + face.innerLoops) {
                for (index in loop.indices) {
                    val vertex = loop[index]
                    val previous = loop[(index - 1 + loop.size) % loop.size]
                    val next = loop[(index + 1) % loop.size]
                    if (previous == next || previous == vertex || next == vertex) return false
                    val graph = links.getOrPut(vertex) { HashMap() }
                    graph.getOrPut(previous) { ArrayList() }.add(next)
                    graph.getOrPut(next) { ArrayList() }.add(previous)
                }
            }
        }
        return links.isNotEmpty() && links.values.all { graph ->
            if (graph.size < 3 || graph.values.any { it.size != 2 }) {
                false
            } else {
                val visited = HashSet<Bim3Point3>()
                val queue = ArrayDeque<Bim3Point3>()
                queue.add(graph.keys.first())
                while (queue.isNotEmpty()) {
                    val current = queue.removeFirst()
                    if (visited.add(current)) {
                        graph[current].orEmpty().forEach(queue::addLast)
                    }
                }
                visited.size == graph.size
            }
        }
    }

    private fun addHorizontalFaces(
        faces: MutableList<Bim3SolidFace>,
        regions: List<BimJtsRegion>,
        z: Double,
        kind: Bim3SolidFaceKind,
        positiveZ: Boolean,
        splitPoints: List<BimPoint2>,
        overlay: Bim3PlanarOverlayOperations,
        vertexFeatureContext: List<Bim3PlanarSourceSegment>
    ) {
        for (region in regions) {
            val (sourceOuter, sourceOuterFeatures) = orientedWithFeatures(
                region.outerRing, region.outerSegmentFeatureKeys, counterClockwise = positiveZ
            )
            val outerPoints = overlay.nodeRing(sourceOuter, splitPoints)
            val outerFeatures = outerPoints.indices.map { index ->
                featuresForSubsegment(
                    outerPoints[index], outerPoints[(index + 1) % outerPoints.size],
                    sourceOuter, sourceOuterFeatures
                )
            }
            val outerVertexFeatures = outerPoints.map { point ->
                vertexFeaturesAt(sourceOuter, sourceOuterFeatures, point, vertexFeatureContext)
            }
            val holeData = region.holes.mapIndexed { index, ring ->
                val (sourceRing, sourceFeatures) = orientedWithFeatures(
                    ring, region.holeSegmentFeatureKeys.getOrNull(index).orEmpty(),
                    counterClockwise = !positiveZ
                )
                val points = overlay.nodeRing(sourceRing, splitPoints)
                val features = points.indices.map { segmentIndex ->
                    featuresForSubsegment(
                        points[segmentIndex], points[(segmentIndex + 1) % points.size],
                        sourceRing, sourceFeatures
                    )
                }
                val vertexFeatures = points.map { point ->
                    vertexFeaturesAt(sourceRing, sourceFeatures, point, vertexFeatureContext)
                }
                Triple(points, features, vertexFeatures)
            }
            val outer = outerPoints.map { Bim3Point3(it.xMm, it.yMm, z) }
            val holes = holeData.map { (points, _, _) ->
                points.map { Bim3Point3(it.xMm, it.yMm, z) }
            }
            faces += Bim3SolidFace(
                kind, outer, holes, outerFeatures, holeData.map { it.second },
                outerVertexFeatures, holeData.map { it.third }
            )
        }
    }

    private fun addVerticalFaces(
        faces: MutableList<Bim3SolidFace>,
        region: BimJtsRegion,
        bottomZ: Double,
        topZ: Double,
        bottomSplitPoints: List<BimPoint2>,
        topSplitPoints: List<BimPoint2>,
        overlay: Bim3PlanarOverlayOperations,
        vertexFeatureContext: List<Bim3PlanarSourceSegment>
    ) {
        fun addRing(
            ring: List<BimPoint2>,
            sourceFeatures: List<List<String>>,
            kind: Bim3SolidFaceKind
        ) {
            val (normalized, normalizedFeatures) = orientedWithFeatures(
                ring, sourceFeatures, counterClockwise = kind == Bim3SolidFaceKind.VERTICAL_OUTER
            )
            val noded = overlay.nodeRing(normalized, bottomSplitPoints + topSplitPoints)
            for (index in noded.indices) {
                val a = noded[index]
                val b = noded[(index + 1) % noded.size]
                val featureKeys = featuresForSubsegment(a, b, normalized, normalizedFeatures)
                val vertexFeaturesA = vertexFeaturesAt(
                    normalized, normalizedFeatures, a, vertexFeatureContext
                )
                val vertexFeaturesB = vertexFeaturesAt(
                    normalized, normalizedFeatures, b, vertexFeatureContext
                )
                val face = listOf(
                    Bim3Point3(a.xMm, a.yMm, bottomZ),
                    Bim3Point3(b.xMm, b.yMm, bottomZ),
                    Bim3Point3(b.xMm, b.yMm, topZ),
                    Bim3Point3(a.xMm, a.yMm, topZ)
                )
                faces += Bim3SolidFace(
                    kind, face, emptyList(),
                    listOf(featureKeys, vertexFeaturesB, featureKeys, vertexFeaturesA),
                    emptyList(),
                    listOf(vertexFeaturesA, vertexFeaturesB, vertexFeaturesB, vertexFeaturesA),
                    emptyList()
                )
            }
            if (noded.size < 3) {
                throw Bim3OverlayFailure("El anillado de interfaz degeneró al subdividir una cara lateral.")
            }
        }
        addRing(
            region.outerRing, region.outerSegmentFeatureKeys, Bim3SolidFaceKind.VERTICAL_OUTER
        )
        region.holes.forEachIndexed { index, ring ->
            addRing(
                ring, region.holeSegmentFeatureKeys.getOrNull(index).orEmpty(),
                Bim3SolidFaceKind.VERTICAL_INNER
            )
        }
    }

    /**
     * Resume las aristas que no tienen exactamente dos usos opuestos.
     * La información es diagnóstica: nunca repara ni fusiona topología.
     */
    private fun nonManifoldEdgeSummary(registry: Bim3TopologyRegistry): String {
        val uses = registry.faces().flatMap { face ->
            face.loops.flatMap { loop -> loop.uses.map { face.kind to it } }
        }.groupBy { it.second.edgeId }
        fun invalid(edge: Bim3EdgeRecord): Boolean {
            val directions = uses[edge.id].orEmpty().map { it.second.forward }
            return directions.size != 2 || directions[0] == directions[1]
        }
        val invalidEdges = registry.edges().filter(::invalid)
        val sample = invalidEdges.take(12).joinToString("; ") { edge ->
            val directions = uses[edge.id].orEmpty()
            val start = registry.vertex(edge.startVertexId)?.point
            val end = registry.vertex(edge.endVertexId)?.point
            edge.id.value.take(12) + "[" + start + " -> " + end + "] " +
                "vertices=" + edge.startVertexId.value.takeLast(96) + "->" + edge.endVertexId.value.takeLast(96) +
                " edgeProvenance=" + edge.provenance.stableKey.takeLast(240) + " uses=" +
                directions.joinToString { it.first.toString() + ":" + if (it.second.forward) "F" else "R" }
        }
        return "Aristas no manifold=" + invalidEdges.size + "; muestra=" + sample
    }
    /** Procedencia de vértice compartida por tapas y caras laterales. */
    private fun vertexFeaturesForRing(segmentFeatures: List<List<String>>): List<List<String>> =
        segmentFeatures.indices.map { index ->
            (segmentFeatures[(index - 1 + segmentFeatures.size) % segmentFeatures.size] +
                segmentFeatures[index]).distinct().sorted()
        }

    private fun orientedWithFeatures(
        points: List<BimPoint2>,
        segmentFeatures: List<List<String>>,
        counterClockwise: Boolean
    ): Pair<List<BimPoint2>, List<List<String>>> {
        require(points.size >= 3 && segmentFeatures.size == points.size &&
            segmentFeatures.all { it.isNotEmpty() }) {
            "La cara no conserva procedencia completa de sus segmentos fuente."
        }
        val area2 = points.indices.sumOf { index ->
            val first = points[index]
            val second = points[(index + 1) % points.size]
            first.xMm * second.yMm - second.xMm * first.yMm
        }
        val isCounterClockwise = area2 > 0.0
        if (isCounterClockwise == counterClockwise) return points to segmentFeatures
        val reversedFeatures = segmentFeatures.dropLast(1).asReversed() + listOf(segmentFeatures.last())
        return points.reversed() to reversedFeatures
    }

    /** Atribuye una subarista creada por noding al segmento fuente que la contiene. */
    private fun featuresForSubsegment(
        start: BimPoint2,
        end: BimPoint2,
        sourceRing: List<BimPoint2>,
        sourceFeatures: List<List<String>>
    ): List<String> {
        val matches = sourceRing.indices.filter { index ->
            pointOnSegment(start, sourceRing[index], sourceRing[(index + 1) % sourceRing.size]) &&
                pointOnSegment(end, sourceRing[index], sourceRing[(index + 1) % sourceRing.size])
        }.flatMap { sourceFeatures[it] }.distinct().sorted()
        require(matches.isNotEmpty()) {
            "Una subdivisión planar no conserva procedencia de su segmento fuente."
        }
        return matches
    }

    private data class Bim3PlanarSourceSegment(
        val start: BimPoint2,
        val end: BimPoint2,
        val featureKey: String,
        val sourceNodeIds: Set<String>
    )

    /** Segmentos fuente de todas las bandas e interfaces del componente. */
    private fun buildVertexFeatureContext(
        regions: List<BimJtsRegion>
    ): List<Bim3PlanarSourceSegment> = regions.flatMap { region ->
        fun collect(
            ring: List<BimPoint2>,
            keys: List<List<String>>
        ): List<Bim3PlanarSourceSegment> {
            require(keys.size == ring.size && keys.all { it.isNotEmpty() }) {
                "El contexto de vértices requiere procedencia completa de cada segmento."
            }
            return ring.indices.flatMap { index ->
                keys[index].map { key ->
                    Bim3PlanarSourceSegment(
                        ring[index], ring[(index + 1) % ring.size], key,
                        region.featureSourceNodeIds[key].orEmpty().toSet()
                    )
                }
            }
        }
        collect(region.outerRing, region.outerSegmentFeatureKeys) +
            region.holes.flatMapIndexed { index, ring ->
                collect(ring, region.holeSegmentFeatureKeys.getOrNull(index).orEmpty())
            }
    }.distinctBy { listOf(it.featureKey, it.start, it.end) }

    /**
     * Amplía la procedencia local con features que atraviesan el mismo punto
     * y comparten al menos un nodo BIM fuente con las features locales. Esto
     * unifica un vértice de intersección con el mismo punto noded en otra cara,
     * sin soldar coincidencias que carecen de conectividad BIM explícita.
     */
    private fun vertexFeaturesAt(
        ring: List<BimPoint2>,
        segmentFeatures: List<List<String>>,
        point: BimPoint2,
        vertexFeatureContext: List<Bim3PlanarSourceSegment>
    ): List<String> {
        val indices = ring.indices.filter { index ->
            pointOnSegment(point, ring[index], ring[(index + 1) % ring.size])
        }
        val localFeatures = indices.flatMap { segmentFeatures[it] }.distinct()
        require(localFeatures.isNotEmpty()) { "Un vértice planar carece de procedencia fuente." }
        val localNodeIds = vertexFeatureContext.asSequence()
            .filter { it.featureKey in localFeatures }
            .flatMap { it.sourceNodeIds.asSequence() }
            .toSet()
        val relatedFeatures = vertexFeatureContext.asSequence()
            .filter { segment ->
                pointOnSegment(point, segment.start, segment.end) &&
                    segment.sourceNodeIds.any { it in localNodeIds }
            }
            .map { it.featureKey }
        return (localFeatures.asSequence() + relatedFeatures).distinct().sorted().toList()
    }

    /** Atribuye puntos derivados de noding con cota ULP; nunca crea identidad topologica. */
    private fun pointOnSegment(point: BimPoint2, start: BimPoint2, end: BimPoint2): Boolean =
        Bim3ProvenancePredicates.pointOnSourceSegment(
            point.xMm, point.yMm, start.xMm, start.yMm, end.xMm, end.yMm
        )

    private fun boundaryPoints(regions: List<BimJtsRegion>): List<BimPoint2> =
        regions.flatMap { region ->
            listOf(region.outerRing) + region.holes
        }.flatten()

    private fun oriented(points: List<BimPoint2>, counterClockwise: Boolean): List<BimPoint2> {
        val area2 = points.indices.sumOf { index ->
            val first = points[index]
            val second = points[(index + 1) % points.size]
            first.xMm * second.yMm - second.xMm * first.yMm
        }
        val isCounterClockwise = area2 > 0.0
        return if (isCounterClockwise == counterClockwise) points else points.reversed()
    }
}
