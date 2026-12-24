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
    val innerSegmentFeatureKeys: List<List<List<String>>> = emptyList()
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
                            cell.outerSegmentFeatureKeys, cell.innerSegmentFeatureKeys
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
                addHorizontalFaces(
                    faces, regionsByBand.getValue(firstBandIndex),
                    source.bands[firstBandIndex].interval.bottomMm,
                    Bim3SolidFaceKind.BOTTOM_CAP, positiveZ = false
                )
                addHorizontalFaces(
                    faces, regionsByBand.getValue(lastBandIndex),
                    source.bands[lastBandIndex].interval.topMm,
                    Bim3SolidFaceKind.TOP_CAP, positiveZ = true
                )
                for ((pair, regions) in interfaces) {
                    val z = source.bands[pair.first].interval.topMm
                    addHorizontalFaces(
                        faces, regions.lowerOnly, z,
                        Bim3SolidFaceKind.HORIZONTAL_POSITIVE_Z, positiveZ = true
                    )
                    addHorizontalFaces(
                        faces, regions.upperOnly, z,
                        Bim3SolidFaceKind.HORIZONTAL_NEGATIVE_Z, positiveZ = false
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
                            bottomPoints, topPoints, overlay
                        )
                    }
                }

                // Asegura que las caras vecinas compartan la misma subdivisión de aristas.
                // Sin esto, una cara puede tener un borde largo mientras la adyacente
                // contiene dos bordes colineales más cortos (T-junction).
                val conformingFaces = conformFaceEdges(faces)
                val manifold = validateManifold(conformingFaces)
                val volumeOrientation = if (manifold.closed && manifold.vertexLinksClosed) validateVolumeOrientation(conformingFaces)
                    else Bim3VolumeOrientation.NOT_CHECKED
                val selfIntersections = if (
                    manifold.closed && manifold.vertexLinksClosed &&
                    volumeOrientation == Bim3VolumeOrientation.OUTWARD
                ) Bim3SelfIntersectionValidator.hasSelfIntersections(conformingFaces) else false
                val bodyQuality = if (
                    manifold.closed && manifold.vertexLinksClosed &&
                    volumeOrientation == Bim3VolumeOrientation.OUTWARD && !selfIntersections
                ) Bim3DerivationQuality.DEGRADED else Bim3DerivationQuality.INVALID
                if (!manifold.closed) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_BOUNDARY_NOT_MANIFOLD",
                        wallIds.map { it.value },
                        "La frontera del grupo $groupId no tiene incidencia doble y orientación coherente en todas sus aristas."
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
                    groupId, componentIndex, wallIds, conformingFaces,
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

    /**
     * Subdivide cada arista por todos los vértices 3D que yacen exactamente en ella.
     * Elimina T-junctions de la B-rep antes de contar incidencias; no aproxima coordenadas.
     */
    private fun conformFaceEdges(faces: List<Bim3SolidFace>): List<Bim3SolidFace> {
        val vertices = faces.flatMap { face ->
            face.outerLoop + face.innerLoops.flatten()
        }.distinct()

        fun node(loop: List<Bim3Point3>): List<Bim3Point3> {
            if (loop.size < 3) return loop
            val result = ArrayList<Bim3Point3>()
            for (index in loop.indices) {
                val start = loop[index]
                val end = loop[(index + 1) % loop.size]
                result += start
                val dx = end.xMm - start.xMm
                val dy = end.yMm - start.yMm
                val dz = end.zMm - start.zMm
                val lengthSquared = dx * dx + dy * dy + dz * dz
                if (lengthSquared == 0.0) continue
                val splits = vertices.asSequence()
                    .filter { it != start && it != end }
                    .mapNotNull { candidate ->
                        val px = candidate.xMm - start.xMm
                        val py = candidate.yMm - start.yMm
                        val pz = candidate.zMm - start.zMm
                        val crossX = dy * pz - dz * py
                        val crossY = dz * px - dx * pz
                        val crossZ = dx * py - dy * px
                        if (crossX != 0.0 || crossY != 0.0 || crossZ != 0.0) {
                            null
                        } else {
                            val t = (px * dx + py * dy + pz * dz) / lengthSquared
                            if (t > 0.0 && t < 1.0) t to candidate else null
                        }
                    }
                    .sortedBy { it.first }
                    .map { it.second }
                    .toList()
                result += splits
            }
            return result
        }

        return faces.map { face ->
            face.copy(
                outerLoop = node(face.outerLoop),
                innerLoops = face.innerLoops.map(::node)
            )
        }
    }

    private data class ManifoldCheck(
        val closed: Boolean,
        val edgeCount: Int,
        val vertexLinksClosed: Boolean
    )

    private data class EdgeUse(val from: Bim3Point3, val to: Bim3Point3)
    private data class EdgeKey(val first: Bim3Point3, val second: Bim3Point3)

    private fun validateManifold(faces: List<Bim3SolidFace>): ManifoldCheck {
        val edgeUses = LinkedHashMap<EdgeKey, MutableList<EdgeUse>>()
        val faceSignatures = HashSet<String>()
        for (face in faces) {
            val loops = listOf(face.outerLoop) + face.innerLoops
            if (face.outerLoop.size < 3 || face.innerLoops.any { it.size < 3 }) {
                return ManifoldCheck(false, edgeUses.size, false)
            }
            val signature = loops.map { loop ->
                loop.indices.map { index ->
                    edgeKey(loop[index], loop[(index + 1) % loop.size]).let { "${it.first}|${it.second}" }
                }.sorted().joinToString(";")
            }.sorted().joinToString("/")
            if (!faceSignatures.add(signature)) return ManifoldCheck(false, edgeUses.size, false)
            for (loop in loops) {
                for (index in loop.indices) {
                    val from = loop[index]
                    val to = loop[(index + 1) % loop.size]
                    if (from == to) return ManifoldCheck(false, edgeUses.size, false)
                    val key = edgeKey(from, to)
                    edgeUses.getOrPut(key) { ArrayList() } += EdgeUse(from, to)
                }
            }
        }
        val closed = edgeUses.values.all { uses ->
            uses.size == 2 && uses[0].from == uses[1].to && uses[0].to == uses[1].from
        }
        val vertexLinksClosed = closed && validateVertexLinks(faces)
        return ManifoldCheck(closed, edgeUses.size, vertexLinksClosed)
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

    private fun edgeKey(a: Bim3Point3, b: Bim3Point3): EdgeKey =
        if (compare(a, b) <= 0) EdgeKey(a, b) else EdgeKey(b, a)

    private fun compare(a: Bim3Point3, b: Bim3Point3): Int =
        compareValuesBy(a, b, Bim3Point3::xMm, Bim3Point3::yMm, Bim3Point3::zMm)

    private fun addHorizontalFaces(
        faces: MutableList<Bim3SolidFace>,
        regions: List<BimJtsRegion>,
        z: Double,
        kind: Bim3SolidFaceKind,
        positiveZ: Boolean
    ) {
        for (region in regions) {
            val (outerPoints, outerFeatures) = orientedWithFeatures(
                region.outerRing, region.outerSegmentFeatureKeys, counterClockwise = positiveZ
            )
            val holeData = region.holes.mapIndexed { index, ring ->
                orientedWithFeatures(
                    ring, region.holeSegmentFeatureKeys.getOrNull(index).orEmpty(),
                    counterClockwise = !positiveZ
                )
            }
            val outer = outerPoints.map { Bim3Point3(it.xMm, it.yMm, z) }
            val holes = holeData.map { (points, _) ->
                points.map { Bim3Point3(it.xMm, it.yMm, z) }
            }
            faces += Bim3SolidFace(
                kind, outer, holes, outerFeatures, holeData.map { it.second }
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
        overlay: Bim3PlanarOverlayOperations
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
                val vertexFeaturesA = vertexFeaturesAt(normalized, normalizedFeatures, a)
                val vertexFeaturesB = vertexFeaturesAt(normalized, normalizedFeatures, b)
                val face = listOf(
                    Bim3Point3(a.xMm, a.yMm, bottomZ),
                    Bim3Point3(b.xMm, b.yMm, bottomZ),
                    Bim3Point3(b.xMm, b.yMm, topZ),
                    Bim3Point3(a.xMm, a.yMm, topZ)
                )
                faces += Bim3SolidFace(
                    kind, face, emptyList(),
                    listOf(featureKeys, vertexFeaturesB, featureKeys, vertexFeaturesA),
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
        val reversedFeatures = segmentFeatures.dropLast(1).asReversed() + segmentFeatures.last()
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

    private fun vertexFeaturesAt(
        ring: List<BimPoint2>,
        segmentFeatures: List<List<String>>,
        point: BimPoint2
    ): List<String> {
        val indices = ring.indices.filter { index ->
            pointOnSegment(point, ring[index], ring[(index + 1) % ring.size])
        }
        val features = indices.flatMap { segmentFeatures[it] }.distinct().sorted()
        require(features.isNotEmpty()) { "Un vértice planar carece de procedencia fuente." }
        return features
    }

    private fun pointOnSegment(point: BimPoint2, start: BimPoint2, end: BimPoint2): Boolean {
        val ax = BigDecimal.valueOf(start.xMm)
        val ay = BigDecimal.valueOf(start.yMm)
        val bx = BigDecimal.valueOf(end.xMm)
        val by = BigDecimal.valueOf(end.yMm)
        val px = BigDecimal.valueOf(point.xMm)
        val py = BigDecimal.valueOf(point.yMm)
        val dx = bx.subtract(ax)
        val dy = by.subtract(ay)
        val qx = px.subtract(ax)
        val qy = py.subtract(ay)
        if (dx.multiply(qy).subtract(dy.multiply(qx)).signum() != 0) return false
        return px >= ax.min(bx) && px <= ax.max(bx) &&
            py >= ay.min(by) && py <= ay.max(by)
    }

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
