package com.personal.laserplan.editor

import com.personal.laserplan.editor.navigation.EditorToolCatalog
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.VertexElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Regresiones de F0:
 * - Selección directa activa SELECT, cierra menú y conserva selección válida.
 * - Listado de habitaciones sin menú contextual simultáneo, con Listados activo.
 * - Salida de herramientas cancela borradores/previews/gestos y cierra menú.
 * - Categoría seleccionada y menú abierto son estados independientes.
 */
class EditorF0NavigationTest {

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

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun estadoInicialSeparaCategoriaSeleccionadaDeMenuAbierto() {
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertNull(state().contextMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(EditorMode.SELECT, state().mode)
    }

    @Test
    fun directaActivaSelectCierraMenuConservaSeleccionValidaYSinMutarModeloNiHistorial() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.SetToolCategory(ToolCategory.EDIT))
        send(EditorIntent.ExpandTool(EditorToolId("edit.selection")))
        assertTrue(state().isContextMenuOpen)
        assertEquals(ToolCategory.EDIT, state().openMenuCategory)

        val snapshotBefore = model.snapshot()
        val revisionBefore = model.currentRevision()
        val planSnapshotBefore = state().planSnapshot
        val canUndoBefore = state().canUndo
        val canRedoBefore = state().canRedo

        activate("edit.selection.direct")

        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertNull(state().contextMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)
        assertNull(state().expandedToolId)
        assertNull(state().selectedListingToolId)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertEquals(planSnapshotBefore, state().planSnapshot)
        assertEquals(canUndoBefore, state().canUndo)
        assertEquals(canRedoBefore, state().canRedo)
        assertFalse(state().isCanvasPointerBlockedByOverlay(true, false))
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))

        // Tras cerrar el menú, tocar la categoría Editar lo reabre.
        send(EditorIntent.SetToolCategory(ToolCategory.EDIT))
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertEquals(ToolCategory.EDIT, state().openMenuCategory)
        assertTrue(state().isContextMenuOpen)
    }

    @Test
    fun directaDescartaSeleccionInvalidaSinTocarModelo() {
        val snapshotBefore = model.snapshot()
        val revisionBefore = model.currentRevision()
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(GeometryId.generate())))
        send(EditorIntent.SetToolCategory(ToolCategory.EDIT))

        activate("edit.selection.direct")

        assertEquals(Selection.None, state().selection)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
    }

    @Test
    fun directaLimpiaBorradorPreviewMedicionYArrastreSinCrearElementos() {
        // Borrador de pared pendiente.
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        assertTrue(state().isDraftActive)
        val snapshotAfterDraftStart = model.snapshot()
        activate("edit.selection.direct")
        assertFalse(state().isDraftActive)
        assertNull(state().wallChainStart)
        assertNull(state().draftCurrent)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertEquals(snapshotAfterDraftStart, model.snapshot())
        assertFalse(state().canUndo)

        // Medición temporal con dos puntos.
        activate("measure.distance.manual")
        // Restaurar viewport/estado de medición con taps en vacío.
        tapWorld(100.0, 100.0)
        tapWorld(500.0, 100.0)
        assertNotNull(state().measureStart)
        assertNotNull(state().measureEnd)
        assertNotNull(state().statusMessage)
        activate("edit.selection.direct")
        assertNull(state().measureStart)
        assertNull(state().measureEnd)
        assertNull(state().statusMessage)
        assertNull(state().errorMessage)
        assertTrue(model.snapshot().isEmpty())

        // Arrastre de vértice en SELECT (estado temporal activo).
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val vertexId = wall.endVertexId
        viewModel = EditorViewModel(model)
        canvas()
        val snapshotBeforeDrag = model.snapshot()
        val revisionBeforeDrag = model.currentRevision()
        send(EditorIntent.BeginVertexDrag(vertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1500.0, 0.0)))
        assertEquals(vertexId, state().dragVertexId)
        assertNotNull(state().dragPreviewPosition)

        activate("edit.selection.direct")

        assertNull(state().dragVertexId)
        assertNull(state().dragPreviewPosition)
        assertEquals(Selection.Vertex(vertexId), state().selection)
        assertEquals(snapshotBeforeDrag, model.snapshot())
        assertEquals(revisionBeforeDrag, model.currentRevision())
        assertFalse(state().canUndo)
    }

    @Test
    fun directaLimpiaPreviewDeHabitacionSinCrearRoomElement() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0,
            createRoom = false
        )
        viewModel = EditorViewModel(model)
        canvas()
        activate("build.room.create")
        tapWorld(2000.0, 1500.0)
        assertNotNull(state().roomCreationPreview)
        assertNotNull(state().roomCreationPoint)
        val snapshotBefore = model.snapshot()
        val revisionBefore = model.currentRevision()

        activate("edit.selection.direct")

        assertNull(state().roomCreationPreview)
        assertNull(state().roomCreationPoint)
        assertFalse(state().isDraftActive)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertTrue(model.snapshot().values.none { it is RoomElement })
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
    }

    @Test
    fun listadoHabitacionesMantieneListadosSeleccionadoSinMenuContextual() {
        canvas()
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertEquals(ToolCategory.LISTINGS, state().openMenuCategory)
        assertTrue(state().isContextMenuOpen)

        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))

        assertTrue(state().isRoomsListingOpen)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertNull(state().contextMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        // El menú derecho no existe visualmente: su zona no bloquea el Canvas.
        assertFalse(state().isCanvasPointerBlockedByOverlay(true, false))
        // El overlay del listado sigue bloqueando solo dentro de sus bounds.
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))
        assertTrue(state().isCanvasPointerBlockedByOverlay(false, true))
        assertTrue(state().isCanvasPointerBlockedByOverlay(true, true))

        // Al cerrar el listado, Listados sigue seleccionado y el menú continúa cerrado.
        send(EditorIntent.CloseListing)
        assertFalse(state().isRoomsListingOpen)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)

        // Tocar Listados en la barra reabre su menú y cierra el listado si estuviera abierto.
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertEquals(ToolCategory.LISTINGS, state().openMenuCategory)
        assertTrue(state().isContextMenuOpen)
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        assertFalse(state().isContextMenuOpen)
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        assertFalse(state().isRoomsListingOpen)
        assertTrue(state().isContextMenuOpen)
    }

    @Test
    fun salirDeParedCancelaBorradorCierraMenuYMantieneBarraInferior() {
        canvas()
        activate("build.wall.linear")
        tapWorld(0.0, 0.0)
        assertTrue(state().isDraftActive)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        val snapshotBefore = model.snapshot()
        val revisionBefore = model.currentRevision()

        send(EditorIntent.ExitTool)

        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertNull(state().contextMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)
        assertFalse(state().isDraftActive)
        assertNull(state().wallChainStart)
        assertNull(state().draftStartVertexId)
        assertNull(state().draftCurrent)
        assertNull(state().draftCursorWorld)
        assertNull(state().statusMessage)
        assertNull(state().errorMessage)
        assertNull(state().roomCreationPreview)
        assertNull(state().roomCreationPoint)
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
    }

    @Test
    fun salirDuranteArrastreDeLineaCancelaGestoSinCrearSegmento() {
        canvas()
        activate("draw.line")
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(1000.0, 0.0)))
        assertTrue(state().isDraftActive)
        assertNotNull(state().draftCurrent)

        send(EditorIntent.ExitTool)

        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.DRAWING, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertFalse(state().isDraftActive)
        assertNull(state().draftCurrent)
        assertTrue(state().previewIntersections.isEmpty())

        // Un DragEnd tardío tras Salir no puede crear geometría.
        send(EditorIntent.DragEnd)
        assertTrue(model.snapshot().isEmpty())
        assertFalse(state().canUndo)
    }

    @Test
    fun salirDeHabitacionCancelaPreviewSinCrearNiReabrirMenu() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0,
            createRoom = false
        )
        viewModel = EditorViewModel(model)
        canvas()
        activate("build.room.create")
        tapWorld(2000.0, 1500.0)
        assertNotNull(state().roomCreationPreview)
        val snapshotBefore = model.snapshot()
        val revisionBefore = model.currentRevision()

        send(EditorIntent.ExitTool)

        assertNull(state().roomCreationPreview)
        assertNull(state().roomCreationPoint)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(model.snapshot().values.none { it is RoomElement })
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
    }

    @Test
    fun salirLimpiaMedicionYArrastreDeVertice() {
        canvas()
        activate("measure.distance.manual")
        tapWorld(0.0, 0.0)
        tapWorld(1000.0, 0.0)
        assertNotNull(state().measureStart)
        assertNotNull(state().measureEnd)
        send(EditorIntent.ExitTool)
        assertNull(state().measureStart)
        assertNull(state().measureEnd)
        assertNull(state().statusMessage)
        assertEquals(ToolCategory.MEASURE, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)

        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val vertexId = (model.get(wallId) as WallElement).endVertexId
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.BeginVertexDrag(vertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1200.0, 0.0)))
        assertNotNull(state().dragVertexId)
        val snapshotBefore = model.snapshot()

        send(EditorIntent.ExitTool)

        assertNull(state().dragVertexId)
        assertNull(state().dragPreviewPosition)
        assertEquals(Selection.Vertex(vertexId), state().selection)
        assertEquals(snapshotBefore, model.snapshot())
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
    }

    @Test
    fun salirEnSelectConListadoAbiertoMantieneListadoYCierraMenu() {
        canvas()
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        assertFalse(state().isContextMenuOpen)

        send(EditorIntent.ExitTool)

        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(state().isRoomsListingOpen)
        assertEquals(
            EditorToolCatalog.roomsListingModalityId,
            state().selectedListingToolId
        )
    }

    @Test
    fun salirEnSelectCierraMenuYConservaSeleccionYCategoria() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.SetToolCategory(ToolCategory.EDIT))

        send(EditorIntent.ExitTool)

        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(1, model.snapshot().count { it.value is WallElement })
        assertTrue(model.snapshot().values.any { it is VertexElement })
    }
}
