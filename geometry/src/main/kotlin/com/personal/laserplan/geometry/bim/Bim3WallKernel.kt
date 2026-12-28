package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import com.personal.laserplan.geometry.jts.Bim3ContactFailure
import java.math.BigDecimal

/** Intervalo vertical semiabierto de una derivación constructiva, en milímetros. */
data class Bim3ZBand(val bottomMm: Double, val topMm: Double) {
    init {
        require(bottomMm.isFinite() && topMm.isFinite() && bottomMm < topMm)
    }
}

/** Celda plana atribuida a los muros que realmente contribuyen en una banda Z. */
data class Bim3WallCell(
    val outerRing: List<BimPoint2>,
    val innerRings: List<List<BimPoint2>>,
    val contributingWallIds: List<BimWallId>,
    val areaMm2: Double,
    /** Grupo BIM derivado exclusivamente de nodos compartidos explícitos. */
    val topologyGroupId: String,
    /** Procedencia semántica de cada segmento del contorno planar. */
    val outerSegmentFeatureKeys: List<List<String>> = emptyList(),
    /** Procedencia semántica de cada segmento de los anillos interiores. */
    val innerSegmentFeatureKeys: List<List<List<String>>> = emptyList(),
    /** Nodos BIM fuente por feature, para autorizar coincidencias topológicas explícitas. */
    val featureSourceNodeIds: Map<String, List<String>> = emptyMap(),
    /** Caras del arreglo planar exacto; el kernel sólido construye solo desde ellas. */
    val planarFaces: Bim3PlanarFaces? = null,
    /** False si los anillos Double dejan de ser un polígono simple: no usarlos como geometría. */
    val isDoubleProjectionUsable: Boolean = true
)

/**
 * Prisma de un muro aislado, sin unir, cuando falla la unión de su grupo.
 *
 * Capa exclusivamente diagnóstica (visualización): no participa en cuerpos,
 * cantidades, picking, snapping ni edición.
 */
data class Bim3DiagnosticPrism(
    val topologyGroupId: String,
    val wallId: BimWallId,
    val interval: Bim3ZBand,
    val outerRing: List<BimPoint2>,
    val innerRings: List<List<BimPoint2>>
)

/** Referencia estable a una celda prismática dentro del resultado derivado. */
data class Bim3WallCellRef(val bandIndex: Int, val cellIndex: Int)

/** Componente conectado por caras de área positiva; aún no representa una B-rep cerrada. */
data class Bim3WallConnectedComponent(val cells: List<Bim3WallCellRef>)

/** Derivación inmutable de una banda; no forma parte del documento persistido. */
data class Bim3WallBand(
    val interval: Bim3ZBand,
    val cells: List<Bim3WallCell>,
    val partitionedMeasureMm3: Double
)

/** Diagnóstico de una limitación semántica que impide una cantidad completa. */
data class Bim3KernelDiagnostic(
    val code: String,
    val elementIds: List<String>,
    val message: String
)

/** Calidad de una derivación, de mejor a peor. DEGRADED e INVALID nunca alimentan cantidades. */
enum class Bim3DerivationQuality { VALID, DEGRADED, INVALID }

/** Calidad y códigos de diagnóstico de un grupo topológico. */
data class Bim3WallGroupQuality(
    val topologyGroupId: String,
    val quality: Bim3DerivationQuality,
    val diagnosticCodes: List<String>
)

/** Resultado ligado a la identidad y revisión exactas del documento de origen. */
data class Bim3WallKernelResult(
    val documentId: BimDocumentId,
    val sourceRevision: Long,
    val algorithmVersion: Int,
    val bands: List<Bim3WallBand>,
    val diagnostics: List<Bim3KernelDiagnostic>,
    /** Conectividad entre celdas prismáticas por caras de área positiva. */
    val connectedComponents: List<Bim3WallConnectedComponent>,
    /** Calidad de esta derivación síncrona; no sustituye al ciclo de vida de caché. */
    val quality: Bim3DerivationQuality,
    /** Calidad aislada por grupo topológico para no ocultar fallos independientes. */
    val groupQualities: List<Bim3WallGroupQuality>,
    /** Medida intermedia de partición; no es una cantidad BIM publicable. */
    val partitionedMeasureMm3: Double,
    /** Siempre false: ninguna cantidad BIM está habilitada en BIM-3 P2. */
    val isValidForQuantities: Boolean,
    /** Fallback visible de grupos sin unión; vacío si todas las particiones terminan. */
    val diagnosticPrisms: List<Bim3DiagnosticPrism> = emptyList()
)

/**
 * Primera derivación productiva del kernel BIM-3: perfiles de muros, huecos
 * anfitrionados y partición vertical exacta por cotas críticas.
 *
 * El kernel no cambia el documento, no crea conectividad por coordenadas y
 * no persiste perfiles/celdas. La partición usa el arreglo planar exacto de
 * cada grupo; JTS permanece encapsulado en el adaptador 2D.
 */
object Bim3WallKernel {
    const val ALGORITHM_VERSION: Int = 5

    /** Deriva bandas, celdas y componentes sin mutar el documento; determinista por IDs. */
    fun derive(document: BimDocument): Bim3WallKernelResult =
        derive(document, BimPlanarOverlayAdapter)

    /**
     * Perfiles exactos de planta agrupados por identidad topológica. La vista 2D
     * y el kernel constructivo comparten el mismo arreglo planar.
     */
    internal fun planProfiles(document: BimDocument, levelId: BimLevelId): List<BimJtsWallProfile> = com.personal.laserplan.geometry.Prof.t("kernel") { planProfiles0(document, levelId) }

    private fun planProfiles0(document: BimDocument, levelId: BimLevelId): List<BimJtsWallProfile> {
        val walls = document.walls().filter { it.levelId == levelId }.sortedBy { it.id.value }
        if (walls.isEmpty()) return emptyList()
        val topology = topologyGroups(walls)
        val groups = walls.groupBy { topology.getValue(it.id) }.mapValues { (_, members) ->
            Bim3PlanarGroup(members.map { wall ->
                val level = document.level(wall.levelId)
                    ?: throw IllegalStateException("Falta el nivel del muro ${wall.id.value}.")
                val base = BigDecimal.valueOf(level.elevationMm) + BigDecimal.valueOf(wall.baseOffsetMm)
                val top = base + BigDecimal.valueOf(wall.heightMm)
                planarWall(document, wall, emptyList(), Bim3ZBand(base.toDouble(), top.toDouble()))
            })
        }
        return walls.map { wall ->
            BimJtsWallProfile(
                wall.id,
                document.wallFootprint(wall.id),
                planarGroup = groups.getValue(topology.getValue(wall.id))
            )
        }
    }

    /** Sobrecarga interna para inyectar fallos deterministas en pruebas, sin estado global. */
    internal fun derive(
        document: BimDocument,
        overlay: Bim3PlanarOverlayOperations
    ): Bim3WallKernelResult {
        val walls = document.walls().sortedBy { it.id.value }
        val diagnostics = ArrayList<Bim3KernelDiagnostic>()
        if (walls.isEmpty()) {
            return Bim3WallKernelResult(
                document.id, document.revision, ALGORITHM_VERSION,
                emptyList(), emptyList(), emptyList(), Bim3DerivationQuality.VALID,
                emptyList(), 0.0, false
            )
        }

        val openingsByWall = document.openings().groupBy { it.hostWallId }
        val topologyGroupByWall = topologyGroups(walls)
        val groupQuality = topologyGroupByWall.values.distinct().associateWith {
            Bim3DerivationQuality.VALID
        }.toMutableMap()
        val groupDiagnosticCodes = topologyGroupByWall.values.distinct().associateWith {
            linkedSetOf<String>()
        }.toMutableMap()
        fun markGroup(groupId: String, quality: Bim3DerivationQuality, code: String) {
            val current = groupQuality[groupId] ?: Bim3DerivationQuality.INVALID
            if (quality.ordinal > current.ordinal) groupQuality[groupId] = quality
            groupDiagnosticCodes[groupId]?.add(code)
        }
        // Cada cota es el redondeo de la suma decimal exacta: dos cotas iguales en
        // decimal producen la misma frontera sea cual sea su descomposición.
        val boundaries = sortedMapOf<BigDecimal, LinkedHashSet<BimWallId>>()
        fun boundary(wallId: BimWallId, vararg terms: Double): Double {
            val exact = terms.fold(BigDecimal.ZERO) { sum, term -> sum + BigDecimal.valueOf(term) }
            boundaries.getOrPut(exact.stripTrailingZeros()) { LinkedHashSet() }.add(wallId)
            return exact.toDouble()
        }
        val wallSpans = HashMap<BimWallId, Bim3ZBand>()
        val openingSpans = HashMap<BimOpeningId, Bim3ZBand>()
        for (wall in walls) {
            val elevation = document.level(wall.levelId)!!.elevationMm
            val base = boundary(wall.id, elevation, wall.baseOffsetMm)
            val top = boundary(wall.id, elevation, wall.baseOffsetMm, wall.heightMm)
            require(base.isFinite() && top.isFinite() && base < top) {
                "Extensión vertical no válida para el muro ${wall.id.value}."
            }
            wallSpans[wall.id] = Bim3ZBand(base, top)
            for (opening in openingsByWall[wall.id].orEmpty()) {
                when (val sill = opening.sillHeightMm) {
                    BimSillHeight.Unset -> {
                        val code = "OPENING_SILL_UNSET"
                        markGroup(topologyGroupByWall.getValue(wall.id), Bim3DerivationQuality.DEGRADED, code)
                        diagnostics += Bim3KernelDiagnostic(
                            code,
                            listOf(opening.id.value, wall.id.value),
                            "El hueco heredado sin alféizar se conserva, pero no genera corte 3D."
                        )
                    }
                    is BimSillHeight.Defined -> {
                        openingSpans[opening.id] = Bim3ZBand(
                            boundary(wall.id, elevation, wall.baseOffsetMm, sill.valueMm),
                            boundary(wall.id, elevation, wall.baseOffsetMm, sill.valueMm, opening.heightMm)
                        )
                    }
                }
            }
        }
        boundaries.entries.groupBy { it.key.toDouble() }.filterValues { it.size > 1 }.forEach { (z, entries) ->
            val code = "Z_BOUNDARY_NOT_REPRESENTABLE"
            val ids = entries.flatMap { it.value }.distinct().sortedBy { it.value }
            ids.forEach { markGroup(topologyGroupByWall.getValue(it), Bim3DerivationQuality.INVALID, code) }
            diagnostics += Bim3KernelDiagnostic(
                code, ids.map { it.value }, "Cotas decimales distintas se confunden en Double cerca de $z mm."
            )
        }

        val planarGroups = walls.groupBy { topologyGroupByWall.getValue(it.id) }
            .mapValues { (_, groupWalls) ->
                Bim3PlanarGroup(groupWalls.map { wall ->
                    planarWall(
                        document, wall,
                        openingsByWall[wall.id].orEmpty()
                            .filter { it.sillHeightMm is BimSillHeight.Defined }
                            .map { it.id.value },
                        wallSpans.getValue(wall.id)
                    )
                })
            }

        val levels = boundaries.keys.map { it.toDouble() }.distinct()
        val bands = ArrayList<Bim3WallBand>()
        val prisms = ArrayList<Bim3DiagnosticPrism>()
        val occlusions = LinkedHashMap<BimOpeningId, Occlusion>()
        val diagnosedGroupOverlaps = LinkedHashSet<Triple<Int, String, String>>()
        for (index in 0 until levels.lastIndex) {
            val low = levels[index]
            val high = levels[index + 1]
            val profiles = walls.mapNotNull { wall ->
                val span = wallSpans.getValue(wall.id)
                if (span.bottomMm > low || span.topMm < high) return@mapNotNull null

                // Las fronteras de cada hueco son cotas críticas: solo se corta
                // una banda completamente contenida en el hueco.
                val cutouts = openingsByWall[wall.id].orEmpty().filter { opening ->
                    openingSpans[opening.id]?.let { it.bottomMm <= low && it.topMm >= high } == true
                }.sortedBy { it.id.value }
                BimJtsWallProfile(
                    wall.id, document.wallFootprint(wall.id),
                    cutouts.map { openingFootprint(document, wall, it) },
                    cutoutKeys = cutouts.map { it.id.value },
                    planarGroup = planarGroups.getValue(topologyGroupByWall.getValue(wall.id))
                )
            }
            if (profiles.isEmpty()) continue
            if (BigDecimal.valueOf(high) - BigDecimal.valueOf(low) < BigDecimal.ONE) {
                diagnostics += Bim3KernelDiagnostic(
                    "Z_BAND_BELOW_MIN_FEATURE",
                    profiles.map { it.wallId.value },
                    "La banda [$low,$high) mide menos de 1 mm; se conserva sin colapsar ni redondear."
                )
            }
            diagnoseOcclusions(profiles, occlusions)

            // Cada grupo BIM se particiona por separado. La superposición entre
            // grupos no crea una unión topológica ni una celda con propietarios mezclados.
            val cells = profiles.groupBy { topologyGroupByWall.getValue(it.wallId) }
                .toSortedMap()
                .flatMap { (groupId, groupProfiles) ->
                    try {
                        overlay.partition(groupProfiles).map { region ->
                            Bim3WallCell(
                                region.outerRing,
                                region.holes,
                                region.contributingWallIds,
                                region.areaMm2,
                                groupId,
                                region.outerSegmentFeatureKeys,
                                region.holeSegmentFeatureKeys,
                                region.featureSourceNodeIds,
                                region.planarFaces,
                                region.isDoubleProjectionUsable
                            )
                        }
                    } catch (failure: Bim3ContactFailure) {
                        // Contrato de identidad: un contacto no permitido invalida,
                        // sin fallback.
                        val code = "TOPOLOGY_CONTACT_WITHOUT_SHARED_IDENTITY"
                        markGroup(groupId, Bim3DerivationQuality.INVALID, code)
                        diagnostics += Bim3KernelDiagnostic(
                            code,
                            groupProfiles.map { it.wallId.value }.sorted(),
                            failure.message.orEmpty()
                        )
                        emptyList()
                    } catch (failure: Bim3OverlayFailure) {
                        val code = "OVERLAY_PARTITION_FAILED"
                        // Fallback del contrato §6.3: prismas sin unir solo si
                        // cada perfil se deriva por separado.
                        val fallback = individualPrisms(
                            document, groupId, Bim3ZBand(low, high), groupProfiles, overlay
                        )
                        prisms += fallback.orEmpty()
                        markGroup(
                            groupId,
                            if (fallback == null) Bim3DerivationQuality.INVALID
                            else Bim3DerivationQuality.DEGRADED,
                            code
                        )
                        diagnostics += Bim3KernelDiagnostic(
                            code,
                            groupProfiles.map { it.wallId.value }.sorted(),
                            "Falló la unión de este grupo; no se publican celdas ni cuerpos suyos. " +
                                (failure.message ?: "Sin detalle geométrico.")
                        )
                        emptyList()
                    }
                }
            diagnoseDisconnectedGroupOverlaps(
                bands.size, cells, diagnostics, diagnosedGroupOverlaps,
                groupQuality, groupDiagnosticCodes, overlay
            )
            val bandVolume = cells.sumOf { it.areaMm2 } * (high - low)
            require(bandVolume.isFinite() && bandVolume >= 0.0) {
                "Volumen no finito en banda [$low,$high)."
            }
            bands += Bim3WallBand(Bim3ZBand(low, high), cells, bandVolume)
        }

        val connectedComponents = findConnectedComponents(bands, overlay) { groupId ->
            markGroup(groupId, Bim3DerivationQuality.INVALID, "OVERLAY_CONNECTIVITY_CHECK_FAILED")
            val affectedWallIds = bands.flatMap { it.cells }
                .filter { it.topologyGroupId == groupId }
                .flatMap { it.contributingWallIds }
                .distinct().sortedBy { it.value }.map { it.value }
            diagnostics += Bim3KernelDiagnostic(
                "OVERLAY_CONNECTIVITY_CHECK_FAILED",
                affectedWallIds,
                "Falló la comprobación de conectividad del grupo $groupId; se omiten sus componentes."
            )
        }
        for ((openingId, occlusion) in occlusions) {
            if (occlusion.occluders.isEmpty()) continue
            diagnostics += Bim3KernelDiagnostic(
                if (occlusion.alwaysFull) "OPENING_FULLY_OCCLUDED" else "OPENING_PARTIALLY_OCCLUDED",
                listOf(openingId.value, occlusion.host.value) +
                    occlusion.occluders.map { it.value }.sorted(),
                "Otros muros conservan geometría dentro del hueco; el hueco no los recorta."
            )
        }
        val totalVolume = bands.sumOf { it.partitionedMeasureMm3 }
        val groupQualities = groupQuality.entries.sortedBy { it.key }.map { (groupId, quality) ->
            Bim3WallGroupQuality(groupId, quality, groupDiagnosticCodes.getValue(groupId).toList().sorted())
        }
        val overallQuality = when {
            groupQualities.any { it.quality == Bim3DerivationQuality.INVALID } -> Bim3DerivationQuality.INVALID
            groupQualities.any { it.quality == Bim3DerivationQuality.DEGRADED } -> Bim3DerivationQuality.DEGRADED
            else -> Bim3DerivationQuality.VALID
        }
        return Bim3WallKernelResult(
            document.id,
            document.revision,
            ALGORITHM_VERSION,
            bands.toList(),
            diagnostics.toList(),
            connectedComponents,
            overallQuality,
            groupQualities,
            totalVolume,
            false,
            prisms.toList()
        )
    }

    /**
     * Los grupos topológicos se forman solo por referencias explícitas al mismo nodo.
     * La coincidencia geométrica de perfiles nunca crea conectividad BIM.
     */
    internal fun topologyGroups(walls: List<BimWall>): Map<BimWallId, String> {
        val parent = IntArray(walls.size) { it }
        fun root(value: Int): Int {
            var current = value
            while (parent[current] != current) {
                parent[current] = parent[parent[current]]
                current = parent[current]
            }
            return current
        }
        fun join(first: Int, second: Int) {
            val a = root(first)
            val b = root(second)
            if (a != b) parent[maxOf(a, b)] = minOf(a, b)
        }

        val firstWallByNode = HashMap<BimNodeId, Int>()
        for ((index, wall) in walls.withIndex()) {
            for (nodeId in listOf(wall.startNodeId, wall.endNodeId)) {
                val previous = firstWallByNode.putIfAbsent(nodeId, index)
                if (previous != null) join(index, previous)
            }
        }
        return walls.indices.groupBy(::root).values.flatMap { indices ->
            val groupId = indices.map { walls[it].id.value }.minOrNull()!!
            indices.map { walls[it].id to groupId }
        }.toMap()
    }

    private fun Bim3WallCell.planar(): Bim3PlanarFaces =
        requireNotNull(planarFaces) { "La celda no procede del arreglo planar exacto." }

    private class Occlusion(val host: BimWallId) {
        val occluders = LinkedHashSet<BimWallId>()
        /** Todas las bandas del hueco vistas hasta ahora quedaron totalmente ocupadas. */
        var alwaysFull = true
    }

    /**
     * Un hueco solo recorta a su anfitrión. Mide en exacto, en la banda, qué
     * parte de su planta siguen ocupando otros muros, del grupo que sean.
     */
    private fun diagnoseOcclusions(
        profiles: List<BimJtsWallProfile>,
        occlusions: MutableMap<BimOpeningId, Occlusion>
    ) {
        for (host in profiles) {
            for (key in host.cutoutKeys) {
                val cutout = host.planarGroup!!.cutout(host.wallId, key)
                var free = listOf(cutout)
                val occlusion = occlusions.getOrPut(BimOpeningId(key)) { Occlusion(host.wallId) }
                for (other in profiles) {
                    if (other.wallId == host.wallId) continue
                    val material = other.planarGroup!!.material(other.wallId, other.cutoutKeys)
                    if (Bim3ConvexArea.doubleArea(Bim3ConvexArea.subtract(listOf(cutout), material)) !=
                        cutout.doubleArea()
                    ) {
                        occlusion.occluders += other.wallId
                        free = Bim3ConvexArea.subtract(free, material)
                    }
                }
                if (free.isNotEmpty()) occlusion.alwaysFull = false
            }
        }
    }

    /** Prismas sin unir de un grupo, o null si algún perfil tampoco se puede derivar solo. */
    private fun individualPrisms(
        document: BimDocument,
        groupId: String,
        interval: Bim3ZBand,
        profiles: List<BimJtsWallProfile>,
        overlay: Bim3PlanarOverlayOperations
    ): List<Bim3DiagnosticPrism>? = try {
        profiles.flatMap { profile ->
            val wall = document.wall(profile.wallId)!!
            val alone = Bim3PlanarGroup(listOf(planarWall(document, wall, profile.cutoutKeys, interval)))
            overlay.partition(listOf(profile.copy(planarGroup = alone))).map {
                Bim3DiagnosticPrism(groupId, wall.id, interval, it.outerRing, it.holes)
            }
        }
    } catch (failure: Bim3OverlayFailure) {
        null
    }

    private fun planarWall(
        document: BimDocument,
        wall: BimWall,
        openingKeys: List<String>,
        span: Bim3ZBand
    ) = Bim3PlanarWall(
        wall.id,
        document.node(wall.startNodeId)!!.position,
        document.node(wall.endNodeId)!!.position,
        wall.thicknessMm,
        wall.startNodeId.value, wall.endNodeId.value,
        span.bottomMm, span.topMm,
        openingExtents = document.openings().filter { it.hostWallId == wall.id }
            .map { it.offsetFromStartMm to it.offsetFromStartMm + it.widthMm },
        runId = wall.runId,
        startThroughRunId = document.node(wall.startNodeId)!!.throughRunId,
        endThroughRunId = document.node(wall.endNodeId)!!.throughRunId,
        openings = openingKeys.sorted().map { key ->
            val opening = document.opening(BimOpeningId(key))!!
            Triple(
                key, opening.offsetFromStartMm,
                (BigDecimal.valueOf(opening.offsetFromStartMm) + BigDecimal.valueOf(opening.widthMm)).toDouble()
            )
        }
    )

    /** Informa solapes de área positiva entre grupos BIM que no comparten topología. */
    private fun diagnoseDisconnectedGroupOverlaps(
        bandIndex: Int,
        cells: List<Bim3WallCell>,
        diagnostics: MutableList<Bim3KernelDiagnostic>,
        diagnosedPairs: MutableSet<Triple<Int, String, String>>,
        groupQuality: MutableMap<String, Bim3DerivationQuality>,
        groupDiagnosticCodes: Map<String, MutableSet<String>>,
        overlay: Bim3PlanarOverlayOperations
    ) {
        for (firstIndex in cells.indices) {
            val first = cells[firstIndex]
            for (secondIndex in firstIndex + 1 until cells.size) {
                val second = cells[secondIndex]
                if (first.topologyGroupId == second.topologyGroupId) continue
                val groupIds = listOf(first.topologyGroupId, second.topologyGroupId).sorted()
                val key = Triple(bandIndex, groupIds[0], groupIds[1])
                if (key in diagnosedPairs) continue
                val overlaps = try {
                    overlay.hasPositiveAreaOverlap(first.planar(), second.planar())
                } catch (failure: Bim3OverlayFailure) {
                    diagnosedPairs += key
                    for (groupId in groupIds) {
                        groupQuality[groupId] = Bim3DerivationQuality.INVALID
                        groupDiagnosticCodes[groupId]?.add("OVERLAY_GROUP_OVERLAP_CHECK_FAILED")
                    }
                    diagnostics += Bim3KernelDiagnostic(
                        "OVERLAY_GROUP_OVERLAP_CHECK_FAILED",
                        (first.contributingWallIds + second.contributingWallIds)
                            .distinct().sortedBy { it.value }.map { it.value },
                        "Falló la comprobación de solape entre los grupos $groupIds; ambos quedan INVALID."
                    )
                    null
                }
                if (overlaps == true) {
                    diagnosedPairs += key
                    for (groupId in groupIds) {
                        groupQuality[groupId] = Bim3DerivationQuality.INVALID
                        groupDiagnosticCodes[groupId]?.add("DISCONNECTED_GROUP_OVERLAP")
                    }
                    diagnostics += Bim3KernelDiagnostic(
                        "DISCONNECTED_GROUP_OVERLAP",
                        (first.contributingWallIds + second.contributingWallIds)
                            .distinct().sortedBy { it.value }.map { it.value },
                        "Dos grupos BIM sin conexión topológica comparten área física en la banda $bandIndex."
                    )
                }
            }
        }
    }

    /**
     * Calcula componentes independientemente por grupo. Un fallo de overlay
     * invalida solo ese grupo y descarta sus componentes incompletos.
     */
    private fun findConnectedComponents(
        bands: List<Bim3WallBand>,
        overlay: Bim3PlanarOverlayOperations,
        onGroupFailure: (String) -> Unit
    ): List<Bim3WallConnectedComponent> {
        val groupIds = bands.flatMap { it.cells }
            .map { it.topologyGroupId }.distinct().sorted()
        val result = ArrayList<Bim3WallConnectedComponent>()

        for (groupId in groupIds) {
            val refs = bands.flatMapIndexed { bandIndex, band ->
                band.cells.indices
                    .filter { band.cells[it].topologyGroupId == groupId }
                    .map { Bim3WallCellRef(bandIndex, it) }
            }
            if (refs.isEmpty()) continue

            val parent = IntArray(refs.size) { it }
            fun root(value: Int): Int {
                var current = value
                while (parent[current] != current) {
                    parent[current] = parent[parent[current]]
                    current = parent[current]
                }
                return current
            }
            fun join(first: Int, second: Int) {
                val a = root(first)
                val b = root(second)
                if (a != b) parent[maxOf(a, b)] = minOf(a, b)
            }

            var failed = false
            pairLoop@ for (firstIndex in refs.indices) {
                val firstRef = refs[firstIndex]
                val firstBand = bands[firstRef.bandIndex]
                val firstCell = firstBand.cells[firstRef.cellIndex]
                for (secondIndex in firstIndex + 1 until refs.size) {
                    val secondRef = refs[secondIndex]
                    val secondBand = bands[secondRef.bandIndex]
                    val secondCell = secondBand.cells[secondRef.cellIndex]
                    val connected = try {
                        when {
                            firstRef.bandIndex == secondRef.bandIndex ->
                                overlay.hasPositiveLengthBoundaryIntersection(
                                    firstCell.planar(), secondCell.planar()
                                )
                            firstBand.interval.topMm == secondBand.interval.bottomMm ||
                                secondBand.interval.topMm == firstBand.interval.bottomMm ->
                                overlay.hasPositiveAreaOverlap(firstCell.planar(), secondCell.planar())
                            else -> false
                        }
                    } catch (failure: Bim3OverlayFailure) {
                        failed = true
                        break@pairLoop
                    }
                    if (connected) join(firstIndex, secondIndex)
                }
            }
            if (failed) {
                onGroupFailure(groupId)
                continue
            }
            result += refs.indices.groupBy(::root).values
                .map { indices -> Bim3WallConnectedComponent(indices.map(refs::get)) }
        }

        return result.sortedWith(
            compareBy<Bim3WallConnectedComponent> { it.cells.first().bandIndex }
                .thenBy { it.cells.first().cellIndex }
        )
    }

    /** Rectángulo local del hueco, extruido a través del espesor del anfitrión. */
    private fun openingFootprint(
        document: BimDocument,
        wall: BimWall,
        opening: BimOpening
    ): List<BimPoint2> {
        val start = document.node(wall.startNodeId)!!.position
        val end = document.node(wall.endNodeId)!!.position
        val length = start.distanceTo(end)
        val ux = (end.xMm - start.xMm) / length
        val uy = (end.yMm - start.yMm) / length
        val nx = -uy * wall.thicknessMm / 2.0
        val ny = ux * wall.thicknessMm / 2.0
        val x0 = start.xMm + ux * opening.offsetFromStartMm
        val y0 = start.yMm + uy * opening.offsetFromStartMm
        val x1 = start.xMm + ux * (opening.offsetFromStartMm + opening.widthMm)
        val y1 = start.yMm + uy * (opening.offsetFromStartMm + opening.widthMm)
        return listOf(
            BimPoint2(x0 + nx, y0 + ny),
            BimPoint2(x1 + nx, y1 + ny),
            BimPoint2(x1 - nx, y1 - ny),
            BimPoint2(x0 - nx, y0 - ny)
        )
    }
}
