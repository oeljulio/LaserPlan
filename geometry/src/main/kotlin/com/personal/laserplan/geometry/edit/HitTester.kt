package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionResolver
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallJoinGeometry
import com.personal.laserplan.geometry.WallJoinResolver
import com.personal.laserplan.geometry.WallJoinResult
import com.personal.laserplan.geometry.WallOpeningElement

/**
 * Probador de golpes puro para selección de elementos.
 *
 * Devuelve [GeometryHit] para no depender de los tipos de presentación.
 * Todas las distancias y tolerancias se expresan en milímetros.
 */
object HitTester {

    /**
     * Comprueba si un punto está cerca de un vértice.
     */
    fun hitVertex(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Vertex? {
        val snapshot = model.snapshot()
        val vertices = snapshot.values
            .filterIsInstance<VertexElement>()

        val candidates = vertices.filter {
            it.position.distanceTo(point) <= toleranceMm
        }

        val nearest = candidates.minWithOrNull(
            compareBy<VertexElement>(
                { it.position.distanceTo(point) },
                { it.id.value }
            )
        ) ?: return null

        return GeometryHit.Vertex(nearest.id)
    }

    /**
     * Comprueba si un punto está dentro o cerca de una pared usando la misma
     * geometría derivada RAW_UNION que consume el renderizado.
     *
     * Si [joinResult] se proporciona, se usa exactamente ese resultado; si no,
     * se resuelve la unión del snapshot actual. En caso de fallo se usa el
     * fallback determinista incluido en [WallJoinResult.Failure].
     *
     * En fronteras o regiones ambiguas se prefiere coincidencia exacta y, si
     * varias paredes cumplen, se desempata por ID estable. Para proximidad se
     * elige la distancia mínima al contorno y, a igualdad, el ID menor.
     */
    fun hitWall(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double,
        joinResult: WallJoinResult? = null
    ): GeometryHit.Wall? {
        val snapshot = model.snapshot()
        val walls = snapshot.values
            .filterIsInstance<WallElement>()
            .sortedBy { it.id.value }
        val result = joinResult ?: WallJoinResolver.resolve(snapshot)
        val joinGeometry: WallJoinGeometry = when (result) {
            is WallJoinResult.Success -> result.geometry
            is WallJoinResult.Failure -> result.fallback
        }

        // 1. Coincidencia exacta en la región propietaria (incluye borde).
        for (wall in walls) {
            val outline = joinGeometry.outlineFor(wall.id)
            if (outline != null && outline.polygons.isNotEmpty()) {
                if (outline.contains(point)) return GeometryHit.Wall(wall.id)
            } else if (outline == null) {
                // Pared sin geometría derivada (p. ej. oculta): conservar el
                // criterio histórico de distancia al eje.
                val distance = PlanGeometry.distancePointToSegment(point, wall.axis)
                if (distance <= wall.thicknessMm / 2.0) {
                    return GeometryHit.Wall(wall.id)
                }
            }
        }

        // 2. Proximidad al contorno del propietario o al eje si no hay contorno.
        var bestWallId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (wall in walls) {
            val outline = joinGeometry.outlineFor(wall.id)
            val distance = if (outline != null && outline.polygons.isNotEmpty()) {
                outline.distanceToBoundary(point)
            } else if (outline == null) {
                PlanGeometry.distancePointToSegment(point, wall.axis) - wall.thicknessMm / 2.0
            } else {
                Double.POSITIVE_INFINITY
            }
            if (distance <= toleranceMm &&
                (distance < bestDistance ||
                    (distance == bestDistance && bestWallId != null && wall.id.value < bestWallId.value))
            ) {
                bestDistance = distance
                bestWallId = wall.id
            }
        }
        return bestWallId?.let { GeometryHit.Wall(it) }
    }

    /**
     * Comprueba si un punto está dentro o cerca de un círculo no topológico.
     * Se devuelve el más cercano (menor distancia al borde) con desempate por
     * ID para mantener determinismo.
     */
    fun hitCircle(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Circle? {
        val snapshot = model.snapshot()
        val circles = snapshot.values
            .filterIsInstance<CircleElement>()
            .filter { it.center.distanceTo(point) <= it.radiusMm + toleranceMm }
        val nearest = circles.minWithOrNull(
            compareBy<CircleElement>(
                { kotlin.math.abs(it.center.distanceTo(point) - it.radiusMm) },
                { it.id.value }
            )
        ) ?: return null
        return GeometryHit.Circle(nearest.id)
    }

    /**
     * Comprueba si un punto está cerca de un segmento geométrico independiente.
     */
    fun hitSegment(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Segment? {
        val snapshot = model.snapshot()
        val segments = snapshot.values
            .filterIsInstance<SegmentElement>()
            .filter { PlanGeometry.distancePointToSegment(point, it.segment) <= toleranceMm }
        val nearest = segments.minWithOrNull(
            compareBy<SegmentElement>(
                { PlanGeometry.distancePointToSegment(point, it.segment) },
                { it.id.value }
            )
        ) ?: return null
        return GeometryHit.Segment(nearest.id)
    }

    /**
     * Comprueba si un punto está dentro o cerca de un rectángulo geométrico
     * independiente.
     */
    fun hitRectangle(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Rectangle? {
        val snapshot = model.snapshot()
        val rectangles = snapshot.values
            .filterIsInstance<RectangleElement>()
            .filter { rectangle ->
                point.x >= rectangle.minX - toleranceMm &&
                    point.x <= rectangle.maxX + toleranceMm &&
                    point.y >= rectangle.minY - toleranceMm &&
                    point.y <= rectangle.maxY + toleranceMm
            }
            .sortedWith(
                compareBy<RectangleElement>(
                    { it.id.value }
                )
            )
        val hit = rectangles.firstOrNull() ?: return null
        return GeometryHit.Rectangle(hit.id)
    }

    /**
     * Comprueba si un punto está cerca de un hueco.
     * La distancia se mide al placement del hueco.
     */
    fun hitOpening(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Opening? {
        val snapshot = model.snapshot()
        val openings = snapshot.values
            .filterIsInstance<WallOpeningElement>()
            .sortedBy { it.id.value }

        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY
        for (opening in openings) {
            val dist = PlanGeometry.distancePointToSegment(point, opening.placement)
            if (dist <= toleranceMm &&
                (dist < bestDistance ||
                    (dist == bestDistance && bestId != null && opening.id.value < bestId.value))
            ) {
                bestDistance = dist
                bestId = opening.id
            }
        }

        return bestId?.let { GeometryHit.Opening(it) }
    }

    /**
     * Comprueba si un punto está cerca de una cota (línea de medición).
     *
     * La distancia se mide a la línea de cota (lineStart→lineEnd) o a sus
     * extensiones. Se elige la cota con menor distancia; en empate, el ID menor.
     */
    fun hitDimension(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Dimension? {
        val snapshot = model.snapshot()
        val dimensions = snapshot.values.filterIsInstance<DimensionElement>()

        val resolutions = dimensions.map { dim ->
            dim to DimensionResolver.resolveDimension(dim, snapshot)
        }

        var bestId: GeometryId? = null
        var bestDistance = Double.POSITIVE_INFINITY

        for ((dimension, resolution) in resolutions) {
            if (resolution.status != DimensionResolutionStatus.OK) continue

            val lineStart = resolution.lineStart ?: continue
            val lineEnd = resolution.lineEnd ?: continue

            // Distance to the dimension line
            val dist = PlanGeometry.distancePointToSegment(point, Segment(lineStart, lineEnd))

            if (dist <= toleranceMm &&
                (dist < bestDistance ||
                    (dist == bestDistance && bestId != null && dimension.id.value < bestId.value))
            ) {
                bestDistance = dist
                bestId = dimension.id
            }
        }

        return bestId?.let { GeometryHit.Dimension(it) }
    }

    /**
     * Comprueba si un punto está dentro de una habitación.
     */
    fun hitRoom(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Room? {
        val snapshot = model.snapshot()
        val rooms = snapshot.values.filterIsInstance<RoomElement>()

        for (room in rooms) {
            if (isWithinPolygon(room.outline, point, toleranceMm)) {
                return GeometryHit.Room(room.id)
            }
        }

        return null
    }

    /**
     * Comprueba si un punto está dentro de un polígono (ray casting).
     * Incluye puntos en el borde con tolerancia.
     */
    private fun isWithinPolygon(polygon: List<Point2D>, point: Point2D, toleranceMm: Double): Boolean {
        val n = polygon.size
        // Primero verificar si está cerca del borde
        for (i in 0 until n) {
            val a = polygon[i]
            val b = polygon[(i + 1) % n]
            val dist = PlanGeometry.distancePointToSegment(point, Segment(a, b))
            if (dist <= toleranceMm) return true
        }

        // Ray casting para puntos interior
        var inside = false
        var j = n - 1
        for (i in 0 until n) {
            val pi = polygon[i]
            val pj = polygon[j]
            val intersects = (pi.y > point.y) != (pj.y > point.y) &&
                point.x < (pj.x - pi.x) * (point.y - pi.y) / (pj.y - pi.y) + pi.x
            if (intersects) inside = !inside
            j = i
        }
        return inside
    }

    /**
     * Prueba de golpe con prioridad: vértice > hueco > dimensión > pared > círculo > rectángulo > segmento > habitación.
     *
     * La tolerancia es obligatoria para que la capa de presentación decida
     * explícitamente su valor (mm derivados de la interacción).
     */
    fun hit(
        model: GeometryModel,
        world: Point2D,
        toleranceMm: Double,
        joinResult: WallJoinResult? = null
    ): GeometryHit {
        // Prioridad vértice
        hitVertex(model, world, toleranceMm)?.let { return it }

        // Prioridad hueco
        hitOpening(model, world, toleranceMm)?.let { return it }

        // Prioridad dimensión
        hitDimension(model, world, toleranceMm)?.let { return it }

        // Prioridad pared
        hitWall(model, world, toleranceMm, joinResult)?.let { return it }

        // Prioridad círculo (elemento no topológico visible)
        hitCircle(model, world, toleranceMm)?.let { return it }

        // Prioridad rectángulo y segmento geométricos independientes
        hitRectangle(model, world, toleranceMm)?.let { return it }
        hitSegment(model, world, toleranceMm)?.let { return it }

        // Prioridad habitación
        hitRoom(model, world, toleranceMm)?.let { return it }

        return GeometryHit.None
    }
}
