package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter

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
    val areaMm2: Double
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

/** Resultado ligado a la identidad y revisión exactas del documento de origen. */
data class Bim3WallKernelResult(
    val documentId: BimDocumentId,
    val sourceRevision: Long,
    val algorithmVersion: Int,
    val bands: List<Bim3WallBand>,
    val diagnostics: List<Bim3KernelDiagnostic>,
    /** Conectividad entre celdas prismáticas por caras de área positiva. */
    val connectedComponents: List<Bim3WallConnectedComponent>,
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

    fun derive(document: BimDocument): Bim3WallKernelResult {
        val walls = document.walls().sortedBy { it.id.value }
        val diagnostics = ArrayList<Bim3KernelDiagnostic>()
        if (walls.isEmpty()) {
            return Bim3WallKernelResult(
                document.id, document.revision, ALGORITHM_VERSION,
                emptyList(), emptyList(), emptyList(), 0.0, false
            )
        }

        val openingsByWall = document.openings().groupBy { it.hostWallId }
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
                    BimSillHeight.Unset -> diagnostics += Bim3KernelDiagnostic(
                        "OPENING_SILL_UNSET",
                        listOf(opening.id.value, wall.id.value),
                        "El hueco heredado sin alféizar se conserva, pero no genera corte 3D."
                    )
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

        val levels = criticalZ.toList()
        val bands = ArrayList<Bim3WallBand>()
        val diagnosedOcclusions = LinkedHashSet<Pair<BimOpeningId, BimWallId>>()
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
                    openingFootprint(document, wall, opening)
                }
                BimJtsWallProfile(wall.id, document.wallFootprint(wall.id), cutouts)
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
                        if (BimPlanarOverlayAdapter.hasPositiveAreaIntersection(cutout, otherProfile)) {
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

            val regions = BimPlanarOverlayAdapter.partition(profiles)
            val cells = regions.map { region ->
                Bim3WallCell(
                    region.outerRing,
                    region.holes,
                    region.contributingWallIds,
                    region.areaMm2
                )
            }
            val bandVolume = cells.sumOf { it.areaMm2 } * (high - low)
            require(bandVolume.isFinite() && bandVolume >= 0.0) {
                "Volumen no finito en banda [$low,$high)."
            }
            bands += Bim3WallBand(Bim3ZBand(low, high), cells, bandVolume)
        }

        val connectedComponents = findConnectedComponents(bands)
        val totalVolume = bands.sumOf { it.partitionedMeasureMm3 }
        return Bim3WallKernelResult(
            document.id,
            document.revision,
            ALGORITHM_VERSION,
            bands.toList(),
            diagnostics.toList(),
            connectedComponents,
            totalVolume,
            false
        )
    }

    /**
     * Agrupa prismas solo cuando comparten una cara de área positiva:
     * frontera lineal dentro de una banda y solape XY entre bandas contiguas.
     * Contactos puntuales o por arista no crean conectividad volumétrica.
     */
    private fun findConnectedComponents(bands: List<Bim3WallBand>): List<Bim3WallConnectedComponent> {
        val refs = bands.flatMapIndexed { bandIndex, band ->
            band.cells.indices.map { cellIndex -> Bim3WallCellRef(bandIndex, cellIndex) }
        }
        if (refs.isEmpty()) return emptyList()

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

        for (firstIndex in refs.indices) {
            val firstRef = refs[firstIndex]
            val firstBand = bands[firstRef.bandIndex]
            val firstCell = firstBand.cells[firstRef.cellIndex]
            for (secondIndex in firstIndex + 1 until refs.size) {
                val secondRef = refs[secondIndex]
                val secondBand = bands[secondRef.bandIndex]
                val secondCell = secondBand.cells[secondRef.cellIndex]
                val connected = when {
                    firstRef.bandIndex == secondRef.bandIndex ->
                        BimPlanarOverlayAdapter.hasPositiveLengthBoundaryIntersection(
                            firstCell.outerRing, firstCell.innerRings,
                            secondCell.outerRing, secondCell.innerRings
                        )
                    firstBand.interval.topMm == secondBand.interval.bottomMm ||
                        secondBand.interval.topMm == firstBand.interval.bottomMm ->
                        BimPlanarOverlayAdapter.intersectionArea(
                            firstCell.outerRing, firstCell.innerRings,
                            secondCell.outerRing, secondCell.innerRings
                        ) > 0.0
                    else -> false
                }
                if (connected) join(firstIndex, secondIndex)
            }
        }

        return refs.indices.groupBy(::root).values
            .map { indices -> Bim3WallConnectedComponent(indices.map(refs::get)) }
            .sortedWith(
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
