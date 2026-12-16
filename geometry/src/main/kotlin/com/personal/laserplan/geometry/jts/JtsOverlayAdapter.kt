package com.personal.laserplan.geometry.jts

import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryTolerances
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.WallJoinDiagnosticCode
import com.personal.laserplan.geometry.WallPolygon
import org.locationtech.jts.geom.Coordinate
import org.locationtech.jts.geom.Envelope
import org.locationtech.jts.geom.Geometry
import org.locationtech.jts.geom.GeometryCollection
import org.locationtech.jts.geom.GeometryFactory
import org.locationtech.jts.geom.LinearRing
import org.locationtech.jts.geom.Polygon
import org.locationtech.jts.geom.PrecisionModel
import org.locationtech.jts.operation.overlayng.OverlayNG
import org.locationtech.jts.operation.overlayng.OverlayNGRobust
import org.locationtech.jts.operation.overlayng.UnaryUnionNG
import org.locationtech.jts.operation.valid.IsValidOp
import org.locationtech.jts.precision.GeometryPrecisionReducer
import kotlin.math.abs
import kotlin.math.max

/**
 * Adaptador interno de JTS para el motor RAW_UNION de `:geometry`.
 *
 * Ningún tipo de JTS sale de este archivo/paquete: la API pública usa
 * únicamente `Point2D`, `GeometryId`, `WallPolygon` y diagnósticos del dominio.
 * Todo el control de precisión, errores y validez geométrica se concentra aquí.
 */
internal data class OverlayBoundaryRing(
    val points: List<Point2D>,
    val isHole: Boolean
)

internal data class OverlayResult(
    val owners: Map<GeometryId, List<WallPolygon>>,
    val boundaryRings: List<OverlayBoundaryRing>,
    val unionAreaMm2: Double,
    val ownerAreaSumMm2: Double
)

internal sealed interface OverlayOutcome {
    data class Success(val result: OverlayResult) : OverlayOutcome
    data class Failure(
        val code: WallJoinDiagnosticCode,
        val message: String
    ) : OverlayOutcome
}

internal object JtsOverlayAdapter {

    private val factory = GeometryFactory()

    private const val PARTITION_REL_EPS = 1e-9
    private const val PARTITION_ABS_EPS = 1e-3

    fun resolve(
        orderedProfiles: List<Pair<GeometryId, List<Point2D>>>,
        precisionGridMm: Double?,
        fillerProfiles: Map<GeometryId, List<List<Point2D>>> = emptyMap()
    ): OverlayOutcome {
        if (orderedProfiles.isEmpty()) {
            return OverlayOutcome.Success(
                OverlayResult(emptyMap(), emptyList(), 0.0, 0.0)
            )
        }
        return try {
            val precisionModel = precisionModelOrNull(precisionGridMm)
            val profiles = LinkedHashMap<GeometryId, Geometry>()
            for ((id, points) in orderedProfiles) {
                val polygon = toJtsPolygon(points) ?: return OverlayOutcome.Failure(
                    WallJoinDiagnosticCode.INVALID_INPUT,
                    "Perfil de pared inválido para ${id.value}"
                )
                val preparedParts = ArrayList<Geometry>()
                val basePrepared = if (precisionModel != null) {
                    GeometryPrecisionReducer.reduce(polygon, precisionModel)
                } else {
                    polygon
                }
                if (!basePrepared.isEmpty && !isValid(basePrepared)) {
                    return OverlayOutcome.Failure(
                        WallJoinDiagnosticCode.INVALID_INPUT,
                        "Perfil de pared inválido para ${id.value} tras aplicar precisión"
                    )
                }
                preparedParts.add(basePrepared)
                for (filler in fillerProfiles[id].orEmpty()) {
                    val fillerPolygon = toJtsPolygon(filler)
                        ?: return OverlayOutcome.Failure(
                            WallJoinDiagnosticCode.INVALID_INPUT,
                            "Perfil de pared inválido para ${id.value}"
                        )
                    val fillerPrepared = if (precisionModel != null) {
                        GeometryPrecisionReducer.reduce(fillerPolygon, precisionModel)
                    } else {
                        fillerPolygon
                    }
                    if (!fillerPrepared.isEmpty && !isValid(fillerPrepared)) {
                        return OverlayOutcome.Failure(
                            WallJoinDiagnosticCode.INVALID_INPUT,
                            "Perfil de pared inválido para ${id.value} tras aplicar precisión"
                        )
                    }
                    preparedParts.add(fillerPrepared)
                }
                val prepared = if (preparedParts.size == 1) {
                    preparedParts[0]
                } else {
                    unionGeometry(preparedParts, precisionModel)
                }
                if (!prepared.isEmpty && !isValid(prepared)) {
                    return OverlayOutcome.Failure(
                        WallJoinDiagnosticCode.INVALID_INPUT,
                        "Perfil de pared inválido para ${id.value} tras aplicar precisión"
                    )
                }
                profiles[id] = prepared
            }

            val unionInput = profiles.entries
                .sortedBy { it.key.value }
                .map { it.value }
            val union = unionGeometry(unionInput, precisionModel)
            if (!union.isEmpty && !isValid(union)) {
                return OverlayOutcome.Failure(
                    WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY,
                    "La geometría de unión producida no es válida"
                )
            }

            // Atribución localizada: cada propietario es su perfil menos la unión
            // de perfiles de mayor orden cuyo envelope intersecta. Es equivalente
            // a la diferencia secuencial global y evita overlays innecesarios.
            // Con rejilla fija, el redondeo de la unión y de las diferencias
            // puede separar ligeramente el perfil de la frontera de la unión en
            // aristas casi coincidentes (p. ej. rellenos triangulares de un
            // vértice de tres paredes). Reconciliar cada perfil con la unión
            // mediante la misma rejilla antes de repartirlo garantiza que los
            // propietarios sean disjuntos y cubran exactamente la unión, sin
            // relajar la validación de partición.
            val claims = ArrayList<Pair<Geometry, Envelope>>()
            val owners = LinkedHashMap<GeometryId, List<WallPolygon>>()
            for ((id, _) in orderedProfiles) {
                val profile = profiles[id] ?: continue
                val domain = if (precisionModel == null) {
                    profile
                } else {
                    val rawClipped = overlay(profile, union, OverlayNG.INTERSECTION, precisionModel)
                        ?: return OverlayOutcome.Failure(
                            WallJoinDiagnosticCode.OVERLAY_FAILED,
                            "Fallo de overlay al recortar la pared ${id.value} a la unión"
                        )
                    val clipped = polygonalOnly(rawClipped)
                    if (!clipped.isEmpty && !isValid(clipped)) {
                        return OverlayOutcome.Failure(
                            WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY,
                            "La región de ${id.value} recortada a la unión no es válida"
                        )
                    }
                    if (clipped.isEmpty) {
                        owners[id] = emptyList()
                        continue
                    }
                    clipped
                }
                val profileEnvelope = domain.envelopeInternal
                val higher = claims
                    .filter { it.second.intersects(profileEnvelope) }
                    .map { it.first }
                val ownerGeometry = if (higher.isEmpty()) {
                    domain
                } else {
                    val claim = unionGeometry(higher, precisionModel)
                    if (!claim.isEmpty && !isValid(claim)) {
                        return OverlayOutcome.Failure(
                            WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY,
                            "La reclamación de mayor prioridad no es válida para ${id.value}"
                        )
                    }
                    overlay(domain, claim, OverlayNG.DIFFERENCE, precisionModel)
                        ?: return OverlayOutcome.Failure(
                            WallJoinDiagnosticCode.OVERLAY_FAILED,
                            "Fallo de overlay al atribuir la pared ${id.value}"
                        )
                }
                if (!ownerGeometry.isEmpty && !isValid(ownerGeometry)) {
                    return OverlayOutcome.Failure(
                        WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY,
                        "La región propietaria de ${id.value} no es válida"
                    )
                }
                val polygons = fromJtsGeometry(ownerGeometry)
                if (polygons.isEmpty() && !ownerGeometry.isEmpty) {
                    return OverlayOutcome.Failure(
                        WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY,
                        "La región propietaria de ${id.value} no es poligonal"
                    )
                }
                owners[id] = polygons
                claims.add(domain to Envelope(profileEnvelope))
            }

            val ownerAreaSum = owners.values.sumOf { polygons ->
                polygons.sumOf { it.areaMm2() }
            }
            val unionArea = union.area
            val tolerance = max(PARTITION_ABS_EPS, abs(unionArea) * PARTITION_REL_EPS)
            if (abs(ownerAreaSum - unionArea) > tolerance) {
                return OverlayOutcome.Failure(
                    WallJoinDiagnosticCode.INVALID_OUTPUT_GEOMETRY,
                    "La partición de propietarios no coincide con el área de unión " +
                        "(propietarios=$ownerAreaSum, unión=$unionArea)"
                )
            }

            val rings = boundaryRings(union)
            OverlayOutcome.Success(
                OverlayResult(
                    owners = owners,
                    boundaryRings = rings,
                    unionAreaMm2 = unionArea,
                    ownerAreaSumMm2 = ownerAreaSum
                )
            )
        } catch (e: Exception) {
            OverlayOutcome.Failure(
                WallJoinDiagnosticCode.OVERLAY_FAILED,
                "Fallo de overlay JTS: ${e.message ?: e::class.simpleName}"
            )
        }
    }

    fun intersectionArea(
        region: List<WallPolygon>,
        footprint: List<Point2D>,
        precisionGridMm: Double?
    ): Double? {
        if (region.isEmpty()) return 0.0
        return try {
            val precisionModel = precisionModelOrNull(precisionGridMm)
            val regionGeometry = toJtsGeometry(region) ?: return null
            val footprintGeometry = toJtsPolygon(footprint) ?: return null
            val intersection = overlay(
                regionGeometry,
                footprintGeometry,
                OverlayNG.INTERSECTION,
                precisionModel
            ) ?: return null
            if (!intersection.isEmpty && !isValid(intersection)) return null
            intersection.area
        } catch (e: Exception) {
            null
        }
    }

    private fun precisionModelOrNull(gridMm: Double?): PrecisionModel? {
        if (gridMm == null) return null
        return PrecisionModel(1.0 / gridMm)
    }

    private fun unionGeometry(
        geometries: List<Geometry>,
        precisionModel: PrecisionModel?
    ): Geometry {
        if (geometries.isEmpty()) return factory.createPolygon()
        if (geometries.size == 1) return geometries[0]
        return if (precisionModel == null) {
            OverlayNGRobust.union(geometries)
        } else {
            UnaryUnionNG.union(geometries, precisionModel)
        }
    }

    private fun overlay(
        a: Geometry,
        b: Geometry,
        opCode: Int,
        precisionModel: PrecisionModel?
    ): Geometry? {
        return if (precisionModel == null) {
            OverlayNGRobust.overlay(a, b, opCode)
        } else {
            OverlayNG.overlay(a, b, opCode, precisionModel)
        }
    }

    private fun isValid(geometry: Geometry): Boolean =
        try {
            IsValidOp(geometry).isValid
        } catch (e: Exception) {
            false
        }

    private fun toJtsGeometry(region: List<WallPolygon>): Geometry? {
        if (region.isEmpty()) return factory.createPolygon()
        val polygons = ArrayList<Polygon>(region.size)
        for (poly in region) {
            val jts = toJtsPolygon(poly) ?: return null
            polygons.add(jts)
        }
        return if (polygons.size == 1) {
            polygons[0]
        } else {
            factory.createMultiPolygon(polygons.toTypedArray())
        }
    }

    private fun toJtsPolygon(points: List<Point2D>): Polygon? {
        val normalized = normalizeRing(points, wantCounterClockwise = true) ?: return null
        return try {
            factory.createPolygon(ringFrom(normalized))
        } catch (e: Exception) {
            null
        }
    }

    private fun toJtsPolygon(polygon: WallPolygon): Polygon? {
        val shellPoints = normalizeRing(polygon.exterior, wantCounterClockwise = true) ?: return null
        val shell = ringFrom(shellPoints)
        val holes = ArrayList<LinearRing>(polygon.holes.size)
        for (hole in polygon.holes) {
            val normalized = normalizeRing(hole, wantCounterClockwise = false) ?: return null
            holes.add(ringFrom(normalized))
        }
        return try {
            factory.createPolygon(shell, holes.toTypedArray())
        } catch (e: Exception) {
            null
        }
    }

    private fun ringFrom(points: List<Point2D>): LinearRing {
        val closed = ArrayList<Coordinate>(points.size + 1)
        for (p in points) closed.add(Coordinate(p.x, p.y))
        closed.add(Coordinate(points[0].x, points[0].y))
        return factory.createLinearRing(closed.toTypedArray())
    }

    private fun fromJtsGeometry(geometry: Geometry): List<WallPolygon> {
        val polygons = ArrayList<Polygon>()
        collectPolygons(geometry, polygons)
        val result = ArrayList<WallPolygon>(polygons.size)
        for (polygon in polygons) {
            if (polygon.isEmpty) continue
            val shell = normalizeRing(
                coordinatesToPoints(polygon.exteriorRing.coordinates),
                wantCounterClockwise = true
            ) ?: continue
            val holes = ArrayList<List<Point2D>>()
            for (i in 0 until polygon.numInteriorRing) {
                val hole = normalizeRing(
                    coordinatesToPoints(polygon.getInteriorRingN(i).coordinates),
                    wantCounterClockwise = false
                )
                if (hole != null) holes.add(hole)
            }
            result.add(WallPolygon(shell, holes))
        }
        return result.sortedWith(
            compareBy<WallPolygon>(
                { it.exterior.minOf { p -> p.x } },
                { it.exterior.minOf { p -> p.y } },
                { it.exterior.size },
                { it.exterior.joinToString(";") { p -> "${p.x}:${p.y}" } }
            )
        )
    }

    private fun collectPolygons(geometry: Geometry, out: MutableList<Polygon>) {
        when (geometry) {
            is Polygon -> if (!geometry.isEmpty) out.add(geometry)
            is GeometryCollection -> {
                for (i in 0 until geometry.numGeometries) {
                    collectPolygons(geometry.getGeometryN(i), out)
                }
            }
        }
    }

    private fun polygonalOnly(geometry: Geometry): Geometry {
        val polygons = ArrayList<Polygon>()
        collectPolygons(geometry, polygons)
        return when {
            polygons.isEmpty() -> factory.createPolygon()
            polygons.size == 1 -> polygons[0]
            else -> factory.createMultiPolygon(polygons.toTypedArray())
        }
    }

    private fun boundaryRings(geometry: Geometry): List<OverlayBoundaryRing> {
        val polygons = ArrayList<Polygon>()
        collectPolygons(geometry, polygons)
        val rings = ArrayList<OverlayBoundaryRing>()
        for (polygon in polygons) {
            val shell = normalizeRing(
                coordinatesToPoints(polygon.exteriorRing.coordinates),
                wantCounterClockwise = true
            )
            if (shell != null) rings.add(OverlayBoundaryRing(shell, isHole = false))
            for (i in 0 until polygon.numInteriorRing) {
                val hole = normalizeRing(
                    coordinatesToPoints(polygon.getInteriorRingN(i).coordinates),
                    wantCounterClockwise = false
                )
                if (hole != null) rings.add(OverlayBoundaryRing(hole, isHole = true))
            }
        }
        return rings.sortedWith(
            compareBy<OverlayBoundaryRing>(
                { it.isHole },
                { it.points.minOf { p -> p.x } },
                { it.points.minOf { p -> p.y } },
                { it.points.size },
                { it.points.joinToString(";") { p -> "${p.x}:${p.y}" } }
            )
        )
    }

    private fun coordinatesToPoints(coords: Array<Coordinate>): List<Point2D> =
        coords.map { Point2D(it.x, it.y) }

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
        if (points.size >= 2 &&
            points.first().distanceTo(points.last()) <= GeometryTolerances.OUTLINE_EPSILON
        ) {
            points.removeAt(points.lastIndex)
        }
        if (points.size < 3) return null
        val signed = signedDoubleArea(points)
        if (abs(signed) <= GeometryTolerances.OUTLINE_EPSILON) return null
        val isCcw = signed > 0.0
        return if (isCcw == wantCounterClockwise) points.toList() else points.reversed()
    }

    private fun signedDoubleArea(points: List<Point2D>): Double {
        var sum = 0.0
        for (i in points.indices) {
            val j = (i + 1) % points.size
            sum += points[i].x * points[j].y - points[j].x * points[i].y
        }
        return sum
    }
}
