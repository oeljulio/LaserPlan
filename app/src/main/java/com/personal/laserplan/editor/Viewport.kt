package com.personal.laserplan.editor

import com.personal.laserplan.geometry.BoundingBox
import com.personal.laserplan.geometry.Point2D

/**
 * Punto en coordenadas de pantalla.
 */
data class ScreenPoint(val x: Double, val y: Double)

/**
 * Vista ortogonal del plano 2D.
 *
 * Gestiona transformaciones entre coordenadas del mundo (milímetros)
 * y coordenadas de pantalla (píxeles). El origen de pantalla está en el
 * centro superior, con Y hacia arriba en el mundo.
 */
data class Viewport(
    val center: Point2D = Point2D(0.0, 0.0),
    val scalePxPerMm: Double = 0.1,
    val widthPx: Double = 0.0,
    val heightPx: Double = 0.0
) {
    companion object {
        const val MIN_SCALE = 0.005
        const val MAX_SCALE = 5.0
    }

    /**
     * Convierte un punto del mundo a coordenadas de pantalla.
     * Fórmula: sx = width/2 + (wx-cx)*s; sy = height/2 - (wy-cy)*s
     */
    fun worldToScreen(world: Point2D): ScreenPoint {
        val sx = widthPx / 2.0 + (world.x - center.x) * scalePxPerMm
        val sy = heightPx / 2.0 - (world.y - center.y) * scalePxPerMm
        return ScreenPoint(sx, sy)
    }

    /**
     * Convierte un punto de pantalla a coordenadas del mundo.
     */
    fun screenToWorld(screen: ScreenPoint): Point2D {
        val wx = (screen.x - widthPx / 2.0) / scalePxPerMm + center.x
        val wy = (heightPx / 2.0 - screen.y) / scalePxPerMm + center.y
        return Point2D(wx, wy)
    }

    /**
     * Crea un viewport con el tamaño especificado.
     */
    fun withSize(widthPx: Double, heightPx: Double): Viewport {
        return copy(widthPx = widthPx, heightPx = heightPx)
    }

    /**
     * Panorea el viewport.
     * dx > 0 ⇒ el contenido se mueve a la derecha ⇒ center.x -= dx/s
     * dy > 0 ⇒ el contenido se mueve hacia abajo ⇒ center.y += dy/s
     */
    fun panBy(dxPx: Double, dyPx: Double): Viewport {
        val dxWorld = -dxPx / scalePxPerMm
        val dyWorld = dyPx / scalePxPerMm
        return copy(center = Point2D(center.x + dxWorld, center.y + dyWorld))
    }

    /**
     * Amplía o reduce el zoom en un punto de foco.
     * La escala se recorta a [MIN_SCALE, MAX_SCALE].
     * El punto del mundo bajo el foco se mantiene fijo.
     */
    fun zoomAt(factor: Double, focus: ScreenPoint): Viewport {
        val worldBefore = screenToWorld(focus)
        val newScale = (scalePxPerMm * factor).coerceIn(MIN_SCALE, MAX_SCALE)
        val result = copy(scalePxPerMm = newScale)
        val worldAfter = result.screenToWorld(focus)
        val delta = Point2D(worldBefore.x - worldAfter.x, worldBefore.y - worldAfter.y)
        return result.copy(center = Point2D(center.x + delta.x, center.y + delta.y))
    }

    /**
     * Devuelve los límites del área visible en coordenadas del mundo.
     */
    fun visibleWorldBounds(): BoundingBox {
        val halfWidthMm = (widthPx / 2.0) / scalePxPerMm
        val halfHeightMm = (heightPx / 2.0) / scalePxPerMm
        return BoundingBox(
            Point2D(center.x - halfWidthMm, center.y - halfHeightMm),
            Point2D(center.x + halfWidthMm, center.y + halfHeightMm)
        )
    }
}