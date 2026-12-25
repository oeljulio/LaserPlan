package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import java.util.Collections

/** Región física de planta con todos los muros que contribuyen a su interior. */
data class BimPlanRegion(
    val outerRing: List<BimPoint2>,
    val holes: List<List<BimPoint2>>,
    val contributingWallIds: List<BimWallId>,
    val areaMm2: Double
)

/** Contorno de un espacio proyectado desde sus nodos topológicos. */
data class BimPlanSpaceOutline(
    val spaceId: BimSpaceId,
    val boundary: List<BimPoint2>,
    val areaMm2: Double
)

/** Marca derivada de hueco sobre el eje anfitrión; conserva el estado explícito del alféizar. */
data class BimPlanOpeningMark(
    val openingId: BimOpeningId,
    val hostWallId: BimWallId,
    val type: BimOpeningType,
    val start: BimPoint2,
    val end: BimPoint2,
    val sillHeightMm: BimSillHeight
)

/**
 * Proyección de planta inmutable, identificada por la revisión de origen y
 * versión del algoritmo. No es un modelo editable ni se persiste.
 */
data class BimPlanProjection(
    val sourceDocumentId: BimDocumentId,
    val sourceRevision: Long,
    val levelId: BimLevelId,
    val algorithmVersion: Int,
    val wallRegions: List<BimPlanRegion>,
    val openings: List<BimPlanOpeningMark>,
    val spaces: List<BimPlanSpaceOutline>,
    val documentation: List<BimDocumentationItem>,
    val drafting: List<BimDraftingItem>
)

/** Fallo explícito de derivación; nunca devuelve geometría parcial como válida. */
data class BimProjectionFailure(val code: String, val message: String, val elementIds: List<String> = emptyList())

/** Resultado tipado de una derivación de planta. */
sealed interface BimProjectionOutcome {
    data class Success(val projection: BimPlanProjection) : BimProjectionOutcome
    data class Failure(val diagnostic: BimProjectionFailure) : BimProjectionOutcome
}

/**
 * Deriva planta desde el mismo arreglo planar exacto que utiliza el kernel BIM-3.
 * La partición por contribuyentes conserva procedencia, pero no introduce una
 * segunda construcción geométrica ni conecta grupos sin identidad compartida.
 *
 * Toda operación planar reside en geometry.jts; este contrato no expone tipos JTS.
 * Los huecos se publican como marcas semánticas 2D; el corte constructivo del
 * sólido anfitrión pertenece a BIM-3 y no se simula en esta fase.
 */
object BimPlanProjector {
    const val ALGORITHM_VERSION: Int = 2

    /** Proyecta un nivel concreto desde un snapshot validado. */
    fun project(document: BimDocument, levelId: BimLevelId): BimProjectionOutcome {
        if (document.level(levelId) == null) {
            return BimProjectionOutcome.Failure(
                BimProjectionFailure("PLAN_LEVEL_MISSING", "El nivel solicitado no existe.", listOf(levelId.value))
            )
        }
        return try {
            val profiles = Bim3WallKernel.planProfiles(document, levelId)
            val planarRegions = profiles.groupBy { it.planarGroup }.values
                .sortedBy { group -> group.minOf { it.wallId.value } }
                .flatMap(BimPlanarOverlayAdapter::partition)

            // Grupos topológicos distintos nunca se fusionan por mera coincidencia
            // XY. Si ocupan área común, la proyección no publica una unión falsa.
            for (firstIndex in planarRegions.indices) {
                val first = requireNotNull(planarRegions[firstIndex].planarFaces)
                for (secondIndex in firstIndex + 1 until planarRegions.size) {
                    val second = requireNotNull(planarRegions[secondIndex].planarFaces)
                    if (first.group !== second.group &&
                        BimPlanarOverlayAdapter.hasPositiveAreaOverlap(first, second)
                    ) {
                        throw IllegalStateException(
                            "Grupos topológicos distintos comparten área física en planta."
                        )
                    }
                }
            }
            val regions = planarRegions.map { region ->
                BimPlanRegion(
                    region.outerRing,
                    region.holes,
                    region.contributingWallIds,
                    region.areaMm2
                )
            }

            val spaces = document.spaces()
                .filter { it.levelId == levelId }
                .sortedBy { it.id.value }
                .map { space ->
                    val points = space.boundaryNodeIds.map { nodeId ->
                        document.node(nodeId)?.position
                            ?: throw IllegalStateException("Falta un nodo del contorno del espacio " + space.id.value + ".")
                    }
                    val area = BimPlanarOverlayAdapter.validateSimplePolygon(points)
                    BimPlanSpaceOutline(space.id, immutableList(points), area)
                }

            val openings = document.openings()
                .filter { document.wall(it.hostWallId)?.levelId == levelId }
                .sortedBy { it.id.value }
                .map { opening ->
                    val wall = document.wall(opening.hostWallId)
                        ?: throw IllegalStateException("Falta el muro anfitrión del hueco " + opening.id.value + ".")
                    val start = document.node(wall.startNodeId)?.position
                        ?: throw IllegalStateException("Falta el nodo inicial del muro anfitrión.")
                    val end = document.node(wall.endNodeId)?.position
                        ?: throw IllegalStateException("Falta el nodo final del muro anfitrión.")
                    val length = start.distanceTo(end)
                    if (!length.isFinite() || length <= 0.0) {
                        throw IllegalStateException("El eje del muro anfitrión no es válido.")
                    }
                    val ux = (end.xMm - start.xMm) / length
                    val uy = (end.yMm - start.yMm) / length
                    val from = opening.offsetFromStartMm
                    val to = from + opening.widthMm
                    BimPlanOpeningMark(
                        opening.id,
                        opening.hostWallId,
                        opening.type,
                        BimPoint2(start.xMm + ux * from, start.yMm + uy * from),
                        BimPoint2(start.xMm + ux * to, start.yMm + uy * to),
                        opening.sillHeightMm
                    )
                }

            BimProjectionOutcome.Success(
                BimPlanProjection(
                    sourceDocumentId = document.id,
                    sourceRevision = document.revision,
                    levelId = levelId,
                    algorithmVersion = ALGORITHM_VERSION,
                    wallRegions = immutableList(regions),
                    openings = immutableList(openings),
                    spaces = immutableList(spaces),
                    documentation = immutableList(document.documentation()
                        .filter { it.levelId == levelId }.sortedBy { it.id.value }),
                    drafting = immutableList(document.draftingItems()
                        .filter { it.levelId == levelId }.sortedBy { it.id.value })
                )
            )
        } catch (error: Exception) {
            BimProjectionOutcome.Failure(
                BimProjectionFailure(
                    code = "PLAN_DERIVATION_FAILED",
                    message = error.message ?: "No se pudo derivar la planta."
                )
            )
        }
    }

    private fun <T> immutableList(values: Collection<T>): List<T> =
        Collections.unmodifiableList(ArrayList(values))
}
