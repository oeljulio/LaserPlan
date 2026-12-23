package com.personal.laserplan.geometry.bim

import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.operation.overlayng.OverlayNG
import org.locationtech.jts.operation.overlayng.OverlayNGRobust
import org.locationtech.jts.operation.valid.IsValidOp

/** Región física de planta; owner IDs identifican todos los muros que contribuyen a su interior. */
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
    val openings: List<BimOpening>,
    val spaces: List<BimPlanSpaceOutline>,
    val documentation: List<BimDocumentationItem>,
    val drafting: List<BimDraftingItem>
)

/** Fallo explícito de derivación; nunca devuelve geometría parcial como válida. */
data class BimProjectionFailure(val code: String, val message: String, val elementIds: List<String> = emptyList())

sealed interface BimProjectionOutcome {
    data class Success(val projection: BimPlanProjection) : BimProjectionOutcome
    data class Failure(val diagnostic: BimProjectionFailure) : BimProjectionOutcome
}

/**
 * Deriva planta desde el documento BIM. Los perfiles de muro se particionan
 * por conjuntos exactos de contribuyentes; el área física se contabiliza una
 * sola vez incluso cuando varios muros se solapan.
 *
 * JTS queda encapsulado aquí como implementación 2D. Se usa OverlayNGRobust
 * sin rejilla fija global y se valida cada resultado antes de publicarlo.
 */
object BimPlanProjector {
    const val ALGORITHM_VERSION: Int = 1
    private val factory = GeometryFactory()

    private data class Cell(val geometry: Geometry, val owners: Set<BimWallId>)

    fun project(document: BimDocument, levelId: BimLevelId): BimProjectionOutcome {
        if (document.level(levelId) == null) {
            return BimProjectionOutcome.Failure(
                BimProjectionFailure("PLAN_LEVEL_MISSING", "El nivel solicitado no existe.", listOf(levelId.value))
            )
        }
        return try {
            val profiles = document.walls()
                .filter { it.levelId == levelId }
                .sortedBy { it.id.value }
                .map { wall -> wall.id to profile(document, wall) }

            var cells = emptyList<Cell>()
            for ((wallId, profile) in profiles) {
                var remaining: Geometry = profile
                val next = ArrayList<Cell>()
                for (cell in cells) {
                    val intersection = overlay(cell.geometry, profile, OverlayNG.INTERSECTION)
                    val difference = overlay(cell.geometry, profile, OverlayNG.DIFFERENCE)
                    if (!intersection.isEmpty && intersection.area > 0.0) {
                        validatePolygonal(intersection, listOf(wallId.value))
                        next += Cell(intersection, cell.owners + wallId)
                    }
                    if (!difference.isEmpty && difference.area > 0.0) {
                        validatePolygonal(difference, cell.owners.map { it.value })
                        next += Cell(difference, cell.owners)
                    }
                    remaining = overlay(remaining, cell.geometry, OverlayNG.DIFFERENCE)
                }
                if (!remaining.isEmpty && remaining.area > 0.0) {
                    validatePolygonal(remaining, listOf(wallId.value))
                    next += Cell(remaining, setOf(wallId))
                }
                cells = next
            }

            val regions = cells.flatMap { cell ->
                polygons(cell.geometry).map { polygon ->
                    val normalized = polygon.copy() as Polygon
                    normalized.normalize()
                    BimPlanRegion(
                        outerRing = ring(normalized.exteriorRing.coordinates),
                        holes = (0 until normalized.numInteriorRing).map { index ->
                            ring(normalized.getInteriorRingN(index).coordinates)
                        },
                        contributingWallIds = cell.owners.sortedBy { it.value },
                        areaMm2 = normalized.area
                    )
                }
            }.sortedWith(
                compareBy<BimPlanRegion>({ it.contributingWallIds.joinToString("|") { id -> id.value } },
                    { it.outerRing.minOfOrNull(BimPoint2::xMm) ?: 0.0 },
                    { it.outerRing.minOfOrNull(BimPoint2::yMm) ?: 0.0 },
                    { it.areaMm2 })
            )

            val expectedUnion = if (profiles.isEmpty()) factory.createPolygon()
                else OverlayNGRobust.union(profiles.map { it.second })
            val actualUnion = if (cells.isEmpty()) factory.createPolygon()
                else OverlayNGRobust.union(cells.map { it.geometry })
            validatePolygonal(expectedUnion, emptyList())
            validatePolygonal(actualUnion, emptyList())
            if (!expectedUnion.equalsTopo(actualUnion)) {
                throw ProjectionException("La partición física no conserva la unión de perfiles.")
            }

            val spaces = document.spaces().filter { it.levelId == levelId }.sortedBy { it.id.value }.map { space ->
                val points = space.boundaryNodeIds.map { nodeId ->
                    document.node(nodeId)?.position
                        ?: throw ProjectionException("Falta un nodo del contorno del espacio " + space.id.value + ".")
                }
                val polygon = polygon(points)
                validatePolygonal(polygon, listOf(space.id.value))
                BimPlanSpaceOutline(space.id, points, polygon.area)
            }

            BimProjectionOutcome.Success(
                BimPlanProjection(
                    sourceDocumentId = document.id,
                    sourceRevision = document.revision,
                    levelId = levelId,
                    algorithmVersion = ALGORITHM_VERSION,
                    wallRegions = regions,
                    openings = document.openings().filter { document.wall(it.hostWallId)?.levelId == levelId },
                    spaces = spaces,
                    documentation = document.documentation().filter { it.levelId == levelId },
                    drafting = document.draftingItems().filter { it.levelId == levelId }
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

    private fun profile(document: BimDocument, wall: BimWall): Polygon {
        val points = document.wallFootprint(wall.id)
        return polygon(points)
    }

    private fun polygon(points: List<BimPoint2>): Polygon {
        if (points.size < 3) throw ProjectionException("Un contorno necesita al menos tres puntos.")
        val coordinates = points.map { Coordinate(it.xMm, it.yMm) }.toMutableList()
        coordinates += Coordinate(coordinates.first())
        val ring = factory.createLinearRing(coordinates.toTypedArray())
        val polygon = factory.createPolygon(ring)
        validatePolygonal(polygon, emptyList())
        return polygon
    }

    private fun overlay(left: Geometry, right: Geometry, operation: Int): Geometry =
        OverlayNGRobust.overlay(left, right, operation)

    private fun validatePolygonal(geometry: Geometry, ids: List<String>) {
        if (!geometry.isValid || !IsValidOp(geometry).isValid) {
            throw ProjectionException("JTS devolvió una geometría inválida para " + ids.joinToString(",") + ".")
        }
        if (!geometry.area.isFinite() || geometry.area < 0.0) {
            throw ProjectionException("La derivación produjo un área no finita o negativa.")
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

    private class ProjectionException(message: String) : IllegalStateException(message)
}
