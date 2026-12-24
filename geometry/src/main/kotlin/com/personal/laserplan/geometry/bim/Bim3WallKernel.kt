package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.Bim3OverlayFailure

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
    val planarFaces: Bim3PlanarFaces? = null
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

enum class Bim3DerivationQuality { VALID, DEGRADED, INVALID }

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
    /** Siempre false hasta validar cuerpos/superficies cerrados y su conectividad. */
    val isValidForQuantities: Boolean
)

/**
 * Primera derivación productiva del kernel BIM-3: perfiles de muros, huecos
 * anfitrionados y partición vertical exacta por cotas críticas.
 *
 * El kernel no cambia el documento, no crea conectividad por coordenadas y
 * no persiste perfiles/celdas. JTS permanece encapsulado en el adaptador 2D.
 */
object Bim3WallKernel {
    const val ALGORITHM_VERSION: Int = 1

    fun derive(document: BimDocument): Bim3WallKernelResult =
        derive(document, BimPlanarOverlayAdapter)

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
        val criticalZ = sortedSetOf<Double>()
        for (wall in walls) {
            val base = document.wallBaseZMm(wall.id)
            val top = base + wall.heightMm
            require(base.isFinite() && top.isFinite() && base < top) {
                "Extensión vertical no válida para el muro ${wall.id.value}."
            }
            criticalZ += base
            criticalZ += top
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
                        val bottom = base + sill.valueMm
                        val openingTop = bottom + opening.heightMm
                        require(bottom.isFinite() && openingTop.isFinite()) {
                            "Cotas no finitas en el hueco ${opening.id.value}."
                        }
                        criticalZ += bottom
                        criticalZ += openingTop
                    }
                }
            }
        }

        val planarGroups = walls.groupBy { topologyGroupByWall.getValue(it.id) }
            .mapValues { (_, groupWalls) ->
                Bim3PlanarGroup(groupWalls.map { wall ->
                    val base = document.wallBaseZMm(wall.id)
                    Bim3PlanarWall(
                        wall.id,
                        document.node(wall.startNodeId)!!.position,
                        document.node(wall.endNodeId)!!.position,
                        wall.thicknessMm,
                        wall.startNodeId.value, wall.endNodeId.value,
                        base, base + wall.heightMm,
                        openingsByWall[wall.id].orEmpty()
                            .filter { it.sillHeightMm is BimSillHeight.Defined }
                            .map {
                                Triple(it.id.value, it.offsetFromStartMm, it.offsetFromStartMm + it.widthMm)
                            }
                            .sortedBy { it.first }
                    )
                })
            }

        val levels = criticalZ.toList()
        val bands = ArrayList<Bim3WallBand>()
        val diagnosedOcclusions = LinkedHashSet<Pair<BimOpeningId, BimWallId>>()
        val diagnosedGroupOverlaps = LinkedHashSet<Triple<Int, String, String>>()
        for (index in 0 until levels.lastIndex) {
            val low = levels[index]
            val high = levels[index + 1]
            if (low >= high) continue
            val profiles = walls.mapNotNull { wall ->
                val base = document.wallBaseZMm(wall.id)
                val top = base + wall.heightMm
                if (base > low || top < high) return@mapNotNull null

                val cutouts = openingsByWall[wall.id].orEmpty().mapNotNull { opening ->
                    val sill = opening.sillHeightMm as? BimSillHeight.Defined ?: return@mapNotNull null
                    val openingBottom = base + sill.valueMm
                    val openingTop = openingBottom + opening.heightMm
                    // Las fronteras de cada hueco están incluidas en criticalZ:
                    // solo se corta una banda completamente contenida en el hueco.
                    if (openingBottom > low || openingTop < high) return@mapNotNull null
                    opening.id.value to openingFootprint(document, wall, opening)
                }.sortedBy { it.first }
                BimJtsWallProfile(
                    wall.id, document.wallFootprint(wall.id), cutouts.map { it.second },
                    trackProvenance = true,
                    sourceNodeIds = listOf(wall.startNodeId.value, wall.endNodeId.value).sorted(),
                    cutoutKeys = cutouts.map { it.first },
                    planarGroup = planarGroups.getValue(topologyGroupByWall.getValue(wall.id))
                )
            }
            if (profiles.isEmpty()) continue

            // Un hueco solo recorta su anfitrión. Si otro muro ocupa materialmente
            // esa región en la misma banda Z, se conserva y se diagnostica la oclusión.
            for (host in walls) {
                val hostBase = document.wallBaseZMm(host.id)
                for (opening in openingsByWall[host.id].orEmpty()) {
                    val sill = opening.sillHeightMm as? BimSillHeight.Defined ?: continue
                    val openingBottom = hostBase + sill.valueMm
                    val openingTop = openingBottom + opening.heightMm
                    if (openingBottom > low || openingTop < high) continue
                    val cutout = openingFootprint(document, host, opening)
                    for (otherProfile in profiles) {
                        if (otherProfile.wallId == host.id) continue
                        val key = opening.id to otherProfile.wallId
                        if (key in diagnosedOcclusions) continue
                        val occluded = try {
                            overlay.hasPositiveAreaIntersection(cutout, otherProfile)
                        } catch (failure: Bim3OverlayFailure) {
                            val code = "OVERLAY_OCCLUSION_CHECK_FAILED"
                            markGroup(topologyGroupByWall.getValue(host.id), Bim3DerivationQuality.INVALID, code)
                            markGroup(topologyGroupByWall.getValue(otherProfile.wallId), Bim3DerivationQuality.INVALID, code)
                            diagnostics += Bim3KernelDiagnostic(
                                code,
                                listOf(opening.id.value, host.id.value, otherProfile.wallId.value),
                                "Falló la comprobación geométrica de oclusión; los grupos afectados no son consumibles."
                            )
                            false
                        }
                        if (occluded) {
                            diagnosedOcclusions += key
                            diagnostics += Bim3KernelDiagnostic(
                                "OPENING_OCCLUDED",
                                listOf(opening.id.value, host.id.value, otherProfile.wallId.value),
                                "Otro muro conserva geometría dentro del hueco; el hueco no lo recorta."
                            )
                        }
                    }
                }
            }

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
                                region.planarFaces
                            )
                        }
                    } catch (failure: Bim3OverlayFailure) {
                        val code = "OVERLAY_PARTITION_FAILED"
                        markGroup(groupId, Bim3DerivationQuality.INVALID, code)
                        diagnostics += Bim3KernelDiagnostic(
                            code,
                            groupProfiles.map { it.wallId.value }.sorted(),
                            "Falló la partición de este grupo; se omite su geometría y no se aplica fallback no verificado. " +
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
            false
        )
    }

    /**
     * Los grupos topológicos se forman solo por referencias explícitas al mismo nodo.
     * La coincidencia geométrica de perfiles nunca crea conectividad BIM.
     */
    private fun topologyGroups(walls: List<BimWall>): Map<BimWallId, String> {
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
