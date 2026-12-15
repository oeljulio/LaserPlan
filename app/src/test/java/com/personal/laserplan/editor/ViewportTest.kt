package com.personal.laserplan.editor

import com.personal.laserplan.geometry.Point2D
import org.junit.Assert.*
import org.junit.Test

class ViewportTest {

    @Test
    fun roundtrip_worldToScreen_screenToWorld() {
        val viewport = Viewport(
            center = Point2D(100.0, 200.0),
            scalePxPerMm = 0.5,
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        val world = Point2D(300.0, 400.0)
        val screen = viewport.worldToScreen(world)
        val backToWorld = viewport.screenToWorld(screen)
        
        assertEquals(world.x, backToWorld.x, 0.001)
        assertEquals(world.y, backToWorld.y, 0.001)
    }

    @Test
    fun worldToScreen_conOrigenEnCentro() {
        val viewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0,
            widthPx = 1000.0,
            heightPx = 500.0
        )
        
        // Con center = (0,0), escala = 1, width = 1000, height = 500
        // screen = (500 + wx, 250 - wy)
        val world = Point2D(0.0, 0.0)
        val screen = viewport.worldToScreen(world)
        
        assertEquals(500.0, screen.x, 0.001)
        assertEquals(250.0, screen.y, 0.001)
    }

    @Test
    fun worldToScreen_yPositivaMiroHaciaArriba() {
        val viewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0,
            widthPx = 1000.0,
            heightPx = 500.0
        )
        
        val world = Point2D(0.0, 100.0)
        val screen = viewport.worldToScreen(world)
        
        // wy = 100, sy = 250 - 100 = 150
        assertEquals(150.0, screen.y, 0.001)
    }

    @Test
    fun zoomAt_mantieneInvariantePuntoDeFoco() {
        val initialViewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0,
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        val focus = ScreenPoint(400.0, 300.0)
        val worldBefore = initialViewport.screenToWorld(focus)
        
        val zoomed = initialViewport.zoomAt(2.0, focus)
        val worldAfter = zoomed.screenToWorld(focus)
        
        assertEquals(worldBefore.x, worldAfter.x, 0.001)
        assertEquals(worldBefore.y, worldAfter.y, 0.001)
    }

    @Test
    fun zoomAt_recortaEscalaMinima() {
        val viewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0, // Escala válida de partida
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        val focus = ScreenPoint(400.0, 300.0)
        val zoomed = viewport.zoomAt(1e-6, focus) // Intentar reducir mucho
        
        assertTrue(zoomed.scalePxPerMm >= Viewport.MIN_SCALE)
    }

    @Test
    fun zoomAt_recortaEscalaMaxima() {
        val viewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0, // Escala válida de partida
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        val focus = ScreenPoint(400.0, 300.0)
        val zoomed = viewport.zoomAt(1e6, focus) // Intentar amplificar mucho
        
        assertTrue(zoomed.scalePxPerMm <= Viewport.MAX_SCALE)
    }

    @Test
    fun panBy_mueveContenidoADerechaCuandoDxPositivo() {
        val viewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0,
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        // Panear a la derecha (dx > 0)
        val panned = viewport.panBy(100.0, 0.0)
        
        // center.x disminuye (el contenido se mueve a la derecha)
        assertTrue(panned.center.x < viewport.center.x)
    }

    @Test
    fun panBy_mueveContenidoHaciaAbajoCuandoDyPositivo() {
        val viewport = Viewport(
            center = Point2D(0.0, 0.0),
            scalePxPerMm = 1.0,
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        // Panear hacia abajo (dy > 0)
        val panned = viewport.panBy(0.0, 100.0)
        
        // center.y aumenta (el contenido se mueve hacia abajo)
        assertTrue(panned.center.y > viewport.center.y)
    }

    @Test
    fun visibleWorldBounds_calculaCorrectamente() {
        val viewport = Viewport(
            center = Point2D(100.0, 200.0),
            scalePxPerMm = 1.0,
            widthPx = 800.0,
            heightPx = 600.0
        )
        
        val bounds = viewport.visibleWorldBounds()
        
        // Con center = (100, 200), escala = 1, width = 800, height = 600
        // halfWidth = 400, halfHeight = 300
        // min = (-300, -100), max = (500, 500)
        assertEquals(-300.0, bounds.min.x, 0.001)
        assertEquals(-100.0, bounds.min.y, 0.001)
        assertEquals(500.0, bounds.max.x, 0.001)
        assertEquals(500.0, bounds.max.y, 0.001)
    }

    @Test
    fun withSize_actualizaDimensiones() {
        val viewport = Viewport(widthPx = 400.0, heightPx = 300.0)
        val updated = viewport.withSize(1000.0, 800.0)
        
        assertEquals(1000.0, updated.widthPx, 0.001)
        assertEquals(800.0, updated.heightPx, 0.001)
        assertEquals(viewport.center, updated.center)
        assertEquals(viewport.scalePxPerMm, updated.scalePxPerMm, 0.001)
    }

    @Test
    fun withSize_cambioDeOrientacion_preservaCentroEscalaYMapeo() {
        val portrait = Viewport(
            center = Point2D(1500.0, 800.0),
            scalePxPerMm = 0.2,
            widthPx = 1080.0,
            heightPx = 1920.0
        )

        val landscape = portrait.withSize(1920.0, 1080.0)

        assertEquals(1920.0, landscape.widthPx, 0.001)
        assertEquals(1080.0, landscape.heightPx, 0.001)
        assertEquals(portrait.center, landscape.center)
        assertEquals(portrait.scalePxPerMm, landscape.scalePxPerMm, 0.001)

        val world = Point2D(2000.0, 900.0)
        val screen = landscape.worldToScreen(world)
        val roundtrip = landscape.screenToWorld(screen)
        assertEquals(world.x, roundtrip.x, 0.001)
        assertEquals(world.y, roundtrip.y, 0.001)
        assertTrue(screen.x in 0.0..landscape.widthPx)
        assertTrue(screen.y in 0.0..landscape.heightPx)
    }

    @Test
    fun withSize_areaUtilReducidaPorInsets_conservaMapeo() {
        val fullWindow = Viewport(
            center = Point2D(300.0, 200.0),
            scalePxPerMm = 0.25,
            widthPx = 1080.0,
            heightPx = 2400.0
        )
        val safeDrawing = fullWindow.withSize(1080.0, 2160.0)

        assertEquals(1080.0, safeDrawing.widthPx, 0.001)
        assertEquals(2160.0, safeDrawing.heightPx, 0.001)
        assertEquals(fullWindow.center, safeDrawing.center)

        val screenPoint = ScreenPoint(540.0, 1080.0)
        val roundtrip = safeDrawing.worldToScreen(
            safeDrawing.screenToWorld(screenPoint)
        )
        assertEquals(screenPoint.x, roundtrip.x, 0.001)
        assertEquals(screenPoint.y, roundtrip.y, 0.001)
    }
}