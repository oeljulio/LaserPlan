package com.personal.laserplan.editor

import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.ui.EditorPanelKind
import com.personal.laserplan.editor.ui.EditorPanelPolicy
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.SegmentElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EditorF522PanelVisibilityTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun panel(): EditorPanelKind = EditorPanelPolicy.panelFor(state())

    private fun canvas() {
        send(EditorIntent.SetCanvasSize(1000.0, 1000.0))
    }

    private fun screen(x: Double, y: Double): ScreenPoint =
        state().viewport.worldToScreen(Point2D(x, y))

    private fun tapWorld(x: Double, y: Double) {
        send(EditorIntent.Tap(screen(x, y)))
    }

    private fun addWall(): GeometryId {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        return wallId
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
        canvas()
    }

    @Test
    fun seleccionEnReposoMuestraPropiedadesYEntrarSalirDeHerramientaConservaSeleccion() {
        val wallId = addWall()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertEquals(EditorPanelKind.PROPERTIES, panel())
        assertTrue(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.ActivateModality(EditorToolId("build.wall.linear")))
        assertEquals(EditorMode.WALL, state().mode)
        assertEquals(Selection.None, state().selection)
        assertEquals(EditorPanelKind.NONE, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.ExitTool)
        assertEquals(EditorMode.SELECT, state().mode)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
    }

    @Test
    fun borradorDeHerramientaOcultaPropiedadesYUsoDeCancelarConservaSeleccion() {
        val wallId = addWall()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.ActivateModality(EditorToolId("draw.line")))

        tapWorld(2000.0, 2000.0)
        assertTrue(state().isDraftActive)
        assertEquals(EditorPanelKind.DRAFT, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.CancelDraft)
        assertFalse(state().isDraftActive)
        assertEquals(EditorPanelKind.NONE, panel())

        send(EditorIntent.ExitTool)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
    }

    @Test
    fun confirmarCreacionDeLineaYsalirRestauraLaSeleccionPrevia() {
        val wallId = addWall()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.ActivateModality(EditorToolId("draw.line")))

        tapWorld(2000.0, 2000.0)
        tapWorld(3000.0, 2000.0)
        assertFalse(state().isDraftActive)
        assertTrue(state().planSnapshot.values.any { it is SegmentElement })
        assertEquals(EditorPanelKind.NONE, panel())

        send(EditorIntent.ExitTool)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
    }

    @Test
    fun arrastreDeVerticeOcultaPropiedadesYLasMuestraAlSoltarOCancelar() {
        val wallId = addWall()
        val endVertexId = (model.get(wallId) as WallElement).endVertexId
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertEquals(EditorPanelKind.PROPERTIES, panel())

        send(EditorIntent.BeginVertexDrag(endVertexId))
        assertEquals(Selection.Vertex(endVertexId), state().selection)
        assertNotNull(state().dragVertexId)
        assertEquals(EditorPanelKind.NONE, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.UpdateVertexDrag(Point2D(1200.0, 100.0)))
        assertEquals(EditorPanelKind.NONE, panel())

        send(EditorIntent.CancelVertexDrag)
        assertNull(state().dragVertexId)
        assertEquals(Selection.Vertex(endVertexId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())

        send(EditorIntent.BeginVertexDrag(endVertexId))
        send(EditorIntent.UpdateVertexDrag(Point2D(1200.0, 0.0)))
        send(EditorIntent.EndVertexDrag)
        assertNull(state().dragVertexId)
        assertEquals(Selection.Vertex(endVertexId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
        val moved = model.get(endVertexId) as VertexElement
        assertEquals(1200.0, moved.position.x, 1e-6)
    }

    @Test
    fun arrastreDeCotaOcultaPropiedadesYLasMuestraAlSoltar() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        viewModel = EditorViewModel(model)
        canvas()
        send(
            EditorIntent.CreateDimension(
                anchorA = VertexRef(wall.startVertexId),
                anchorB = VertexRef(wall.endVertexId),
                orientation = DimensionOrientation.HORIZONTAL
            )
        )
        val dimensionId = state().planSnapshot.values
            .filterIsInstance<DimensionElement>()
            .single()
            .id
        assertEquals(Selection.Dimension(dimensionId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())

        send(EditorIntent.BeginDimensionDrag(dimensionId))
        assertNotNull(state().dragDimensionId)
        assertEquals(Selection.Dimension(dimensionId), state().selection)
        assertEquals(EditorPanelKind.NONE, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.UpdateDimensionDrag(Point2D(500.0, 4000.0)))
        assertEquals(EditorPanelKind.NONE, panel())

        send(EditorIntent.EndDimensionDrag)
        assertNull(state().dragDimensionId)
        assertEquals(Selection.Dimension(dimensionId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
    }

    @Test
    fun creacionDeHabitacionOcultaPropiedadesYConservaSeleccionAlConfirmarYSalir() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            200.0,
            createRoom = false
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.ActivateModality(EditorToolId("build.room.create")))
        assertEquals(EditorMode.ROOM, state().mode)

        tapWorld(2000.0, 1500.0)
        assertNotNull(state().roomCreationPreview)
        assertEquals(EditorPanelKind.ROOM_CREATION, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.ConfirmRoomCreation())
        assertTrue(state().selection is Selection.Room)
        // La herramienta sigue activa: sus propiedades permanecen ocultas.
        assertEquals(EditorPanelKind.NONE, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))

        send(EditorIntent.ExitTool)
        assertTrue(state().selection is Selection.Room)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
    }

    @Test
    fun secuenciaSeleccionModificacionConfirmacionCancelacionSinSuperposicion() {
        val wallId = addWall()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        assertEquals(EditorPanelKind.PROPERTIES, panel())

        // Modificación de longitud con selección: el panel sigue siendo único.
        send(EditorIntent.SetWallLength(1500.0))
        assertEquals(EditorPanelKind.PROPERTIES, panel())
        assertEquals(1500.0, (model.get(wallId) as WallElement).lengthMm, 1e-6)

        send(EditorIntent.Undo)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())

        // Entrar en herramienta, iniciar borrador, cancelar y volver.
        send(EditorIntent.ActivateModality(EditorToolId("draw.rectangle")))
        assertEquals(EditorPanelKind.NONE, panel())
        tapWorld(2000.0, 2000.0)
        assertEquals(EditorPanelKind.DRAFT, panel())
        assertFalse(EditorPanelPolicy.shouldShowProperties(state()))
        send(EditorIntent.CancelDraft)
        assertEquals(EditorPanelKind.NONE, panel())
        send(EditorIntent.ExitTool)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorPanelKind.PROPERTIES, panel())
    }
}
