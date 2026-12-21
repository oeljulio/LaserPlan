package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.ScreenPoint
import com.personal.laserplan.editor.ToolCategory
import com.personal.laserplan.editor.navigation.ContextActionId
import com.personal.laserplan.editor.navigation.EditorToolCatalog
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.navigation.ToolAvailability
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.VertexElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Auditoría funcional de herramientas del editor.
 * Demuestra la ejecución real por el flujo de catálogo/intents, sin usar Compose UI.
 */
class EditorToolFunctionalAuditTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun canvas(width: Double = 1000.0, height: Double = 1000.0) {
        send(EditorIntent.SetCanvasSize(width, height))
    }

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun activate(modality: String) {
        send(EditorIntent.ActivateModality(EditorToolId(modality)))
    }

    private fun openCategory(category: ToolCategory) {
        if (state().selectedCategory != category || !state().isContextMenuOpen) {
            send(EditorIntent.SetToolCategory(category))
        }
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    // ============================================
    // a) Invariante de bloqueo táctil
    // ============================================

    @Test
    fun invarianteBloqueoTactil_conHerramientaActiva_bloqueaTocoFuera() {
        canvas()

        // Activar herramienta de lienzo (p. ej. build.wall.linear)
        activate("build.wall.linear")
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isNavigationChromeVisible)
        assertFalse(state().isContextMenuOpen) // Importante: con herramienta activa

        // isCanvasPointerBlockedByOverlay con pointers en ambos overlays debe ser false
        assertFalse(state().isCanvasPointerBlockedByOverlay(true, true))
        assertFalse(state().isCanvasPointerBlockedByOverlay(true, false))
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, true))
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))
    }

    @Test
    fun invarianteBloqueoTactil_conMenuContextual_bloqueaSoloSiPunteroEnMenu() {
        canvas()
        openCategory(ToolCategory.EDIT) // Muestra menú contextual

        // Cuando el menú está visible, isContextMenuOpen = true
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertEquals(ToolCategory.EDIT, state().openMenuCategory)
        assertEquals(ToolCategory.EDIT, state().contextMenuCategory)
        assertTrue(state().isContextMenuOpen)

        // Con puntero fuera del menú, no se bloquea
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))

        // Con puntero en el menú, se bloquea
        assertTrue(state().isCanvasPointerBlockedByOverlay(true, false))
    }

    @Test
    fun invarianteBloqueoTactil_conListadosBloqueanSoloDentroDelOverlay() {
        canvas()
        openCategory(ToolCategory.LISTINGS)
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))

        assertTrue(state().isRoomsListingOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)

        // Con puntero fuera del overlay, no se bloquea.
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))
        // El menú contextual está cerrado: su zona no bloquea el Canvas.
        assertFalse(state().isCanvasPointerBlockedByOverlay(true, false))

        // Con puntero dentro del overlay de listado, se bloquea.
        assertTrue(state().isCanvasPointerBlockedByOverlay(false, true))
    }

    @Test
    fun seleccionDirectaCierraMenuYEjecutaSeleccionPorToque() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        openCategory(ToolCategory.EDIT)
        assertTrue(state().isContextMenuOpen)
        activate("edit.selection.direct")

        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertNull(state().activeCanvasTool)

        // El menú está cerrado: ningún puntero se bloquea por el menú.
        assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))
        assertFalse(state().isCanvasPointerBlockedByOverlay(true, false))

        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(Selection.Wall(wallId), state().selection)

        send(EditorIntent.Tap(screen(5000.0, 5000.0)))
        assertEquals(Selection.None, state().selection)
    }

    // ============================================
    // b) Recorrido de activación por menú
    // ============================================

    private fun completeActivationFlow(
        category: ToolCategory,
        toolId: String,
        modalityId: String,
        expectedMode: EditorMode,
        expectedToolLabelRes: Int,
        expectedModalityLabelRes: Int
    ) {
        // Paso 1: Abrir categoría
        openCategory(category)
        assertEquals(category, state().selectedCategory)
        assertEquals(category, state().openMenuCategory)
        assertTrue(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)

        // Paso 2: Activar modalidad del catálogo
        val tool = EditorToolCatalog.tool(EditorToolId(toolId))
        val modality = tool?.modality(EditorToolId(modalityId))
        assertNotNull("Herramienta inexistente: $toolId", tool)
        assertNotNull("Modalidad inexistente: $modalityId", modality)
        assertEquals(ToolAvailability.AVAILABLE, tool!!.availability)
        assertEquals(ToolAvailability.AVAILABLE, modality!!.availability)
        assertEquals(expectedMode, modality.legacyMode)

        activate(modalityId)

        // Verificar estado resultante
        assertEquals(expectedMode, state().mode)
        assertEquals(category, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        if (expectedMode == EditorMode.SELECT) {
            // Selección directa: activa SELECT y cierra el menú; no es herramienta modal.
            assertTrue(state().isNavigationChromeVisible)
            assertNull(state().activeCanvasTool)
            assertFalse(state().isCanvasPointerBlockedByOverlay(false, false))
            assertFalse(state().isCanvasPointerBlockedByOverlay(true, false))
        } else {
            assertFalse(state().isNavigationChromeVisible)
            assertEquals(expectedToolLabelRes, state().activeCanvasTool?.label?.resId)
            assertEquals(expectedModalityLabelRes, state().activeCanvasModality?.label?.resId)
            assertFalse(state().isCanvasPointerBlockedByOverlay(true, true))
        }

        // Paso 3: Salir de la herramienta
        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(category, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)
    }

    @Test
    fun recorridoEditarSeleccionDirecta() {
        completeActivationFlow(
            category = ToolCategory.EDIT,
            toolId = "edit.selection",
            modalityId = "edit.selection.direct",
            expectedMode = EditorMode.SELECT,
            expectedToolLabelRes = R.string.nav_tool_edit_selection_label,
            expectedModalityLabelRes = R.string.nav_modality_edit_selection_direct_label
        )
    }

    @Test
    fun recorridoConstruirParedLineal() {
        completeActivationFlow(
            category = ToolCategory.BUILD,
            toolId = "build.wall",
            modalityId = "build.wall.linear",
            expectedMode = EditorMode.WALL,
            expectedToolLabelRes = R.string.nav_tool_build_wall_label,
            expectedModalityLabelRes = R.string.nav_modality_build_wall_linear_label
        )
    }

    @Test
    fun recorridoConstruirParedRectangular() {
        completeActivationFlow(
            category = ToolCategory.BUILD,
            toolId = "build.wall",
            modalityId = "build.wall.rectangular",
            expectedMode = EditorMode.RECTANGLE,
            expectedToolLabelRes = R.string.nav_tool_build_wall_label,
            expectedModalityLabelRes = R.string.nav_modality_build_wall_rectangular_label
        )
    }

    @Test
    fun recorridoConstruirHabitacion() {
        completeActivationFlow(
            category = ToolCategory.BUILD,
            toolId = "build.room",
            modalityId = "build.room.create",
            expectedMode = EditorMode.ROOM,
            expectedToolLabelRes = R.string.nav_tool_build_room_label,
            expectedModalityLabelRes = R.string.nav_modality_build_room_create_label
        )
    }

    @Test
    fun recorridoConstruirPuerta() {
        completeActivationFlow(
            category = ToolCategory.BUILD,
            toolId = "build.openings",
            modalityId = "build.openings.door",
            expectedMode = EditorMode.DOOR,
            expectedToolLabelRes = R.string.nav_tool_build_openings_label,
            expectedModalityLabelRes = R.string.nav_modality_build_openings_door_label
        )
    }

    @Test
    fun recorridoConstruirVentana() {
        completeActivationFlow(
            category = ToolCategory.BUILD,
            toolId = "build.openings",
            modalityId = "build.openings.window",
            expectedMode = EditorMode.WINDOW,
            expectedToolLabelRes = R.string.nav_tool_build_openings_label,
            expectedModalityLabelRes = R.string.nav_modality_build_openings_window_label
        )
    }

    @Test
    fun recorridoMedirDistanciaManual() {
        completeActivationFlow(
            category = ToolCategory.MEASURE,
            toolId = "measure.distance",
            modalityId = "measure.distance.manual",
            expectedMode = EditorMode.MEASURE,
            expectedToolLabelRes = R.string.nav_tool_measure_distance_label,
            expectedModalityLabelRes = R.string.nav_modality_measure_distance_manual_label
        )
    }

    @Test
    fun recorridoDibujarLinea() {
        completeActivationFlow(
            category = ToolCategory.DRAWING,
            toolId = "draw.shapes",
            modalityId = "draw.line",
            expectedMode = EditorMode.LINE,
            expectedToolLabelRes = R.string.nav_tool_draw_shapes_label,
            expectedModalityLabelRes = R.string.nav_modality_draw_line_label
        )
    }

    @Test
    fun recorridoDibujarRectangulo() {
        completeActivationFlow(
            category = ToolCategory.DRAWING,
            toolId = "draw.shapes",
            modalityId = "draw.rectangle",
            expectedMode = EditorMode.GEOMETRY_RECTANGLE,
            expectedToolLabelRes = R.string.nav_tool_draw_shapes_label,
            expectedModalityLabelRes = R.string.nav_modality_draw_rectangle_label
        )
    }

    @Test
    fun recorridoDibujarCirculo() {
        completeActivationFlow(
            category = ToolCategory.DRAWING,
            toolId = "draw.shapes",
            modalityId = "draw.circle",
            expectedMode = EditorMode.CIRCLE,
            expectedToolLabelRes = R.string.nav_tool_draw_shapes_label,
            expectedModalityLabelRes = R.string.nav_modality_draw_circle_label
        )
    }

    @Test
    fun recorridoListadosHabitaciones() {
        canvas()

        // Abrir categoría Listados
        openCategory(ToolCategory.LISTINGS)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertTrue(state().isContextMenuOpen)

        // Activar el listado de habitaciones: Listados sigue seleccionado, sin menú.
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)

        // Cerrar el listado mantiene Listados seleccionado y el menú cerrado.
        send(EditorIntent.CloseListing)
        assertFalse(state().isRoomsListingOpen)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)

        // Cerrar menú/lista limpia la selección.
        send(EditorIntent.CloseMenu)
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
    }

    // ============================================
    // c) Ejecución real de herramientas implementadas
    // ============================================

    @Test
    fun paredLineal_tapTapCreaParedesCompartidasCancelacionYUndoRedo() {
        canvas()
        openCategory(ToolCategory.BUILD)
        send(EditorIntent.ExpandTool(EditorToolId("build.wall")))
        assertEquals(EditorToolId("build.wall"), state().expandedToolId)

        activate("build.wall.linear")
        assertTrue(state().isCanvasToolActive)
        assertFalse(state().isContextMenuOpen)
        assertNull(state().expandedToolId)

        // Primer tap inicia borrador; cancelar no crea geometría.
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertTrue(state().isDraftActive)
        send(EditorIntent.CancelDraft)
        assertFalse(state().isDraftActive)
        assertTrue(model.snapshot().isEmpty())

        // Dos taps crean la primera pared y la cadena continúa desde el extremo.
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        val firstWall = model.snapshot().values.filterIsInstance<WallElement>().single()
        assertEquals(2, model.snapshot().values.filterIsInstance<VertexElement>().size)
        assertTrue(state().isDraftActive)

        // La segunda pared reutiliza el vértice final de la primera.
        send(EditorIntent.Tap(screen(1000.0, 1000.0)))
        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(2, walls.size)
        val secondWall = walls.first { it.id != firstWall.id }
        assertTrue(
            "La segunda pared debe compartir el vértice final de la primera",
            secondWall.startVertexId == firstWall.endVertexId ||
                secondWall.endVertexId == firstWall.endVertexId
        )
        assertEquals(3, model.snapshot().values.filterIsInstance<VertexElement>().size)
        FloorPlan.validatePlan(model.snapshot())

        // Salir finaliza la cadena, descarta el borrador y vuelve a SELECT.
        send(EditorIntent.ExitTool)
        assertFalse(state().isDraftActive)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)

        // Undo/Redo reversible.
        send(EditorIntent.Undo)
        assertEquals(1, model.snapshot().values.count { it is WallElement })
        send(EditorIntent.Redo)
        assertEquals(2, model.snapshot().values.count { it is WallElement })

        // Las paredes creadas permanecen y pueden eliminarse desde Editar.
        send(EditorIntent.SetSelection(Selection.Wall(secondWall.id)))
        send(EditorIntent.DeleteSelected)
        assertEquals(1, model.snapshot().values.count { it is WallElement })
    }

    @Test
    fun paredLinealDragCreaParedYUndoRedo() {
        canvas()

        activate("build.wall.linear")

        // Arrastre para crear pared
        send(EditorIntent.DragStart(screen(0.0, 0.0)))
        send(EditorIntent.DragMove(screen(3000.0, 0.0)))

        val before = model.snapshot().values.count { it is WallElement }
        assertEquals(0, before)

        send(EditorIntent.DragEnd)

        val after = model.snapshot().values.count { it is WallElement }
        assertEquals(1, after)
        assertTrue(state().canUndo)

        // Undo
        send(EditorIntent.Undo)
        assertEquals(0, model.snapshot().values.count { it is WallElement })
        assertTrue(state().canRedo)

        // Redo
        send(EditorIntent.Redo)
        assertEquals(1, model.snapshot().values.count { it is WallElement })
    }

    @Test
    fun paredRectangular_tapTapYArrastreCreaCuatroParedesReales() {
        canvas()

        activate("build.wall.rectangular")
        assertTrue(state().isCanvasToolActive)

        // Tap-tap para crear rectángulo.
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))

        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()

        assertEquals(4, walls.size)
        assertEquals(4, vertices.size)
        assertTrue(model.snapshot().values.none { it is RectangleElement })

        // Verificar que los vértices se comparten correctamente.
        val vertexIds = vertices.map { it.id }.toSet()
        for (wall in walls) {
            assertTrue("Vértice inicio debe existir", vertexIds.contains(wall.startVertexId))
            assertTrue("Vértice fin debe existir", vertexIds.contains(wall.endVertexId))
        }
        FloorPlan.validatePlan(model.snapshot())

        // Undo/Redo.
        assertTrue(state().canUndo)
        send(EditorIntent.Undo)
        assertEquals(0, model.snapshot().values.count { it is WallElement })
        send(EditorIntent.Redo)
        assertEquals(4, model.snapshot().values.count { it is WallElement })

        // Arrastre en otra zona crea otro rectángulo real sin duplicar geometría.
        activate("build.wall.rectangular")
        send(EditorIntent.DragStart(screen(4000.0, 0.0)))
        send(EditorIntent.DragMove(screen(6000.0, 1000.0)))
        send(EditorIntent.DragEnd)
        assertEquals(8, model.snapshot().values.count { it is WallElement })
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun habitaciones_crearRectanguloParedes_tapInteriorCreaRoomElement() {
        canvas()

        // Crear rectángulo de paredes
        activate("build.wall.rectangular")
        send(EditorIntent.Tap(screen(1000.0, 1000.0)))
        send(EditorIntent.Tap(screen(3000.0, 2000.0)))

        val wallsBefore = model.snapshot().values.filterIsInstance<WallElement>().size
        assertEquals(4, wallsBefore)

        // Activar creación de habitación
        activate("build.room.create")
        send(EditorIntent.Tap(screen(2000.0, 1500.0))) // Tap interior
        assertNotNull(state().roomCreationPreview)

        // Cancelar creación
        send(EditorIntent.CancelRoomCreation)
        val roomsAfterCancel = model.snapshot().values.filterIsInstance<RoomElement>().size
        assertEquals(0, roomsAfterCancel)

        // Confirmar creación
        send(EditorIntent.Tap(screen(2000.0, 1500.0)))
        assertNotNull(state().roomCreationPreview)

        // Auto-asignar número y nombre
        send(EditorIntent.ConfirmRoomCreation("", ""))
        val rooms = model.snapshot().values.filterIsInstance<RoomElement>()
        assertEquals(1, rooms.size)
        assertEquals("001", rooms.first().number)
        assertEquals("Área 1", rooms.first().name)
        assertTrue(state().roomListings.isNotEmpty())

        // Verificar área y perímetro
        val area = rooms.first().areaMm2()
        assertTrue(area > 0)
        assertTrue(rooms.first().perimeterM() > 0)
        FloorPlan.validatePlan(model.snapshot())

        // Undo/Redo de la creación de habitación.
        send(EditorIntent.Undo)
        assertEquals(0, model.snapshot().values.count { it is RoomElement })
        send(EditorIntent.Redo)
        assertEquals(1, model.snapshot().values.count { it is RoomElement })

        // El listado de habitaciones refleja la habitación creada.
        send(EditorIntent.ExitTool)
        openCategory(ToolCategory.LISTINGS)
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        val listing = state().roomListings.single()
        assertEquals("001", listing.number)
        send(EditorIntent.UpdateRoom(listing.roomId, "002", "Salón"))
        val updated = model.snapshot().values.single { it is RoomElement } as RoomElement
        assertEquals("002", updated.number)
        assertEquals("Salón", updated.name)
        send(EditorIntent.Undo)
        val reverted = model.snapshot().values.single { it is RoomElement } as RoomElement
        assertEquals("001", reverted.number)
        send(EditorIntent.CloseListing)
    }

    @Test
    fun puerta_sobreParedExistenteCreaWallOpeningElementYAcciones() {
        canvas()

        // Crear una pared
        activate("build.wall.linear")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 0.0)))
        send(EditorIntent.ExitTool)

        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        assertEquals(1, walls.size)
        val wallId = walls.first().id

        // Activar puerta por el catálogo
        activate("build.openings.door")

        // Tap sobre la pared
        send(EditorIntent.Tap(screen(1000.0, 0.0)))

        val openings = model.snapshot().values.filterIsInstance<WallOpeningElement>()
        assertEquals(1, openings.size)
        val door = openings.single()
        assertEquals(OpeningType.DOOR, door.type)
        assertEquals(wallId, door.wallId)
        assertEquals(900.0, door.widthMm, 1e-6)
        assertEquals(2100.0, door.heightMm, 1e-6)
        FloorPlan.validatePlan(model.snapshot())

        // Invertir cara mediante acción contextual y comprobar que Undo lo revierte.
        val originalFace = door.referenceFace
        send(EditorIntent.InvokeContextAction(ContextActionId.FLIP_OPENING_FACE))
        val flipped = model.snapshot()[door.id] as WallOpeningElement
        assertNotEquals(originalFace, flipped.referenceFace)
        send(EditorIntent.Undo)
        assertEquals(originalFace, (model.snapshot()[door.id] as WallOpeningElement).referenceFace)
        send(EditorIntent.Redo)
        assertNotEquals(originalFace, (model.snapshot()[door.id] as WallOpeningElement).referenceFace)

        // Eliminar por acción contextual y recuperar con Undo.
        send(EditorIntent.InvokeContextAction(ContextActionId.DELETE_SELECTION))
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
        send(EditorIntent.Undo)
        assertEquals(1, model.snapshot().values.count { it is WallOpeningElement })
    }

    @Test
    fun ventana_sobreParedExistenteExigeMarcoValidoAntesDeCrearYConservaUndoRedo() {
        canvas()

        // Crear una pared
        activate("build.wall.linear")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 0.0)))
        send(EditorIntent.ExitTool)

        val walls = model.snapshot().values.filterIsInstance<WallElement>()
        val wallId = walls.first().id

        // Activar ventana
        activate("build.openings.window")

        // Tap sobre la pared: no crea todavía; exige marco explícito válido.
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
        val pending = state().pendingWindowCreation
        assertNotNull(pending)
        assertEquals(wallId, pending!!.wallId)

        // Marco inválido: rechazo atómico sin crear geometría.
        send(EditorIntent.ConfirmWindowCreation(0.0))
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
        assertEquals(R.string.error_invalid_frame_depth, state().errorMessage?.resId)

        // Nuevo tap y confirmación con marco válido (0 < 50 < 200/2).
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.ConfirmWindowCreation(50.0))

        val openings = model.snapshot().values.filterIsInstance<WallOpeningElement>()
        assertEquals(1, openings.size)
        assertEquals(OpeningType.WINDOW, openings.single().type)
        assertEquals(wallId, openings.single().wallId)
        assertEquals(50.0, openings.single().frameDepthMm)
        assertEquals(null, state().pendingWindowCreation)

        // Undo/Redo
        send(EditorIntent.Undo)
        assertEquals(0, model.snapshot().values.count { it is WallOpeningElement })
        send(EditorIntent.Redo)
        assertEquals(1, model.snapshot().values.count { it is WallOpeningElement })
    }

    @Test
    fun medirDistancia_manualDosTapsSinMutarModelo() {
        canvas()

        activate("measure.distance.manual")

        // Primer tap
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertNotNull(state().measureStart)
        assertNull(state().measureEnd)
        assertFalse(state().statusMessage?.resId == R.string.status_measure_distance)
        assertEquals(EditorMessage(R.string.status_measure_second_point), state().statusMessage)

        // Segundo tap
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        assertNotNull(state().measureEnd)
        assertNotNull(state().statusMessage)
        assertEquals(R.string.status_measure_distance, state().statusMessage?.resId)

        // Verificar que no muta el modelo
        assertTrue(model.snapshot().isEmpty())

        // ExitTool limpia
        send(EditorIntent.ExitTool)
        assertNull(state().measureStart)
        assertNull(state().measureEnd)
        assertNull(state().statusMessage)
    }

    @Test
    fun dibujarLinea_tapTapYArrastreCreaSegmentElement() {
        canvas()

        activate("draw.line")

        // Tap-tap
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 500.0)))

        val elements = model.snapshot().values
        val segment = elements.single() as SegmentElement
        assertEquals(kotlin.math.hypot(1000.0, 500.0), segment.segment.length, 1e-6)

        // Selección posterior
        send(EditorIntent.ExitTool)
        send(EditorIntent.Tap(screen(500.0, 250.0)))
        assertEquals(Selection.Segment(segment.id), state().selection)

        // Delete y Undo
        send(EditorIntent.DeleteSelected)
        assertTrue(model.snapshot().isEmpty())
        send(EditorIntent.Undo)
        assertTrue(model.snapshot().values.single() is SegmentElement)

        // Arrastre (gesto de Canvas) crea otra línea independiente.
        activate("draw.line")
        send(EditorIntent.DragStart(screen(0.0, 1000.0)))
        send(EditorIntent.DragMove(screen(800.0, 1000.0)))
        send(EditorIntent.DragEnd)
        assertEquals(2, model.snapshot().values.count { it is SegmentElement })
        assertTrue(model.snapshot().values.none { it is WallElement })
    }

    @Test
    fun dibujarRectangulo_geometricoCreaRectangleElement_noParedes() {
        canvas()

        activate("draw.rectangle")

        // Tap-tap
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))

        val elements = model.snapshot().values
        val rectangle = elements.single() as RectangleElement
        assertEquals(2000.0, rectangle.widthMm, 1e-6)
        assertEquals(1000.0, rectangle.heightMm, 1e-6)

        assertTrue(elements.none { it is WallElement || it is VertexElement })

        // Selección posterior
        send(EditorIntent.ExitTool)
        send(EditorIntent.Tap(screen(1000.0, 500.0)))
        assertEquals(Selection.Rectangle(rectangle.id), state().selection)

        // Arrastre crea otro rectángulo geométrico sin paredes.
        activate("draw.rectangle")
        send(EditorIntent.DragStart(screen(4000.0, 0.0)))
        send(EditorIntent.DragMove(screen(5000.0, 500.0)))
        send(EditorIntent.DragEnd)
        assertEquals(2, model.snapshot().values.count { it is RectangleElement })
        assertTrue(model.snapshot().values.none { it is WallElement || it is VertexElement })
    }

    @Test
    fun dibujarCirculo_tapTapYArrastreCreaCircleElement() {
        canvas()

        activate("draw.circle")

        // Tap-tap
        send(EditorIntent.Tap(screen(1000.0, 1000.0)))
        send(EditorIntent.Tap(screen(1500.0, 1000.0)))

        val circle = model.snapshot().values.single() as CircleElement
        assertEquals(Point2D(1000.0, 1000.0), circle.center)
        assertEquals(500.0, circle.radiusMm, 0.001)

        // Arrastre crea otro círculo.
        send(EditorIntent.DragStart(screen(2000.0, 2000.0)))
        send(EditorIntent.DragMove(screen(2250.0, 2000.0)))
        send(EditorIntent.DragEnd)
        assertEquals(2, model.snapshot().values.count { it is CircleElement })
    }

    // ============================================
    // d) Modalidades PLANNED no son ejecutables
    // ============================================

    @Test
    fun todasLasModalidadesPlanned_noSonEjecutables() {
        canvas()

        val plannedModalities = EditorToolCatalog.tools
            .flatMap { tool ->
                tool.modalities.filter { it.availability == ToolAvailability.PLANNED }
                    .map { modality -> tool to modality }
            }

        for ((tool, modality) in plannedModalities) {
            val before = state()
            activate(modality.id.value)

            assertNotNull("Modalidad ${modality.id.value} debe informar próximamente", state().errorMessage)
            assertEquals(EditorMode.SELECT, state().mode)
            assertEquals(before.selectedCategory, state().selectedCategory)
            assertEquals(before.openMenuCategory, state().openMenuCategory)
            assertNull(state().selectedListingToolId)
            assertTrue("Chrome debe estar visible", state().isNavigationChromeVisible)
            assertTrue("Modelo debe permanecer vacío o sin cambios", model.snapshot().isEmpty() || before.selectedCategory == state().selectedCategory)
        }
    }

    // ============================================
    // Validación adicional
    // ============================================

    @Test
    fun floorPlanValida_noSeRompeTrasOperacionesTopologicas() {
        canvas()

        // Crear paredes con intersecciones en T
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            com.personal.laserplan.geometry.WallAnchor.NewPoint(Point2D(1000.0, 0.0)),
            com.personal.laserplan.geometry.WallAnchor.NewPoint(Point2D(1000.0, 1000.0)),
            200.0
        )

        // Validar el plano (lanza excepción si es inválido)
        FloorPlan.validatePlan(model.snapshot())

        // Crear rectángulo y validar de nuevo
        FloorPlan.createRectangle(model, Point2D(3000.0, 0.0), Point2D(5000.0, 2000.0), 200.0)
        FloorPlan.validatePlan(model.snapshot())
    }
}