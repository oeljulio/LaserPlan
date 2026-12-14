package com.personal.laserplan.editor

import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallOpeningElement

/**
 * Probador de golpes para selección de elementos.
 */
object HitTester {

    /**
     * Probable distancia tolerancia para detección de vértice.
     */
    private const val VERTEX_TOLERANCE_FACTOR = 5.0

    /**
     * Comprueba si un punto está cerca de un vértice.
     */
    fun hitVertex(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): Selection.Vertex? {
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

        return Selection.Vertex(nearest.id)
    }

    /**
     * Comprueba si un punto está cerca de una pared (a lo largo del eje).
     * La distancia se mide al eje de la pared, no al contorno completo.
     */
    fun hitWall(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): Selection.Wall? {
        val snapshot = model.snapshot()
        val walls = snapshot.values.filterIsInstance<WallElement>()

        for (wall in walls) {
            val dist = distancePointToSegment(point, wall.axis)
            if (dist <= wall.thicknessMm / 2.0 + toleranceMm) {
                return Selection.Wall(wall.id)
            }
        }

        return null
    }

    /**
     * Comprueba si un punto está cerca de un hueco.
     * La distancia se mide al placement del hueco.
     */
    fun hitOpening(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): Selection.Opening? {
        val snapshot = model.snapshot()
        val openings = snapshot.values.filterIsInstance<WallOpeningElement>()

        for (opening in openings) {
            val dist = distancePointToSegment(point, opening.placement)
            if (dist <= toleranceMm) {
                return Selection.Opening(opening.id)
            }
        }

        return null
    }

    /**
     * Comprueba si un punto está dentro de una habitación.
     */
    fun hitRoom(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): Selection.Room? {
        val snapshot = model.snapshot()
        val rooms = snapshot.values.filterIsInstance<RoomElement>()

        for (room in rooms) {
            // Un punto está en la habitación si está dentro del contorno
            if (isWithinPolygon(room.outline, point, toleranceMm)) {
                return Selection.Room(room.id)
            }
        }

        return null
    }

    /**
     * Distancia perpendicular de un punto a un segmento, en milímetros.
     */
    private fun distancePointToSegment(point: Point2D, segment: Segment): Double {
        val dx = segment.end.x - segment.start.x
        val dy = segment.end.y - segment.start.y
        val lenSq = dx * dx + dy * dy

        if (lenSq == 0.0) {
            return point.distanceTo(segment.start)
        }

        val t = ((point.x - segment.start.x) * dx + (point.y - segment.start.y) * dy) / lenSq

        val closest = if (t < 0.0) {
            segment.start
        } else if (t > 1.0) {
            segment.end
        } else {
            Point2D(
                segment.start.x + t * dx,
                segment.start.y + t * dy
            )
        }

        return point.distanceTo(closest)
    }

    /**
     * Comprueba si un punto está dentro de un polígono (ray casting).
     * Incluye puntos en el borde con tolerancia.
     */
    private fun isWithinPolygon(polygon: List<Point2D>, point: Point2D, toleranceMm: Double): Boolean {
        // Primero verificar si está cerca del borde
        val n = polygon.size
        for (i in 0 until n) {
            val a = polygon[i]
            val b = polygon[(i + 1) % n]
            val dist = distancePointToSegment(point, Segment(a, b))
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
     * Prueba de golpe con prioridad: vértice > hueco > pared > habitación.
     */
    fun hit(
        model: GeometryModel,
        world: Point2D,
        toleranceMm: Double = 10.0
    ): Selection {
        // Prioridad vértice
        hitVertex(model, world, toleranceMm)?.let { return it }

        // Prioridad hueco
        hitOpening(model, world, toleranceMm)?.let { return it }

        // Prioridad pared
        hitWall(model, world, toleranceMm)?.let { return it }

        // Prioridad habitación
        hitRoom(model, world, toleranceMm)?.let { return it }

        return Selection.None
    }
}