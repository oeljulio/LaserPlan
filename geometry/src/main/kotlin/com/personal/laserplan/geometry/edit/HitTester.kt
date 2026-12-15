package com.personal.laserplan.geometry.edit

import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.PlanGeometry
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.Segment
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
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
     * Comprueba si un punto está cerca de una pared (a lo largo del eje).
     * La distancia se mide al eje de la pared, no al contorno completo.
     */
    fun hitWall(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Wall? {
        val snapshot = model.snapshot()
        val walls = snapshot.values.filterIsInstance<WallElement>()

        for (wall in walls) {
            val dist = PlanGeometry.distancePointToSegment(point, wall.axis)
            if (dist <= wall.thicknessMm / 2.0 + toleranceMm) {
                return GeometryHit.Wall(wall.id)
            }
        }

        return null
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
     * Comprueba si un punto está cerca de un hueco.
     * La distancia se mide al placement del hueco.
     */
    fun hitOpening(
        model: GeometryModel,
        point: Point2D,
        toleranceMm: Double
    ): GeometryHit.Opening? {
        val snapshot = model.snapshot()
        val openings = snapshot.values.filterIsInstance<WallOpeningElement>()

        for (opening in openings) {
            val dist = PlanGeometry.distancePointToSegment(point, opening.placement)
            if (dist <= toleranceMm) {
                return GeometryHit.Opening(opening.id)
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
     * Prueba de golpe con prioridad: vértice > hueco > pared > círculo > habitación.
     *
     * La tolerancia es obligatoria para que la capa de presentación decida
     * explícitamente su valor (mm derivados de la interacción).
     */
    fun hit(
        model: GeometryModel,
        world: Point2D,
        toleranceMm: Double
    ): GeometryHit {
        // Prioridad vértice
        hitVertex(model, world, toleranceMm)?.let { return it }

        // Prioridad hueco
        hitOpening(model, world, toleranceMm)?.let { return it }

        // Prioridad pared
        hitWall(model, world, toleranceMm)?.let { return it }

        // Prioridad círculo (elemento no topológico visible)
        hitCircle(model, world, toleranceMm)?.let { return it }

        // Prioridad habitación
        hitRoom(model, world, toleranceMm)?.let { return it }

        return GeometryHit.None
    }
}
