package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import java.math.BigDecimal
import java.math.BigInteger

/** Vértice 3D del resultado derivado; las coordenadas permanecen en milímetros. */
data class Bim3Point3(
    val xMm: Double,
    val yMm: Double,
    val zMm: Double,
    /**
     * Posición XY exacta, usada por todos los predicados. [xMm] e [yMm] son su
     * proyección redondeada: dos vértices distintos pueden compartirla.
     */
    val exactXY: Bim3ExactPoint = Bim3ExactPoint.of(
        java.math.BigDecimal.valueOf(xMm), java.math.BigDecimal.valueOf(yMm)
    )
) {
    init { require(xMm.isFinite() && yMm.isFinite() && zMm.isFinite()) }
}

/** Signo del volumen de una frontera cerrada. */
enum class Bim3VolumeOrientation { NOT_CHECKED, OUTWARD, INWARD, DEGENERATE }

/** Rol de una cara respecto a las bandas y al material. */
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

/**
 * Cuerpo derivado. [isClosedManifold] y calidad VALID exigen, a la vez y en
 * exacto: cada arista con dos usos opuestos, enlace de cada vértice en un solo
 * ciclo, ningún vértice distinto coincidente, volumen firmado positivo,
 * ninguna intersección fuera de lo compartido por ID y volumen del grupo igual
 * al de la unión calculada sin usar la B-rep. No habilita cantidades.
 */
data class Bim3WallSolidBody(
    val topologyGroupId: String,
    val componentIndex: Int,
    val contributingWallIds: List<BimWallId>,
    /**
     * B-rep exacta: su geometría es [Bim3Point3.exactXY]. Los consumidores de
     * coordenadas Double deben usar [doubleMesh].
     */
    internal val faces: List<Bim3SolidFace>,
    val undirectedEdgeCount: Int,
    /** La incidencia de aristas es doble y orientada; no certifica por sí sola el manifold 3D. */
    val hasClosedOrientedEdgeIncidence: Boolean,
    /** Cada enlace local de vértice forma un único ciclo. */
    val hasSingleCycleVertexLinks: Boolean,
    /** Orientación global según el volumen firmado de la frontera. */
    val volumeOrientation: Bim3VolumeOrientation,
    /** True solo si el cuerpo supera todas las comprobaciones descritas en la clase. */
    val isClosedManifold: Boolean,
    val quality: Bim3DerivationQuality,
    /** Identidades derivadas del cuerpo; vacías si no llegó a construirse su topología. */
    val topologyIds: Bim3BodyTopologyIds = Bim3BodyTopologyIds(),
    /** La proyección Double supera por sí sola las comprobaciones del cuerpo exacto. */
    val isDoubleProjectionUsable: Boolean = false
) {
    /** Caras utilizables como malla Double, o null si no hay una proyección válida. */
    fun doubleMesh(): List<Bim3SolidFace>? = faces.takeIf { isDoubleProjectionUsable }
}

/** IDs ordenados de la B-rep derivada; no se persisten y se regeneran por revisión. */
data class Bim3BodyTopologyIds(
    val vertexIds: List<Bim3VertexId> = emptyList(),
    val edgeIds: List<Bim3EdgeId> = emptyList(),
    val faceIds: List<Bim3FaceId> = emptyList()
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
 * particionadas. No habilita cantidades: verifica cierre, enlaces de vértice,
 * orientación y volumen y autointersecciones sobre la topología por IDs.
 *
 * Todos los vértices y aristas proceden del arreglo planar exacto del grupo, ya
 * subdividido; este kernel no interseca ni subdivide. La topología se construye
 * completa antes de publicarse: un fallo no deja un cuerpo parcial.
 */
object Bim3WallSolidKernel {
    /** Versión propia; forma parte de la identidad de la derivación junto a la del kernel planar. */
    const val ALGORITHM_VERSION: Int = 1

    /** Construye y verifica un cuerpo por componente; los grupos no VALID no reciben geometría. */
    fun derive(source: Bim3WallKernelResult): Bim3WallSolidKernelResult = derive(source) { it }

    /**
     * Igual que la derivación pública, pero permite a las pruebas del módulo
     * alterar las caras de cada cuerpo antes de construir su topología. Sirve
     * para demostrar que un parche defectuoso (unión en T, cara duplicada o
     * invertida) se rechaza con diagnóstico; no repara ni suelda nada.
     */
    internal fun derive(
        source: Bim3WallKernelResult,
        boundaryFault: (List<Bim3SolidFace>) -> List<Bim3SolidFace>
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
                val planar = refs.map {
                    requireNotNull(source.bands[it.bandIndex].cells[it.cellIndex].planarFaces) {
                        "La celda no procede del arreglo planar exacto."
                    }
                }
                val group = planar.first().group
                require(planar.all { it.group === group }) { "Un cuerpo mezcla arreglos planares." }
                val facesByBand = cellsByBand.mapValues { (bandIndex, bandRefs) ->
                    bandRefs.flatMapTo(sortedSetOf()) {
                        source.bands[bandIndex].cells[it.cellIndex].planarFaces!!.faces
                    }.toSet()
                }
                val bandIndices = facesByBand.keys.toList()
                for ((lowerIndex, upperIndex) in bandIndices.zipWithNext()) {
                    require(source.bands[lowerIndex].interval.topMm == source.bands[upperIndex].interval.bottomMm) {
                        "Un componente conectado contiene un salto vertical no adyacente."
                    }
                }
                val boundaryOrdinal = source.bands
                    .flatMap { listOf(it.interval.bottomMm, it.interval.topMm) }
                    .distinct().sorted().withIndex().associate { it.value to it.index }
                val faces = boundaryFault(
                    solidFaces(group, facesByBand, bandIndices.map { it to source.bands[it].interval }.toMap())
                )

                val scope = Bim3TopologyScope(
                    source.documentId, source.sourceRevision, source.algorithmVersion,
                    "$groupId#$componentIndex"
                )
                val topology = buildTopology(faces, scope, boundaryOrdinal)
                val registry = topology.registry
                val manifold = ManifoldCheck(
                    registry.hasClosedOrientedEdgeIncidence(),
                    registry.edges().size,
                    registry.hasSingleCycleVertexLinks()
                )
                val unsharedCoincidence = registry.hasUnsharedCoincidentVertices()
                val volumeOrientation = if (manifold.closed && manifold.vertexLinksClosed) validateVolumeOrientation(faces)
                    else Bim3VolumeOrientation.NOT_CHECKED
                val selfIntersections = if (
                    manifold.closed && manifold.vertexLinksClosed &&
                    volumeOrientation == Bim3VolumeOrientation.OUTWARD
                ) Bim3SelfIntersectionValidator.hasSelfIntersections(registry) else false
                // Volumen de la frontera frente a la suma de área por altura de las bandas.
                val volumeMatches = volumeOrientation != Bim3VolumeOrientation.OUTWARD ||
                    signedSixVolume(faces) == sixPrismVolume(source, group, facesByBand)
                val isManifold = manifold.closed && manifold.vertexLinksClosed &&
                    volumeOrientation == Bim3VolumeOrientation.OUTWARD && !selfIntersections &&
                    !unsharedCoincidence && volumeMatches
                val bodyQuality =
                    if (isManifold) Bim3DerivationQuality.VALID else Bim3DerivationQuality.INVALID
                val projectionUsable = bodyQuality != Bim3DerivationQuality.INVALID &&
                    isDoubleProjectionValid(faces, scope, boundaryOrdinal)
                if (bodyQuality != Bim3DerivationQuality.INVALID && !projectionUsable) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_DOUBLE_PROJECTION_DEGENERATE",
                        wallIds.map { it.value },
                        "El cuerpo exacto del grupo $groupId es coherente, pero su redondeo a Double se " +
                            "degenera o se cruza; no se ofrece como malla."
                    )
                }
                if (unsharedCoincidence) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_UNSHARED_COINCIDENT_VERTICES",
                        wallIds.map { it.value },
                        "El grupo $groupId tiene vértices distintos en una misma posición sin relación topológica; no se sueldan."
                    )
                }
                if (!volumeMatches) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_VOLUME_MISMATCH",
                        wallIds.map { it.value },
                        "El volumen de la frontera del grupo $groupId no coincide con el de sus bandas."
                    )
                }
                if (!manifold.closed) {
                    diagnostics += Bim3KernelDiagnostic(
                        "SOLID_BOUNDARY_NOT_MANIFOLD",
                        wallIds.map { it.value },
                        "La frontera del grupo $groupId no tiene incidencia doble y orientación coherente en todas sus aristas. " +
                            nonManifoldEdgeSummary(registry)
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
                }
                bodies += Bim3WallSolidBody(
                    groupId, componentIndex, wallIds, faces,
                    manifold.edgeCount, manifold.closed, manifold.vertexLinksClosed, volumeOrientation, isManifold, bodyQuality,
                    Bim3BodyTopologyIds(
                        registry.vertices().map { it.id }.sortedBy { it.value },
                        registry.edges().map { it.id }.sortedBy { it.value },
                        registry.faces().map { it.id }.sortedBy { it.value }
                    ),
                    projectionUsable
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
            } catch (failure: Bim3TopologyIdentityFailure) {
                diagnostics += Bim3KernelDiagnostic(
                    failure.code,
                    wallIds.map { it.value },
                    "El grupo $groupId no tiene una identidad topológica inequívoca: ${failure.message}"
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

        verifyGroupVolumes(source, bodies, diagnostics)
        diagnoseBodyContacts(source, bodies, diagnostics)

        // Un grupo sin unión no tiene cuerpos: la calidad de la partición también cuenta.
        val quality = (bodies.map { it.quality } + source.quality).maxBy { it.ordinal }
        return Bim3WallSolidKernelResult(
            source.documentId, source.sourceRevision, source.algorithmVersion,
            bodies.toList(), diagnostics.toList(), quality
        )
    }

    /**
     * Compara, por grupo, el volumen de las fronteras construidas con el de la
     * unión de perfiles de cada banda calculada por recorte convexo, que no
     * comparte caras, aristas ni recorrido con la B-rep.
     */
    private fun verifyGroupVolumes(
        source: Bim3WallKernelResult,
        bodies: MutableList<Bim3WallSolidBody>,
        diagnostics: MutableList<Bim3KernelDiagnostic>
    ) {
        for ((groupId, groupBodies) in bodies.groupBy { it.topologyGroupId }) {
            if (groupBodies.any { it.quality != Bim3DerivationQuality.VALID }) continue
            val expected = source.bands.fold(Bim3ExactGeometry.Rational.ZERO) { sum, band ->
                val cell = band.cells.firstOrNull { it.topologyGroupId == groupId } ?: return@fold sum
                sum + cell.planarFaces!!.bandUnionDoubleArea * height(band.interval) * THREE
            }
            val actual = groupBodies.fold(Bim3ExactGeometry.Rational.ZERO) { sum, body ->
                sum + signedSixVolume(body.faces)
            }
            if (actual == expected) continue
            diagnostics += Bim3KernelDiagnostic(
                "SOLID_VOLUME_MISMATCH",
                groupBodies.flatMap { it.contributingWallIds }.distinct().map { it.value }.sorted(),
                "El volumen de los cuerpos del grupo $groupId no coincide con el de la unión de sus muros."
            )
            bodies.replaceAll {
                if (it.topologyGroupId != groupId) it else it.copy(
                    quality = Bim3DerivationQuality.INVALID,
                    isClosedManifold = false, isDoubleProjectionUsable = false
                )
            }
        }
    }

    private val THREE = Bim3ExactGeometry.Rational.of(BigInteger.valueOf(3))

    private fun height(interval: Bim3ZBand) =
        Bim3ExactGeometry.Rational.of(interval.topMm) - Bim3ExactGeometry.Rational.of(interval.bottomMm)

    private fun sixPrismVolume(
        source: Bim3WallKernelResult,
        group: Bim3PlanarGroup,
        facesByBand: Map<Int, Set<Int>>
    ): Bim3ExactGeometry.Rational = facesByBand.entries.fold(Bim3ExactGeometry.Rational.ZERO) { sum, (band, faces) ->
        val height = height(source.bands[band].interval)
        val twiceArea = group.arrangement.doubleArea(faces.map { group.arrangement.faces[it] })
        sum + twiceArea * height * THREE
    }

    /** Repite las comprobaciones con las coordenadas redondeadas como únicas posiciones. */
    private fun isDoubleProjectionValid(
        faces: List<Bim3SolidFace>,
        scope: Bim3TopologyScope,
        boundaryOrdinal: Map<Double, Int>
    ): Boolean = try {
        fun rounded(loop: List<Bim3Point3>) = loop.map { Bim3Point3(it.xMm, it.yMm, it.zMm) }
        val projected = faces.map {
            it.copy(outerLoop = rounded(it.outerLoop), innerLoops = it.innerLoops.map(::rounded))
        }
        validateVolumeOrientation(projected) == Bim3VolumeOrientation.OUTWARD &&
            !Bim3SelfIntersectionValidator.hasSelfIntersections(
                buildTopology(projected, scope, boundaryOrdinal).registry
            )
    } catch (failure: IllegalArgumentException) {
        false
    } catch (failure: Bim3TopologyIdentityFailure) {
        false
    }

    /**
     * Informa los contactos entre cuerpos distintos. Por política aprobada, el
     * contacto de cara o arista es informativo: no crea conectividad ni cambia
     * la calidad. Un solape de volumen positivo invalida los cuerpos afectados.
     */
    private fun diagnoseBodyContacts(
        source: Bim3WallKernelResult,
        bodies: MutableList<Bim3WallSolidBody>,
        diagnostics: MutableList<Bim3KernelDiagnostic>
    ) {
        if (bodies.size < 2) return
        val material = try {
            bodies.map { body ->
                source.connectedComponents[body.componentIndex].cells.map { ref ->
                    val band = source.bands[ref.bandIndex]
                    val planar = requireNotNull(band.cells[ref.cellIndex].planarFaces)
                    Bim3BodyContacts.Prism(
                        band.interval.bottomMm, band.interval.topMm,
                        planar.faces.flatMap(planar.group::triangles)
                    )
                }
            }
        } catch (failure: IllegalArgumentException) {
            diagnostics += Bim3KernelDiagnostic(
                "SOLID_BODY_CONTACT_CHECK_FAILED",
                bodies.flatMap { it.contributingWallIds }.map { it.value }.distinct().sorted(),
                "No se pudieron comprobar los contactos entre cuerpos."
            )
            bodies.replaceAll {
                it.copy(
                    quality = Bim3DerivationQuality.INVALID,
                    isClosedManifold = false, isDoubleProjectionUsable = false
                )
            }
            return
        }
        for (i in bodies.indices) {
            for (j in i + 1 until bodies.size) {
                val kind = Bim3BodyContacts.classify(material[i], material[j]) ?: continue
                val code = when (kind) {
                    Bim3BodyContacts.Kind.VOLUME -> "SOLID_BODY_VOLUME_OVERLAP"
                    Bim3BodyContacts.Kind.FACE -> "SOLID_BODY_FACE_CONTACT"
                    Bim3BodyContacts.Kind.LINE_OR_POINT -> "SOLID_BODY_EDGE_CONTACT"
                }
                diagnostics += Bim3KernelDiagnostic(
                    code,
                    (bodies[i].contributingWallIds + bodies[j].contributingWallIds)
                        .map { it.value }.distinct().sorted(),
                    "Los cuerpos ${bodies[i].componentIndex} y ${bodies[j].componentIndex} " +
                        "se tocan sin topología compartida."
                )
                if (kind == Bim3BodyContacts.Kind.VOLUME) {
                    for (index in listOf(i, j)) {
                        bodies[index] = bodies[index].copy(
                            quality = Bim3DerivationQuality.INVALID,
                            isClosedManifold = false, isDoubleProjectionUsable = false
                        )
                    }
                }
            }
        }
    }

    private data class ManifoldCheck(
        val closed: Boolean,
        val edgeCount: Int,
        val vertexLinksClosed: Boolean
    )

    private class Bim3TopologyIdentityFailure(
        message: String,
        val code: String = "SOLID_TOPOLOGY_IDENTITY_INCONSISTENT"
    ) : RuntimeException(message)

    private class BuiltTopology(val registry: Bim3TopologyRegistry)

    /** Construye la B-rep topológica a partir de procedencia planar explícita. */
    private fun buildTopology(
        faces: List<Bim3SolidFace>,
        scope: Bim3TopologyScope,
        boundaryOrdinal: Map<Double, Int>
    ): BuiltTopology = try {
        val registry = Bim3TopologyRegistry(scope)
        val faceIds = HashSet<Bim3FaceId>()

        // La frontera Z se identifica por su ordinal entre las bandas, no por su cota.
        fun boundary(point: Bim3Point3): Int = boundaryOrdinal.getValue(point.zMm)

        fun canonicalPair(
            first: Bim3VertexId,
            second: Bim3VertexId
        ): Pair<Bim3VertexId, Bim3VertexId> =
            if (first.value <= second.value) first to second else second to first

        for (face in faces) {
            val usedPairs = HashSet<Pair<Bim3VertexId, Bim3VertexId>>()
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
                        Bim3VertexProvenance.PlanarJunction(explicitFeatures, "zb:${boundary(points[index])}")
                    } else {
                        Bim3VertexProvenance.BandBoundary(
                            explicitFeatures.single(), "zb:${boundary(points[index])}"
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
                    val first = boundary(points[index])
                    val second = boundary(points[(index + 1) % points.size])
                    val boundaryKey = if (first == second) "zb:$first"
                        else "zb-span:${minOf(first, second)}:${maxOf(first, second)}"
                    val provenance = Bim3EdgeProvenance.DerivedBoundary(
                        segmentFeatures[index].distinct().sorted(),
                        boundaryKey, pair.first.value, pair.second.value
                    )
                    val edge = registry.registerEdge(provenance, pair.first, pair.second)
                    require(usedPairs.add(pair)) {
                        "Una cara repite una arista entre los mismos vértices."
                    }
                    uses += Bim3OrientedEdgeUse(edge.id, startId == pair.first)
                }
                topologicalLoops += Bim3TopologicalLoop(uses)
            }

            val edgeKey = topologicalLoops.joinToString("/") { loop ->
                loop.uses.map { it.edgeId.value }.sorted().joinToString("") { "${it.length}:$it" }
            }
            val faceId = Bim3FaceId(scope.identity("face:${face.kind.name}:$edgeKey"))
            require(faceIds.add(faceId)) { "La derivación contiene caras duplicadas con la misma identidad." }
            registry.registerFace(Bim3TopologicalFace(faceId, face.kind, topologicalLoops))
        }
        BuiltTopology(registry)
    } catch (failure: IllegalArgumentException) {
        throw Bim3TopologyIdentityFailure(failure.message ?: "Registro topológico rechazado.")
    }


    /**
     * El signo del volumen orientado se calcula con determinantes triangulares
     * racionales sobre las posiciones exactas. Los huecos ya vienen orientados
     * en sentido opuesto al contorno exterior.
     */
    internal fun validateVolumeOrientation(faces: List<Bim3SolidFace>): Bim3VolumeOrientation {
        if (faces.any { face -> (listOf(face.outerLoop) + face.innerLoops).any { it.size < 3 } }) {
            return Bim3VolumeOrientation.DEGENERATE
        }
        return when (signedSixVolume(faces).signum()) {
            1 -> Bim3VolumeOrientation.OUTWARD
            -1 -> Bim3VolumeOrientation.INWARD
            else -> Bim3VolumeOrientation.DEGENERATE
        }
    }

    /** Seis veces el volumen firmado (mm³), por determinantes sobre posiciones exactas. */
    internal fun signedSixVolume(faces: List<Bim3SolidFace>): Bim3ExactGeometry.Rational {
        var total = Bim3ExactGeometry.Rational.ZERO
        for (face in faces) {
            for (loop in listOf(face.outerLoop) + face.innerLoops) {
                for (index in 1 until loop.lastIndex) {
                    val triangle = listOf(loop.first(), loop[index], loop[index + 1])
                    val z = triangle.map { BigDecimal.valueOf(it.zMm) }
                    val scale = z.maxOf { maxOf(it.scale(), 0) }
                    val (a, b, c) = triangle.mapIndexed { i, point ->
                        Bim3ExactGeometry.V3(
                            point.exactXY.x, point.exactXY.y,
                            z[i].setScale(scale).unscaledValue() * point.exactXY.w
                        )
                    }
                    val weight = triangle.fold(BigInteger.TEN.pow(scale)) { product, point ->
                        product * point.exactXY.w
                    }
                    total += Bim3ExactGeometry.Rational.of(a.dot(b.cross(c)), weight)
                }
            }
        }
        return total
    }

    /**
     * Caras de la frontera a partir del arreglo exacto: tapas, interfaces entre
     * bandas (diferencias de conjuntos de caras) y un cuadrilátero por arista de
     * contorno y banda. Todas comparten los vértices y aristas del arreglo.
     *
     * Rechaza el cuerpo si un vértice reúne muros que no comparten nodo BIM.
     */
    private fun solidFaces(
        group: Bim3PlanarGroup,
        facesByBand: Map<Int, Set<Int>>,
        intervals: Map<Int, Bim3ZBand>
    ): List<Bim3SolidFace> {
        val arrangement = group.arrangement
        val result = ArrayList<Bim3SolidFace>()

        fun requireConnected(loop: List<Int>, z: Double) {
            for (vertex in loop) {
                val present = arrangement.vertexFeatures[vertex].filter { group.reaches(it, z) }
                if (!group.explicitlyConnected(present)) {
                    val point = arrangement.points[vertex]
                    throw Bim3TopologyIdentityFailure(
                        "Contacto geométrico sin nodo compartido en (${point.xMm}, ${point.yMm}).",
                        "SOLID_CONTACT_WITHOUT_SHARED_IDENTITY"
                    )
                }
            }
        }
        fun edgeKeys(loop: List<Int>) = loop.indices.map {
            arrangement.edgeFeatures(loop[it], loop[(it + 1) % loop.size])
        }
        fun vertexKeys(loop: List<Int>) = loop.map { arrangement.vertexFeatures[it] }
        fun points(loop: List<Int>, z: Double) = loop.map {
            Bim3Point3(
                arrangement.points[it].xMm, arrangement.points[it].yMm, z, arrangement.exactPoint(it)
            )
        }

        fun horizontal(selected: Set<Int>, z: Double, kind: Bim3SolidFaceKind, positiveZ: Boolean) {
            for (polygon in arrangement.polygons(selected)) {
                fun oriented(loop: List<Int>) = if (positiveZ) loop else loop.reversed()
                val outer = oriented(polygon.outer)
                val holes = polygon.holes.map(::oriented)
                (holes + listOf(outer)).forEach { requireConnected(it, z) }
                result += Bim3SolidFace(
                    kind, points(outer, z), holes.map { points(it, z) },
                    edgeKeys(outer), holes.map(::edgeKeys),
                    vertexKeys(outer), holes.map(::vertexKeys)
                )
            }
        }

        val bands = facesByBand.keys.sorted()
        horizontal(
            facesByBand.getValue(bands.first()), intervals.getValue(bands.first()).bottomMm,
            Bim3SolidFaceKind.BOTTOM_CAP, positiveZ = false
        )
        horizontal(
            facesByBand.getValue(bands.last()), intervals.getValue(bands.last()).topMm,
            Bim3SolidFaceKind.TOP_CAP, positiveZ = true
        )
        for ((lower, upper) in bands.zipWithNext()) {
            val z = intervals.getValue(lower).topMm
            horizontal(
                facesByBand.getValue(lower) - facesByBand.getValue(upper), z,
                Bim3SolidFaceKind.HORIZONTAL_POSITIVE_Z, positiveZ = true
            )
            horizontal(
                facesByBand.getValue(upper) - facesByBand.getValue(lower), z,
                Bim3SolidFaceKind.HORIZONTAL_NEGATIVE_Z, positiveZ = false
            )
        }

        for (band in bands) {
            val interval = intervals.getValue(band)
            for (polygon in arrangement.polygons(facesByBand.getValue(band))) {
                (listOf(polygon.outer) + polygon.holes).forEachIndexed { ringIndex, loop ->
                    requireConnected(loop, interval.bottomMm)
                    requireConnected(loop, interval.topMm)
                    val kind = if (ringIndex == 0) Bim3SolidFaceKind.VERTICAL_OUTER
                        else Bim3SolidFaceKind.VERTICAL_INNER
                    for (index in loop.indices) {
                        val a = loop[index]
                        val b = loop[(index + 1) % loop.size]
                        val edge = arrangement.edgeFeatures(a, b)
                        val first = arrangement.vertexFeatures[a]
                        val second = arrangement.vertexFeatures[b]
                        result += Bim3SolidFace(
                            kind,
                            points(listOf(a, b), interval.bottomMm) + points(listOf(b, a), interval.topMm),
                            emptyList(),
                            listOf(edge, second, edge, first), emptyList(),
                            listOf(first, second, second, first), emptyList()
                        )
                    }
                }
            }
        }
        return result
    }

    /** Cuenta las aristas sin dos usos opuestos; diagnóstico, nunca reparación. */
    private fun nonManifoldEdgeSummary(registry: Bim3TopologyRegistry): String {
        val uses = registry.faces()
            .flatMap { face -> face.loops.flatMap { it.uses } }
            .groupBy({ it.edgeId }, { it.forward })
        val invalid = registry.edges().filter { edge ->
            val directions = uses[edge.id].orEmpty()
            directions.size != 2 || directions[0] == directions[1]
        }
        val sample = invalid.take(3).joinToString("; ") { edge ->
            "${registry.vertex(edge.startVertexId)?.point?.exactXY} -> " +
                "${registry.vertex(edge.endVertexId)?.point?.exactXY}"
        }
        return "Aristas no manifold=${invalid.size}; muestra=$sample"
    }
}
