package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.ContextActionId
import com.personal.laserplan.editor.navigation.EditorContextMenuModel
import com.personal.laserplan.editor.navigation.EditorToolCatalog
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.navigation.NavigationViewState
import com.personal.laserplan.editor.navigation.ToolActivation
import com.personal.laserplan.editor.navigation.ToolAvailability
import com.personal.laserplan.editor.navigation.ToolTarget
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.CircleElement
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RectangleElement
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.VertexElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EditorNavigationTest {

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

    @Test
    fun estadoInicialSinCategoriaSeleccionadaNiMenuAbierto() {
        assertEquals(
            listOf(
                R.string.category_edit,
                R.string.category_build,
                R.string.category_measure,
                R.string.category_drawing,
                R.string.category_listings
            ),
            ToolCategory.values().map { it.label.resId }
        )
        assertEquals(
            listOf(
                ToolCategory.EDIT,
                ToolCategory.BUILD,
                ToolCategory.MEASURE,
                ToolCategory.DRAWING,
                ToolCategory.LISTINGS
            ),
            EditorToolCatalog.categories
        )
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertNull(state().contextMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertFalse(state().isRoomsListingOpen)
        assertNull(state().selectedListingToolId)
        assertNull(state().expandedToolId)
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)
    }

    @Test
    fun taxonomiaDefinitivaAgrupacionesYDisponibilidadHonesta() {
        val editTools = EditorToolCatalog.toolsIn(ToolCategory.EDIT)
        val select = editTools.single { it.label.resId == R.string.nav_tool_edit_selection_label }
        assertEquals(
            listOf(
                R.string.nav_modality_edit_selection_direct_label,
                R.string.nav_modality_edit_selection_multiple_label
            ),
            select.modalities.map { it.label.resId }
        )
        assertEquals(EditorMode.SELECT, select.modalities.first().legacyMode)
        assertEquals(ToolAvailability.AVAILABLE, select.modalities.first().availability)
        assertEquals(EditorMode.SELECT_MULTIPLE, select.modalities.last().legacyMode)
        assertEquals(ToolAvailability.AVAILABLE, select.modalities.last().availability)

        val transform = editTools.single { it.label.resId == R.string.nav_tool_edit_transform_label }
        assertEquals(
            listOf(
                R.string.nav_modality_edit_transform_move_label,
                R.string.nav_modality_edit_transform_copy_label,
                R.string.nav_modality_edit_transform_rotate_label,
                R.string.nav_modality_edit_transform_mirror_label
            ),
            transform.modalities.map { it.label.resId }
        )
        assertEquals(ToolAvailability.AVAILABLE, transform.availability)
        assertTrue(transform.modalities.all { it.availability == ToolAvailability.AVAILABLE })
        assertEquals(
            listOf(
                EditorMode.TRANSFORM_MOVE,
                EditorMode.TRANSFORM_COPY,
                EditorMode.TRANSFORM_ROTATE,
                EditorMode.TRANSFORM_MIRROR
            ),
            transform.modalities.map { it.legacyMode }
        )
        val modify = editTools.single { it.label.resId == R.string.nav_tool_edit_modify_label }
        assertEquals(
            listOf(
                R.string.nav_modality_edit_modify_trim_label,
                R.string.nav_modality_edit_modify_extend_label,
                R.string.nav_modality_edit_modify_offset_label
            ),
            modify.modalities.map { it.label.resId }
        )
        assertEquals(ToolAvailability.AVAILABLE, modify.availability)
        assertTrue(modify.modalities.all { it.availability == ToolAvailability.AVAILABLE })
        assertEquals(
            listOf(
                EditorMode.MODIFY_TRIM,
                EditorMode.MODIFY_EXTEND,
                EditorMode.MODIFY_OFFSET
            ),
            modify.modalities.map { it.legacyMode }
        )

        val buildTools = EditorToolCatalog.toolsIn(ToolCategory.BUILD)
        val walls = buildTools.single { it.label.resId == R.string.nav_tool_build_wall_label }
        assertEquals(ToolActivation.CANVAS, walls.activation)
        assertEquals(ToolTarget.ARCHITECTURAL_OBJECT, walls.target)
        assertEquals(
            listOf(
                R.string.nav_modality_build_wall_linear_label,
                R.string.nav_modality_build_wall_rectangular_label
            ),
            walls.modalities.map { it.label.resId }
        )
        assertEquals(
            listOf(EditorMode.WALL, EditorMode.RECTANGLE),
            walls.modalities.map { it.legacyMode }
        )
        val openings = buildTools.single { it.label.resId == R.string.nav_tool_build_openings_label }
        assertEquals(
            listOf(
                R.string.nav_modality_build_openings_door_label,
                R.string.nav_modality_build_openings_window_label
            ),
            openings.modalities.map { it.label.resId }
        )
        assertEquals(
            listOf(EditorMode.DOOR, EditorMode.WINDOW),
            openings.modalities.map { it.legacyMode }
        )
        assertEquals(
            R.string.nav_tool_build_room_label,
            buildTools.single { it.id == EditorToolId("build.room") }.label.resId
        )
        listOf(
            R.string.nav_tool_build_floor_label,
            R.string.nav_tool_build_roof_label,
            R.string.nav_tool_build_pillars_label,
            R.string.nav_tool_build_stairs_label
        ).forEach { labelRes ->
            val tool = buildTools.single { it.label.resId == labelRes }
            assertEquals(ToolAvailability.PLANNED, tool.availability)
            assertEquals(ToolTarget.ARCHITECTURAL_OBJECT, tool.target)
            assertTrue(tool.modalities.all { it.availability == ToolAvailability.PLANNED })
        }

        val measureTools = EditorToolCatalog.toolsIn(ToolCategory.MEASURE)
        assertEquals(R.string.nav_tool_measure_distance_label, measureTools.first().label.resId)
        assertTrue(measureTools.any { it.id == EditorToolId("measure.distance") })
        val dimensions = measureTools.single { it.label.resId == R.string.nav_tool_measure_dimensions_label }
        assertEquals(
            listOf(
                R.string.nav_modality_measure_dimensions_linear_label,
                R.string.nav_modality_measure_dimensions_aligned_label,
                R.string.nav_modality_measure_dimensions_angular_label,
                R.string.nav_modality_measure_dimensions_radial_label,
                R.string.nav_modality_measure_dimensions_diametral_label
            ),
            dimensions.modalities.map { it.label.resId }
        )
        assertEquals(ToolAvailability.AVAILABLE, dimensions.availability)
        assertEquals(
            listOf(
                ToolAvailability.AVAILABLE,
                ToolAvailability.AVAILABLE,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED
            ),
            dimensions.modalities.map { it.availability }
        )
        assertEquals(
            listOf(EditorMode.DIMENSION_LINEAR, EditorMode.DIMENSION_ALIGNED),
            dimensions.modalities.take(2).map { it.legacyMode }
        )
        assertTrue(measureTools.any { it.label.resId == R.string.nav_tool_measure_surfaces_label && it.availability == ToolAvailability.PLANNED })
        assertTrue(measureTools.any { it.label.resId == R.string.nav_tool_measure_perimeters_label && it.availability == ToolAvailability.PLANNED })
        assertTrue(measureTools.any { it.label.resId == R.string.nav_tool_measure_laser_label && it.availability == ToolAvailability.PLANNED })

        val shapes = EditorToolCatalog.toolsIn(ToolCategory.DRAWING).single()
        assertEquals(R.string.nav_tool_draw_shapes_label, shapes.label.resId)
        assertEquals(ToolTarget.GEOMETRY, shapes.target)
        assertEquals(
            listOf(
                R.string.nav_modality_draw_line_label,
                R.string.nav_modality_draw_rectangle_label,
                R.string.nav_modality_draw_circle_label,
                R.string.nav_modality_draw_polyline_label,
                R.string.nav_modality_draw_arc_label,
                R.string.nav_modality_draw_polygon_label,
                R.string.nav_modality_draw_ellipse_label
            ),
            shapes.modalities.map { it.label.resId }
        )
        assertEquals(
            listOf(
                ToolAvailability.AVAILABLE,
                ToolAvailability.AVAILABLE,
                ToolAvailability.AVAILABLE,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED
            ),
            shapes.modalities.map { it.availability }
        )
        val drawRectangle = shapes.modalities.single { it.label.resId == R.string.nav_modality_draw_rectangle_label }
        assertEquals(EditorMode.GEOMETRY_RECTANGLE, drawRectangle.legacyMode)
        assertTrue(drawRectangle.legacyMode != EditorMode.RECTANGLE)

        val listings = EditorToolCatalog.toolsIn(ToolCategory.LISTINGS)
        assertEquals(
            listOf(
                R.string.nav_tool_listings_rooms_label,
                R.string.nav_tool_listings_surfaces_label,
                R.string.nav_tool_listings_perimeters_label,
                R.string.nav_tool_listings_openings_label,
                R.string.nav_tool_listings_pillars_label,
                R.string.nav_tool_listings_materials_label,
                R.string.nav_tool_listings_measurements_label,
                R.string.nav_tool_listings_reports_label
            ),
            listings.map { it.label.resId }
        )
        assertTrue(listings.all { it.category == ToolCategory.LISTINGS })
        assertTrue(listings.all { it.activation == ToolActivation.PANEL })
        assertTrue(listings.all { it.target == ToolTarget.LISTING })
        assertEquals(1, listings.count { it.availability == ToolAvailability.AVAILABLE })
        assertEquals(R.string.nav_tool_listings_rooms_label, listings.first().label.resId)
        assertTrue(listings.drop(1).all { it.availability == ToolAvailability.PLANNED })
    }

    @Test
    fun tocarCategoriaSoloAbreOCierraMenuSinActivarHerramientaNiContenido() {
        canvas()
        val initial = state()

        send(EditorIntent.SetToolCategory(ToolCategory.BUILD))
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertEquals(ToolCategory.BUILD, state().openMenuCategory)
        assertEquals(ToolCategory.BUILD, state().contextMenuCategory)
        assertTrue(state().isContextMenuOpen)
        assertEquals(initial.mode, state().mode)
        assertEquals(initial.selection, state().selection)
        assertNull(state().expandedToolId)
        assertNull(state().selectedListingToolId)
        assertFalse(state().isRoomsListingOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(model.snapshot().isEmpty())

        // Tocar la misma categoría cierra el menú y deselecciona la categoría.
        send(EditorIntent.SetToolCategory(ToolCategory.BUILD))
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertEquals(EditorMode.SELECT, state().mode)

        // Cambiar de categoría mantiene el modo y solo cambia el menú abierto.
        send(EditorIntent.SetToolCategory(ToolCategory.EDIT))
        assertEquals(ToolCategory.EDIT, state().selectedCategory)
        assertEquals(ToolCategory.EDIT, state().openMenuCategory)
        send(EditorIntent.SetToolCategory(ToolCategory.MEASURE))
        assertEquals(ToolCategory.MEASURE, state().selectedCategory)
        assertEquals(ToolCategory.MEASURE, state().openMenuCategory)
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)

        send(EditorIntent.CloseMenu)
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
    }

    @Test
    fun listadosSoloMuestraContenidoAlSeleccionarExpresamenteUnListado() {
        canvas()
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertEquals(EditorMode.SELECT, state().mode)
        assertNull(state().selectedListingToolId)
        assertFalse(state().isRoomsListingOpen)
        assertTrue(state().isNavigationChromeVisible)

        // Modalidad planificada: no abre contenido ni muta el estado.
        send(EditorIntent.ActivateModality(EditorToolId("listings.surfaces.view")))
        assertNotNull(state().errorMessage)
        assertNull(state().selectedListingToolId)
        assertFalse(state().isRoomsListingOpen)

        // Selección expresa del listado disponible.
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(EditorToolCatalog.roomsListingModalityId, state().selectedListingToolId)
        assertTrue(state().isRoomsListingOpen)
        assertNull(state().errorMessage)
        assertTrue(model.snapshot().isEmpty())

        send(EditorIntent.CloseListing)
        assertNull(state().selectedListingToolId)
        assertFalse(state().isRoomsListingOpen)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)

        // Volver a activar el mismo listado lo cierra (toggle); cerrar menú limpia todo.
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        send(EditorIntent.CloseMenu)
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertNull(state().selectedListingToolId)
        assertFalse(state().isRoomsListingOpen)

        // Cambiar de categoría cierra el listado abierto.
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        send(EditorIntent.SetToolCategory(ToolCategory.BUILD))
        assertNull(state().selectedListingToolId)
        assertFalse(state().isRoomsListingOpen)
    }

    @Test
    fun abrirGruposYActivarModalidadesEjecutaComportamientoReal() {
        canvas()
        openCategory(ToolCategory.BUILD)
        send(EditorIntent.ExpandTool(EditorToolId("build.wall")))
        assertEquals(EditorToolId("build.wall"), state().expandedToolId)
        val expandedModel = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.BUILD,
                mode = state().mode,
                expandedToolId = state().expandedToolId
            )
        )
        val wallItem = expandedModel.tools.single { it.tool.id == EditorToolId("build.wall") }
        assertTrue(wallItem.expanded)
        assertEquals(
            listOf(
                R.string.nav_modality_build_wall_linear_label,
                R.string.nav_modality_build_wall_rectangular_label
            ),
            wallItem.modalities.map { it.modality.label.resId }
        )

        activate("build.wall.linear")
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertFalse(state().isNavigationChromeVisible)
        assertEquals(
            R.string.nav_tool_build_wall_label,
            state().activeCanvasTool?.label?.resId
        )
        assertEquals(
            R.string.nav_modality_build_wall_linear_label,
            state().activeCanvasModality?.label?.resId
        )
        assertNull(state().expandedToolId)

        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)

        activate("build.wall.rectangular")
        assertEquals(EditorMode.RECTANGLE, state().mode)
        send(EditorIntent.ExitTool)

        activate("build.room.create")
        assertEquals(EditorMode.ROOM, state().mode)
        send(EditorIntent.ExitTool)

        activate("build.openings.door")
        assertEquals(EditorMode.DOOR, state().mode)
        send(EditorIntent.ExitTool)

        activate("build.openings.window")
        assertEquals(EditorMode.WINDOW, state().mode)
        send(EditorIntent.ExitTool)

        // Expandir un grupo planificado permite consultar sus modalidades.
        openCategory(ToolCategory.MEASURE)
        send(EditorIntent.ExpandTool(EditorToolId("measure.dimensions")))
        assertEquals(EditorToolId("measure.dimensions"), state().expandedToolId)
        val dimModel = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.MEASURE,
                mode = state().mode,
                expandedToolId = state().expandedToolId
            )
        )
        val dimItem = dimModel.tools.single { it.tool.id == EditorToolId("measure.dimensions") }
        assertTrue(dimItem.expanded)
        assertEquals(5, dimItem.modalities.size)
        assertEquals(
            listOf(
                ToolAvailability.AVAILABLE,
                ToolAvailability.AVAILABLE,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED,
                ToolAvailability.PLANNED
            ),
            dimItem.modalities.map { it.modality.availability }
        )
        send(EditorIntent.ExpandTool(EditorToolId("measure.dimensions")))
        assertNull(state().expandedToolId)
    }

    @Test
    fun accionesContextualesSoloEnEditarYSegunSeleccionEHistorial() {
        val editWithoutContext = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.EDIT,
                mode = EditorMode.SELECT,
                selection = Selection.None,
                canUndo = false,
                canRedo = false
            )
        )
        assertTrue(editWithoutContext.tools.any { it.tool.label.resId == R.string.nav_tool_edit_selection_label })
        assertTrue(editWithoutContext.tools.any { it.tool.label.resId == R.string.nav_tool_edit_transform_label })
        assertTrue(editWithoutContext.tools.any { it.tool.label.resId == R.string.nav_tool_edit_modify_label })
        assertTrue(editWithoutContext.actions.isEmpty())

        val wallSelection = Selection.Wall(GeometryId.generate())
        val withWall = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.EDIT,
                mode = EditorMode.SELECT,
                selection = wallSelection
            )
        )
        assertEquals(
            listOf(
                ContextActionId.DELETE_SELECTION,
                ContextActionId.REVERSE_WALL
            ),
            withWall.actions.map { it.id }
        )

        val openingSelection = Selection.Opening(GeometryId.generate())
        val withOpeningHistory = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.EDIT,
                mode = EditorMode.SELECT,
                selection = openingSelection,
                canUndo = true,
                canRedo = true,
                undoLabel = EditorMessage(R.string.undo_create_wall),
                redoLabel = EditorMessage(R.string.undo_create_wall)
            )
        )
        assertEquals(
            listOf(
                ContextActionId.DELETE_SELECTION,
                ContextActionId.FLIP_OPENING_FACE,
                ContextActionId.UNDO,
                ContextActionId.REDO
            ),
            withOpeningHistory.actions.map { it.id }
        )
        assertEquals(
            EditorMessage(
                R.string.action_undo_with_label,
                listOf(EditorMessage(R.string.undo_create_wall))
            ),
            withOpeningHistory.actions.single { it.id == ContextActionId.UNDO }.label
        )
        assertTrue(withOpeningHistory.actions.all { it.enabled })

        // Construir, Medir, Dibujar y Listados no muestran apartado de acciones.
        listOf(
            ToolCategory.BUILD,
            ToolCategory.MEASURE,
            ToolCategory.DRAWING,
            ToolCategory.LISTINGS
        ).forEach { category ->
            val model = EditorContextMenuModel.build(
                NavigationViewState(
                    category = category,
                    mode = EditorMode.SELECT,
                    selection = openingSelection,
                    canUndo = true,
                    canRedo = true
                )
            )
            assertTrue("Acciones inesperadas en ${category.label}", model.actions.isEmpty())
        }
    }

    @Test
    fun herramientasPlanificadasNoSonEjecutablesNiMutanEstado() {
        canvas()
        send(EditorIntent.SetToolCategory(ToolCategory.BUILD))
        val before = state()
        listOf(
            "build.floor.create",
            "build.roof.create",
            "build.stairs.create",
            "measure.dimensions.angular",
            "measure.surface.manual",
            "measure.perimeter.manual",
            "measure.laser.ble",
            "draw.polyline",
            "draw.arc",
            "draw.polygon",
            "draw.ellipse",
            "listings.surfaces.view",
            "listings.reports.view"
        ).forEach { modalityId ->
            send(EditorIntent.ActivateModality(EditorToolId(modalityId)))
            assertNotNull("$modalityId debe informar próximamente", state().errorMessage)
            assertEquals(EditorMode.SELECT, state().mode)
            assertEquals(before.selectedCategory, state().selectedCategory)
            assertEquals(before.openMenuCategory, state().openMenuCategory)
            assertNull(state().selectedListingToolId)
            assertTrue(state().isNavigationChromeVisible)
            assertTrue(model.snapshot().isEmpty())
        }
    }

    @Test
    fun estadoDerivadoDeChromeYHudAlActivarHerramientas() {
        canvas()
        assertTrue(state().isNavigationChromeVisible)
        assertFalse(state().isCanvasToolActive)

        activate("build.wall.linear")
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertTrue(state().isCanvasToolActive)
        assertFalse(state().isNavigationChromeVisible)
        assertEquals(
            R.string.nav_tool_build_wall_label,
            state().activeCanvasTool?.label?.resId
        )
        assertEquals(
            R.string.nav_modality_build_wall_linear_label,
            state().activeCanvasModality?.label?.resId
        )

        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)

        activate("draw.rectangle")
        assertEquals(EditorMode.GEOMETRY_RECTANGLE, state().mode)
        assertEquals(ToolCategory.DRAWING, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertFalse(state().isNavigationChromeVisible)
        assertEquals(ToolTarget.GEOMETRY, state().activeCanvasTool?.target)
        send(EditorIntent.ExitTool)

        openCategory(ToolCategory.LISTINGS)
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(state().isRoomsListingOpen)
    }

    @Test
    fun tocarCategoriaConHerramientaActivaNoActivaOtraHerramienta() {
        canvas()
        openCategory(ToolCategory.BUILD)
        activate("build.wall.linear")
        assertFalse(state().isNavigationChromeVisible)

        // Navegación programática: no cambia el modo activo ni la herramienta.
        send(EditorIntent.SetToolCategory(ToolCategory.DRAWING))
        assertEquals(ToolCategory.DRAWING, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertEquals(EditorMode.WALL, state().mode)
        assertFalse(state().isNavigationChromeVisible)
        assertFalse(state().isContextMenuOpen)

        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.DRAWING, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)
    }

    @Test
    fun dibujarRectanguloCreaGeometriaIndependienteSinParedes() {
        canvas()
        activate("draw.rectangle")
        assertTrue(state().isCanvasToolActive)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))
        assertNull(state().errorMessage)

        val elements = model.snapshot().values
        val rectangle = elements.single() as RectangleElement
        assertEquals(2000.0, rectangle.widthMm, 1e-6)
        assertEquals(1000.0, rectangle.heightMm, 1e-6)
        assertTrue(elements.none { it is WallElement || it is VertexElement })
        assertEquals(2_000_000.0, rectangle.areaMm2(), 1e-6)

        send(EditorIntent.ExitTool)
        send(EditorIntent.Tap(screen(1000.0, 500.0)))
        assertEquals(Selection.Rectangle(rectangle.id), state().selection)

        send(EditorIntent.DeleteSelected)
        assertTrue(model.snapshot().isEmpty())
        send(EditorIntent.Undo)
        assertTrue(model.snapshot().values.single() is RectangleElement)
    }

    @Test
    fun construirParedesRectangularCreaParedesRealesYUsoUndoRedo() {
        canvas()
        openCategory(ToolCategory.BUILD)
        activate("build.wall.rectangular")
        assertEquals(EditorMode.RECTANGLE, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))
        assertNull(state().errorMessage)

        val elements = model.snapshot().values
        assertEquals(4, elements.count { it is WallElement })
        assertEquals(4, elements.count { it is VertexElement })
        assertTrue(elements.none { it is RectangleElement })
        assertTrue(state().canUndo)

        send(EditorIntent.Undo)
        assertTrue(model.snapshot().isEmpty())
        send(EditorIntent.Redo)
        assertEquals(4, model.snapshot().values.count { it is WallElement })
    }

    @Test
    fun dibujarLineaYCirculoCreanPrimitivasIndependientes() {
        canvas()
        activate("draw.line")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 500.0)))
        assertNull(state().errorMessage)
        val segment = model.snapshot().values.single() as SegmentElement
        assertEquals(kotlin.math.hypot(1000.0, 500.0), segment.segment.length, 1e-6)
        assertTrue(model.snapshot().values.none { it is WallElement })
        send(EditorIntent.ExitTool)
        send(EditorIntent.Tap(screen(500.0, 250.0)))
        assertEquals(Selection.Segment(segment.id), state().selection)
        send(EditorIntent.DeleteSelected)
        send(EditorIntent.ExitTool)

        activate("draw.circle")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(500.0, 0.0)))
        assertNull(state().errorMessage)
        assertTrue(model.snapshot().values.single() is CircleElement)
    }

    @Test
    fun exitToolYCloseMenuLogicaDeRetrocesoSegura() {
        canvas()
        openCategory(ToolCategory.BUILD)
        activate("build.wall.linear")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertTrue(state().isDraftActive)
        send(EditorIntent.CancelDraft)
        assertFalse(state().isDraftActive)
        assertEquals(EditorMode.WALL, state().mode)
        assertFalse(state().isNavigationChromeVisible)

        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertTrue(state().isDraftActive)
        send(EditorIntent.ExitTool)
        assertFalse(state().isDraftActive)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.BUILD, state().selectedCategory)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(model.snapshot().isEmpty())

        // Cerrar menú y listado de forma explícita.
        send(EditorIntent.SetToolCategory(ToolCategory.LISTINGS))
        send(EditorIntent.ActivateModality(EditorToolCatalog.roomsListingModalityId))
        assertTrue(state().isRoomsListingOpen)
        assertNull(state().openMenuCategory)
        assertFalse(state().isContextMenuOpen)
        send(EditorIntent.CloseListing)
        assertFalse(state().isRoomsListingOpen)
        assertEquals(ToolCategory.LISTINGS, state().selectedCategory)
        send(EditorIntent.CloseMenu)
        assertNull(state().selectedCategory)
        assertNull(state().openMenuCategory)
    }

    @Test
    fun ocultarChromeNoPierdeViewportEscalaNiBorradorAlRedimensionar() {
        canvas(1000.0, 1000.0)
        send(EditorIntent.Zoom(1.5, ScreenPoint(500.0, 500.0)))
        send(EditorIntent.Pan(20.0, -15.0))
        val before = state().viewport

        activate("build.wall.linear")
        send(EditorIntent.Tap(screen(100.0, 100.0)))
        val draftStart = state().wallChainStart
        assertNotNull(draftStart)
        assertFalse(state().isNavigationChromeVisible)

        send(EditorIntent.SetCanvasSize(1000.0, 940.0))
        val resized = state().viewport
        assertEquals(before.center, resized.center)
        assertEquals(before.scalePxPerMm, resized.scalePxPerMm, 0.0)
        assertEquals(940.0, resized.heightPx, 0.0)
        assertEquals(draftStart, state().wallChainStart)
        assertFalse(state().isNavigationChromeVisible)

        send(EditorIntent.ExitTool)
        assertTrue(state().isNavigationChromeVisible)
        assertEquals(before.center, state().viewport.center)
        assertEquals(before.scalePxPerMm, state().viewport.scalePxPerMm, 0.0)
    }

    @Test
    fun accionesContextualesEjecutanUndoRedoYEliminarPorIntent() {
        canvas()
        activate("draw.line")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(1000.0, 0.0)))
        send(EditorIntent.ExitTool)
        assertTrue(state().canUndo)

        send(EditorIntent.InvokeContextAction(ContextActionId.UNDO))
        assertTrue(model.snapshot().isEmpty())
        assertTrue(state().canRedo)

        send(EditorIntent.InvokeContextAction(ContextActionId.REDO))
        assertEquals(1, model.snapshot().size)

        val segmentId = model.snapshot().keys.single()
        send(EditorIntent.SetSelection(Selection.Segment(segmentId)))
        send(EditorIntent.InvokeContextAction(ContextActionId.DELETE_SELECTION))
        assertTrue(model.snapshot().isEmpty())
    }
}
