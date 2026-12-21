package com.personal.laserplan.geometry

import kotlin.math.abs

/**
 * Limpieza determinista de polígonos derivados del recorte de huecos.
 *
 * - Elimina aristas consecutivas de longitud menor o igual a
 *   [GeometryTolerances.JOIN_BOUNDARY_MATCH_MM] colapsando vértices.
 * - Descarta anillos y polígonos con área menor o igual a
 *   [GeometryTolerances.CUTOUT_SLIVER_AREA_MM2].
 * - Normaliza orientación (exterior CCW, agujeros CW) y descarta anillos
 *   nulos. No alivia la validación geométrica posterior en JTS.
 */
internal object CutGeometryCleanup {

    private const val EDGE_TOL = GeometryTolerances.JOIN_BOUNDARY_MATCH_MM
    private const val AREA_TOL = GeometryTolerances.CUTOUT_SLIVER_AREA_MM2

    fun cleanPolygons(polygons: List<WallPolygon>): List<WallPolygon> {
        val result = ArrayList<WallPolygon>(polygons.size)
        for (polygon in polygons) {
            val exterior = cleanRing(polygon.exterior, wantCounterClockwise = true) ?: continue
            val exteriorArea = PlanGeometry.polygonAreaMm2(exterior)
            if (!exteriorArea.isFinite() || exteriorArea <= AREA_TOL) continue
            val holes = ArrayList<List<Point2D>>()
            var holesArea = 0.0
            for (hole in polygon.holes) {
                val cleaned = cleanRing(hole, wantCounterClockwise = false) ?: continue
                val area = PlanGeometry.polygonAreaMm2(cleaned)
                if (area <= AREA_TOL) continue
                holes.add(cleaned)
                holesArea += area
            }
            val netArea = exteriorArea - holesArea
            if (!netArea.isFinite() || netArea <= AREA_TOL) continue
            result.add(WallPolygon(exterior, holes))
        }
        return result
    }

    private fun cleanRing(
        rawPoints: List<Point2D>,
        wantCounterClockwise: Boolean
    ): List<Point2D>? {
        if (rawPoints.size < 3) return null
        var points = rawPoints.toMutableList()
        var changed = true
        while (changed && points.size >= 3) {
            changed = false
            val next = ArrayList<Point2D>(points.size)
            for (point in points) {
                if (next.isEmpty() ||
                    next.last().distanceTo(point) > EDGE_TOL
                ) {
                    next.add(point)
                } else {
                    changed = true
                }
            }
            if (next.size >= 2 && next.first().distanceTo(next.last()) <= EDGE_TOL) {
                next.removeAt(next.lastIndex)
                changed = true
            }
            points = next
        }
        if (points.size < 3) return null
        val signed = signedDoubleArea(points)
        val area = abs(signed) / 2.0
        if (!area.isFinite() || area <= AREA_TOL) return null
        val isCounterClockwise = signed > 0.0
        return if (isCounterClockwise == wantCounterClockwise) {
            points.toList()
        } else {
            points.reversed()
        }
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
