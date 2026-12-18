package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorErrorMessages
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Regresiones de la simplificación de Construir → Paredes → Lineal:
 * tap-tap con cadena continua, snapping, salida segura, borradores
 * incompletos, multitouch, cambio de herramienta y errores legibles.
 */
class WallConstructionSimplificationTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun canvas() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
    }

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun tapWorld(x: Double, y: Double) {
        send(EditorIntent.Tap(screen(x, y)))
    }

    private fun activate(modality: String) {
        send(EditorIntent.ActivateModality(EditorToolId(modality)))
    }

    private fun walls(): List<WallElement> =
        model.snapshot().values.filterIsInstance<WallElement>()

    private fun vertices(): List<VertexElement> =
        model.snapshot().values.filterIsInstance<VertexElement>()

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun primerToqueFijaInicioSegundoCreaParedYCadaToqueContinuaCadena() {
        canvas()
        activate("build.wall.linear")
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertFalse(state().isNavigationChromeVisible)

        // Primer toque: solo punto inicial; no crea vértices ni paredes.
        tapWorld(0.0, 0.0)
        assertTrue(state().isDraftActive)
        assertNotNull(state().wallChainStart)
        assertEquals(Point2D(0.0, 0.0), state().wallChainStart)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertFalse(state().canUndo)
        assertNull(state().errorMessage)
        assertEquals(EditorMessage(R.string.status_tap_wall_end), state().statusMessage)

        // Segundo toque: crea inmediatamente la pared y encadena desde el extremo.
        tapWorld(2000.0, 0.0)
        val firstWall = walls().single()
        assertEquals(2, vertices().size)
        assertEquals(2000.0, firstWall.lengthMm, 1e-6)
        assertTrue(state().isDraftActive)
        assertEquals(Point2D(2000.0, 0.0), state().wallChainStart)
        assertEquals(firstWall.endVertexId, state().draftStartVertexId)
        assertEquals(Selection.Wall(firstWall.id), state().selection)
        assertEquals(EditorMessage(R.string.status_tap_next_point_or_exit), state().statusMessage)
        assertNull(state().errorMessage)

        // Tercer toque: nuevo tramo desde el extremo anterior, vértice compartido.
        tapWorld(2000.0, 1500.0)
        val chainWalls = walls()
        assertEquals(2, chainWalls.size)
        val secondWall = chainWalls.first { it.id != firstWall.id }
        assertEquals(3, vertices().size)
        assertTrue(
            secondWall.startVertexId == firstWall.endVertexId ||
                secondWall.endVertexId == firstWall.endVertexId
        )
        assertTrue(chainWalls.any { it.lengthMm == 1500.0 })
        assertEquals(Point2D(2000.0, 1500.0), state().wallChainStart)
        assertEquals(secondWall.endVertexId, state().draftStartVertexId)
        FloorPlan.validatePlan(model.snapshot())

        // Salir finaliza la cadena sin crear nada más y vuelve a SELECT.
        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertFalse(state().isDraftActive)
        assertEquals(2, walls().size)
        FloorPlan.validatePlan(model.snapshot())

        // Las paredes creadas permanecen y se pueden eliminar desde Editar.
        send(EditorIntent.SetSelection(Selection.Wall(secondWall.id)))
        assertTrue(model.snapshot().containsKey(secondWall.id))
        send(EditorIntent.DeleteSelected)
        assertEquals(1, walls().size)
        assertNull(model.snapshot()[secondWall.id])
        FloorPlan.validatePlan(model.snapshot())
        send(EditorIntent.Undo)
        assertEquals(2, walls().size)
        assertNotNull(model.snapshot()[secondWall.id])
    }

    @Test
    fun cadenaConservaUndoRedoYIdentidades() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)
        tapWorld(1000.0, 1000.0)
        val afterSecond = model.snapshot()
        assertEquals(2, walls().size)

        send(EditorIntent.Undo)
        assertEquals(1, walls().size)
        assertTrue(state().canRedo)
        send(EditorIntent.Redo)
        assertEquals(afterSecond, model.snapshot())
        assertTrue(state().canRedo.not())
        assertTrue(state().canUndo)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun cadenaReutilizaVerticeExistentePorSnappingSinDuplicar() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(2000.0, 0.0)
        val firstWall = walls().single()
        val endpointId = firstWall.endVertexId
        send(EditorIntent.ExitTool)

        // Nuevo tramo comenzando cerca del extremo existente: el snap reutiliza
        // la identidad del vértice (tolerancia táctil) sin duplicarlo.
        activate("build.wall.linear")
        tapWorld(2010.0, 0.0)
        assertTrue(state().isDraftActive)
        assertEquals(endpointId, state().draftStartVertexId)
        assertNull(state().errorMessage)

        tapWorld(2000.0, 1000.0)
        val allWalls = walls()
        assertEquals(2, allWalls.size)
        val newWall = allWalls.first { it.id != firstWall.id }
        assertEquals(endpointId, newWall.startVertexId)
        assertTrue(newWall.startVertexId == endpointId || newWall.endVertexId == endpointId)
        assertEquals(3, vertices().size)
        assertTrue(vertices().map { it.id }.distinct().size == 3)
        assertTrue(vertices().none { it.position.distanceTo(Point2D(2010.0, 0.0)) <= 1.0 })
        assertNull(state().errorMessage)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun salirDescartaTramoIncompletoYConservaParedesYaCreadas() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)
        val createdSnapshot = model.snapshot()
        val createdRevision = model.currentRevision()
        val createdWall = walls().single()

        // Salir con la cadena activa (sin tramo nuevo pendiente) finaliza cadena.
        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertFalse(state().isDraftActive)
        assertEquals(createdSnapshot, model.snapshot())
        assertEquals(createdRevision, model.currentRevision())
        assertEquals(1, walls().size)

        // Nueva entrada: primer toque crea solo un borrador incompleto.
        activate("build.wall.linear")
        tapWorld(5000.0, 5000.0)
        assertTrue(state().isDraftActive)
        assertTrue(vertices().none { it.position.distanceTo(Point2D(5000.0, 5000.0)) <= 1.0 })
        assertEquals(createdSnapshot, model.snapshot())
        assertEquals(createdRevision, model.currentRevision())

        // Salir descarta el tramo incompleto sin crear pared ni vértice.
        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertFalse(state().isDraftActive)
        assertNull(state().activeCanvasTool)
        assertEquals(createdSnapshot, model.snapshot())
        assertEquals(createdRevision, model.currentRevision())
        assertEquals(1, walls().size)
        assertTrue(vertices().none { it.position.distanceTo(Point2D(5000.0, 5000.0)) <= 1.0 })
        assertTrue(state().canUndo)

        // La pared previa sigue siendo eliminable desde Editar.
        send(EditorIntent.SetSelection(Selection.Wall(createdWall.id)))
        send(EditorIntent.DeleteSelected)
        assertTrue(walls().isEmpty())
        send(EditorIntent.Undo)
        assertEquals(createdSnapshot, model.snapshot())
    }

    @Test
    fun borradorIncompletoYArrastreSinFinNoCreanGeometria() {
        canvas()
        activate("build.wall.linear")
        tapWorld(100.0, 100.0)
        assertTrue(state().isDraftActive)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        send(EditorIntent.ExitTool)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertFalse(state().canUndo)

        activate("build.wall.linear")
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(3000.0, 0.0)))
        assertTrue(state().isDraftActive)
        assertNotNull(state().draftCurrent)
        assertTrue(walls().isEmpty())
        val revisionBeforeCancel = model.currentRevision()
        val snapshotBeforeCancel = model.snapshot()

        // Interrupción/gesto abandonado: Salir descarta sin crear.
        send(EditorIntent.ExitTool)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertFalse(state().canUndo)
        assertEquals(snapshotBeforeCancel, model.snapshot())
        assertEquals(revisionBeforeCancel, model.currentRevision())

        // Un DragEnd tardío ya no puede confirmar geometría.
        send(EditorIntent.DragEnd)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertFalse(state().canUndo)
    }

    @Test
    fun multitouchCancelaBorradorDeParedSinCrearElementos() {
        canvas()
        activate("build.wall.linear")
        val initialSnapshot = model.snapshot()
        val initialRevision = model.currentRevision()

        // Arrastre de pared en curso; el detector Compose emite CancelDraft al
        // detectar multitouch (política shouldCancelGestureOnMultiTouch).
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(2000.0, 0.0)))
        assertTrue(state().isDraftActive)
        assertNotNull(state().draftCurrent)
        send(EditorIntent.CancelDraft)

        assertFalse(state().isDraftActive)
        assertNull(state().wallChainStart)
        assertNull(state().draftCurrent)
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertFalse(state().isNavigationChromeVisible)
        assertFalse(state().canUndo)
        assertEquals(initialSnapshot, model.snapshot())
        assertEquals(initialRevision, model.currentRevision())

        // El gesto multitouch no emite DragEnd/Tap; si llegara tarde, no crea.
        send(EditorIntent.DragEnd)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertFalse(state().canUndo)

        // También un primer toque pendiente se cancela con multitouch.
        tapWorld(500.0, 500.0)
        assertTrue(state().isDraftActive)
        send(EditorIntent.CancelDraft)
        assertFalse(state().isDraftActive)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertEquals(initialRevision, model.currentRevision())
    }

    @Test
    fun cambioDeHerramientaCancelaBorradorSinCrearYConservaParedesCreadas() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        assertTrue(state().isDraftActive)
        val initialSnapshot = model.snapshot()
        val initialRevision = model.currentRevision()

        activate("draw.line")
        assertEquals(EditorMode.LINE, state().mode)
        assertEquals(ToolCategory.DRAWING, state().selectedCategory)
        assertFalse(state().isDraftActive)
        assertNull(state().wallChainStart)
        assertTrue(walls().isEmpty())
        assertTrue(vertices().isEmpty())
        assertFalse(state().canUndo)
        assertEquals(initialSnapshot, model.snapshot())
        assertEquals(initialRevision, model.currentRevision())

        // Una pared ya creada permanece al cambiar de herramienta.
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)
        val createdSnapshot = model.snapshot()
        assertEquals(1, walls().size)
        assertTrue(state().isDraftActive)

        activate("build.openings.door")
        assertEquals(EditorMode.DOOR, state().mode)
        assertFalse(state().isDraftActive)
        assertEquals(createdSnapshot, model.snapshot())
        assertEquals(1, walls().size)
        assertTrue(state().canUndo)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun errorParedDemasiadoCortaEsLegibleConservaDetalleYSeLimpiaAlReiniciar() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        val revisionBefore = model.currentRevision()
        val snapshotBefore = model.snapshot()

        tapWorld(0.0, 0.0)

        assertEquals(EditorErrorMessages.WALL_TOO_SHORT, state().errorMessage)
        assertNotNull(state().errorDetail)
        assertTrue(
            state().errorDetail!!.contains("Longitud", ignoreCase = true) ||
                state().errorDetail!!.contains("tolerancia", ignoreCase = true)
        )
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
        assertTrue(state().isDraftActive)

        // Cancelar limpia el error obsoleto y el borrador sin crear nada.
        send(EditorIntent.CancelDraft)
        assertNull(state().errorMessage)
        assertNull(state().errorDetail)
        assertFalse(state().isDraftActive)
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(snapshotBefore, model.snapshot())

        // Nueva operación válida: inicia sin error y el segundo toque crea y limpia.
        tapWorld(0.0, 0.0)
        assertNull(state().errorMessage)
        assertNull(state().errorDetail)
        tapWorld(1000.0, 0.0)
        assertNull(state().errorMessage)
        assertNull(state().errorDetail)
        assertEquals(1, walls().size)
        assertTrue(state().canUndo)
    }

    @Test
    fun errorParedDuplicadaEsLegibleConservaDetalleSinMutarModelo() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)
        send(EditorIntent.ExitTool)
        val snapshotBefore = model.snapshot()
        val revisionBefore = model.currentRevision()
        val canUndoBefore = state().canUndo

        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)

        assertEquals(EditorErrorMessages.WALL_DUPLICATE, state().errorMessage)
        assertNotNull(state().errorDetail)
        assertTrue(state().errorDetail!!.contains("Ya existe una pared", ignoreCase = true))
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertEquals(canUndoBefore, state().canUndo)
        assertTrue(state().isDraftActive)

        send(EditorIntent.ExitTool)
        assertNull(state().errorMessage)
        assertNull(state().errorDetail)
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(1, walls().size)
        assertEquals(EditorMode.SELECT, state().mode)
    }

    @Test
    fun errorCierreDeContornoIncompletoEsLegibleSinPerderParedes() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)
        val snapshotAfterFirstWall = model.snapshot()
        val revisionAfterFirstWall = model.currentRevision()
        assertEquals(1, walls().size)

        // Intento de cerrar con una sola pared: error legible, sin mutaciones.
        tapWorld(0.0, 0.0)
        assertEquals(EditorErrorMessages.WALL_CLOSE_MIN_THREE, state().errorMessage)
        assertNotNull(state().errorDetail)
        assertTrue(state().errorDetail!!.contains("3", ignoreCase = false))
        assertEquals(snapshotAfterFirstWall, model.snapshot())
        assertEquals(revisionAfterFirstWall, model.currentRevision())
        assertEquals(1, walls().size)
        assertTrue(state().isDraftActive)

        send(EditorIntent.ExitTool)
        assertNull(state().errorMessage)
        assertNull(state().errorDetail)
        assertEquals(snapshotAfterFirstWall, model.snapshot())
        assertEquals(1, walls().size)
        assertEquals(EditorMode.SELECT, state().mode)
    }
}
