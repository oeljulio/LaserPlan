package com.personal.laserplan.editor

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

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun categoriasExactasEnOrdenObligatorio() {
        assertEquals(
            listOf("Editar", "Objetos", "Medir", "Dibujar", "Listados"),
            ToolCategory.values().map { it.label }
        )
        assertEquals(
            listOf(
                ToolCategory.EDIT,
                ToolCategory.OBJECTS,
                ToolCategory.MEASURE,
                ToolCategory.DRAWING,
                ToolCategory.LISTINGS
            ),
            EditorToolCatalog.categories
        )
        assertEquals(ToolCategory.EDIT, state().toolCategory)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)
    }

    @Test
    fun catalogoAgrupaModalidadesYRespetaObjetivos() {
        val objectsTools = EditorToolCatalog.toolsIn(ToolCategory.OBJECTS)
        val wall = objectsTools.single { it.label == "Pared" }
        assertEquals(ToolActivation.CANVAS, wall.activation)
        assertEquals(ToolTarget.ARCHITECTURAL_OBJECT, wall.target)
        assertTrue(wall.isGrouped)
        assertEquals(listOf("Lineal", "Rectangular"), wall.modalities.map { it.label })
        assertEquals(
            listOf(EditorMode.WALL, EditorMode.RECTANGLE),
            wall.modalities.map { it.legacyMode }
        )

        val drawTools = EditorToolCatalog.toolsIn(ToolCategory.DRAWING)
        val shapes = drawTools.single { it.label == "Formas" }
        assertEquals(ToolTarget.GEOMETRY, shapes.target)
        val rectangle = shapes.modalities.single { it.label == "Rectángulo" }
        assertEquals(EditorMode.GEOMETRY_RECTANGLE, rectangle.legacyMode)
        assertTrue(rectangle.legacyMode != EditorMode.RECTANGLE)
        assertEquals(
            listOf("Línea", "Rectángulo", "Círculo", "Polilínea", "Arco", "Polígono", "Elipse"),
            shapes.modalities.map { it.label }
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

        val measureTools = EditorToolCatalog.toolsIn(ToolCategory.MEASURE)
        assertTrue(measureTools.any { it.id == EditorToolId("measure.distance") })
        val dimensions = measureTools.single { it.label == "Cotas" }
        assertEquals(
            listOf("Lineal", "Alineada", "Angular", "Radial", "Diametral"),
            dimensions.modalities.map { it.label }
        )
        assertTrue(dimensions.modalities.all { it.availability == ToolAvailability.PLANNED })
        assertTrue(measureTools.any { it.label == "Áreas y perímetros" })
        assertTrue(measureTools.any { it.label == "Medición láser BLE" })

        val editTools = EditorToolCatalog.toolsIn(ToolCategory.EDIT)
        val transform = editTools.single { it.label == "Transformar" }
        assertEquals(
            listOf("Mover", "Copiar", "Girar", "Reflejar"),
            transform.modalities.map { it.label }
        )
        val modify = editTools.single { it.label == "Recortar y alargar" }
        assertEquals(
            listOf("Recortar", "Alargar", "Offset"),
            modify.modalities.map { it.label }
        )

        val listings = EditorToolCatalog.toolsIn(ToolCategory.LISTINGS)
        assertTrue(listings.isNotEmpty())
        assertTrue(listings.all { it.category == ToolCategory.LISTINGS })
        assertTrue(listings.all { it.activation == ToolActivation.PANEL })
        assertEquals(
            "Habitaciones, superficies y perímetros",
            listings.first().label
        )
        assertTrue(listings.any { it.label == "Puertas y ventanas" })
        assertTrue(listings.any { it.label == "Pilares" })
        assertTrue(listings.any { it.label == "Materiales" })
        assertTrue(listings.any { it.label == "Mediciones" })
        assertTrue(listings.any { it.label == "Informes" })

        // Suelo, cubierta, pilares y escaleras quedan preparados sin fingir funcionalidad.
        listOf("Suelo", "Cubierta", "Pilares y columnas", "Escaleras").forEach { label ->
            val tool = objectsTools.single { it.label == label }
            assertEquals(ToolAvailability.PLANNED, tool.availability)
            assertTrue(tool.modalities.all { it.availability == ToolAvailability.PLANNED })
        }
    }

    @Test
    fun estadoDerivadoDeNavegacionOcultacionYHud() {
        canvas()
        assertTrue(state().isNavigationChromeVisible)
        assertFalse(state().isCanvasToolActive)

        activate("objects.wall.linear")
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(ToolCategory.OBJECTS, state().toolCategory)
        assertTrue(state().isCanvasToolActive)
        assertFalse(state().isNavigationChromeVisible)
        assertEquals("Pared", state().activeCanvasTool?.label)
        assertEquals("Lineal", state().activeCanvasModality?.label)

        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.OBJECTS, state().toolCategory)
        assertTrue(state().isNavigationChromeVisible)
        assertNull(state().activeCanvasTool)

        activate("draw.rectangle")
        assertEquals(EditorMode.GEOMETRY_RECTANGLE, state().mode)
        assertEquals(ToolCategory.DRAWING, state().toolCategory)
        assertFalse(state().isNavigationChromeVisible)
        assertEquals(ToolTarget.GEOMETRY, state().activeCanvasTool?.target)

        send(EditorIntent.ExitTool)
        activate("listings.rooms.view")
        assertEquals(ToolCategory.LISTINGS, state().toolCategory)
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)

        // Editar conserva chrome y Directa/planes están diferenciados.
        send(EditorIntent.SetToolCategory(ToolCategory.EDIT))
        assertTrue(state().isNavigationChromeVisible)
        send(EditorIntent.ActivateModality(EditorToolId("objects.floor.create")))
        assertNotNull(state().errorMessage)
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().isNavigationChromeVisible)
    }

    @Test
    fun menuContextualDerivadoDeCategoriaSeleccionYEstado() {
        val editBase = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.EDIT,
                mode = EditorMode.SELECT,
                selection = Selection.None,
                canUndo = false,
                canRedo = false
            )
        )
        assertEquals(ToolCategory.EDIT, editBase.category)
        assertTrue(editBase.tools.any { it.tool.label == "Selección" })
        assertTrue(editBase.tools.any { it.tool.label == "Transformar" })
        assertTrue(editBase.tools.any { it.tool.label == "Recortar y alargar" })
        val deleteDisabled = editBase.actions.single { it.id == ContextActionId.DELETE_SELECTION }
        assertFalse(deleteDisabled.enabled)
        assertNotNull(deleteDisabled.disabledReason)
        val flipDisabled = editBase.actions.single { it.id == ContextActionId.FLIP_OPENING_FACE }
        assertFalse(flipDisabled.enabled)
        assertFalse(editBase.actions.single { it.id == ContextActionId.UNDO }.enabled)
        assertFalse(editBase.actions.single { it.id == ContextActionId.REDO }.enabled)

        val opening = Selection.Opening(com.personal.laserplan.geometry.GeometryId.generate())
        val editWithSelection = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.EDIT,
                mode = EditorMode.SELECT,
                selection = opening,
                canUndo = true,
                canRedo = true,
                undoLabel = "Crear pared",
                redoLabel = "Crear pared"
            )
        )
        assertTrue(editWithSelection.actions.single { it.id == ContextActionId.DELETE_SELECTION }.enabled)
        assertTrue(editWithSelection.actions.single { it.id == ContextActionId.FLIP_OPENING_FACE }.enabled)
        val undo = editWithSelection.actions.single { it.id == ContextActionId.UNDO }
        assertTrue(undo.enabled)
        assertTrue(undo.label.contains("Crear pared"))
        assertTrue(editWithSelection.actions.single { it.id == ContextActionId.REDO }.enabled)

        val objectsExpanded = EditorContextMenuModel.build(
            NavigationViewState(
                category = ToolCategory.OBJECTS,
                mode = EditorMode.SELECT,
                expandedToolId = EditorToolId("objects.wall")
            )
        )
        val wallItem = objectsExpanded.tools.single { it.tool.label == "Pared" }
        assertTrue(wallItem.expanded)
        assertEquals(listOf("Lineal", "Rectangular"), wallItem.modalities.map { it.modality.label })
        assertTrue(objectsExpanded.actions.none { it.id == ContextActionId.UNDO })
        assertTrue(objectsExpanded.actions.none { it.id == ContextActionId.REDO })
    }

    @Test
    fun cambiarCategoriaSaleDeHerramientaIncompatibleYRestauraChrome() {
        canvas()
        send(EditorIntent.SetToolCategory(ToolCategory.OBJECTS))
        activate("objects.wall.linear")
        assertFalse(state().isNavigationChromeVisible)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        assertTrue(state().isDraftActive)

        send(EditorIntent.SetToolCategory(ToolCategory.DRAWING))
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(ToolCategory.DRAWING, state().toolCategory)
        assertTrue(state().isNavigationChromeVisible)
        assertFalse(state().isDraftActive)
        assertTrue(model.snapshot().isEmpty())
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

        // Selección directa tras salir de la herramienta.
        send(EditorIntent.ExitTool)
        send(EditorIntent.Tap(screen(1000.0, 500.0)))
        assertEquals(Selection.Rectangle(rectangle.id), state().selection)

        send(EditorIntent.DeleteSelected)
        assertTrue(model.snapshot().isEmpty())
        send(EditorIntent.Undo)
        assertTrue(model.snapshot().values.single() is RectangleElement)
    }

    @Test
    fun objetosParedRectangularCreaParedesRealesYReutilizaTopologia() {
        canvas()
        send(EditorIntent.SetToolCategory(ToolCategory.OBJECTS))
        activate("objects.wall.rectangular")
        assertEquals(EditorMode.RECTANGLE, state().mode)
        assertEquals(ToolCategory.OBJECTS, state().toolCategory)
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(2000.0, 1000.0)))
        assertNull(state().errorMessage)

        val elements = model.snapshot().values
        assertEquals(4, elements.count { it is WallElement })
        assertEquals(4, elements.count { it is VertexElement })
        assertTrue(elements.none { it is RectangleElement })
        assertTrue(state().canUndo)

        // Undo/Redo conservan la semántica transaccional.
        send(EditorIntent.Undo)
        assertTrue(model.snapshot().isEmpty())
        send(EditorIntent.Redo)
        assertEquals(4, model.snapshot().values.count { it is WallElement })
    }

    @Test
    fun dibujarLineaCreaSegmentoNoTopologico() {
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
    }

    @Test
    fun dibujarCirculoSigueSiendoElementoIndependiente() {
        canvas()
        activate("draw.circle")
        send(EditorIntent.Tap(screen(0.0, 0.0)))
        send(EditorIntent.Tap(screen(500.0, 0.0)))
        assertNull(state().errorMessage)
        assertTrue(model.snapshot().values.single() is CircleElement)
    }

    @Test
    fun modalidadesPlanificadasNoMutanEstadoNiFinjanEjecucion() {
        canvas()
        val before = state()
        send(EditorIntent.ActivateModality(EditorToolId("objects.roof.create")))
        assertNotNull(state().errorMessage)
        assertEquals(before.mode, state().mode)
        assertEquals(before.toolCategory, state().toolCategory)
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(model.snapshot().isEmpty())

        // Expandir una herramienta agrupada es estado de UI puro.
        send(EditorIntent.SetToolCategory(ToolCategory.DRAWING))
        send(EditorIntent.ExpandTool(EditorToolId("draw.shapes")))
        assertEquals(EditorToolId("draw.shapes"), state().expandedToolId)
        send(EditorIntent.ExpandTool(EditorToolId("draw.shapes")))
        assertNull(state().expandedToolId)
    }

    @Test
    fun exitToolYBackHandlerLogicaCancelanBorradorYSalidaSegura() {
        canvas()
        activate("objects.wall.linear")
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
        assertTrue(state().isNavigationChromeVisible)
        assertTrue(model.snapshot().isEmpty())
    }

    @Test
    fun ocultarChromeNoPierdeViewportEscalaNiBorradorAlRedimensionar() {
        canvas(1000.0, 1000.0)
        send(EditorIntent.Zoom(1.5, ScreenPoint(500.0, 500.0)))
        send(EditorIntent.Pan(20.0, -15.0))
        val before = state().viewport

        activate("objects.wall.linear")
        send(EditorIntent.Tap(screen(100.0, 100.0)))
        val draftStart = state().wallChainStart
        assertNotNull(draftStart)
        assertFalse(state().isNavigationChromeVisible)

        // Simula el cambio de altura del canvas al ocultarse la barra inferior.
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
