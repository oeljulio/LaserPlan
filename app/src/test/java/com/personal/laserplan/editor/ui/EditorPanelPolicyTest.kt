package com.personal.laserplan.editor.ui

import com.personal.laserplan.editor.EditorMode
import com.personal.laserplan.editor.Selection
import com.personal.laserplan.editor.Viewport
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.VertexRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EditorPanelPolicyTest {

    private val base = EditorUiState(viewport = Viewport())
    private val wallSelection = Selection.Wall(GeometryId.generate())
    private val vertexSelection = Selection.Vertex(GeometryId.generate())
    private val dimensionSelection = Selection.Dimension(GeometryId.generate())

    @Test
    fun enSelectSinOperacionMuestraPropiedadesSoloConSeleccion() {
        assertEquals(EditorPanelKind.NONE, EditorPanelPolicy.panelFor(base))
        assertFalse(EditorPanelPolicy.shouldShowProperties(base))

        val selected = base.copy(selection = wallSelection)
        assertEquals(EditorPanelKind.PROPERTIES, EditorPanelPolicy.panelFor(selected))
        assertTrue(EditorPanelPolicy.shouldShowProperties(selected))
        assertTrue(EditorPanelPolicy.shouldShowPanel(selected))
    }

    @Test
    fun construirParedesLinealMantieneSoloHudAunqueHayaSeleccionOBorrador() {
        val wallDraft = base.copy(
            mode = EditorMode.WALL,
            wallChainStart = Point2D(0.0, 0.0)
        )
        assertEquals(EditorPanelKind.NONE, EditorPanelPolicy.panelFor(wallDraft))
        assertEquals(
            EditorPanelKind.NONE,
            EditorPanelPolicy.panelFor(wallDraft.copy(wallChainStart = null, selection = wallSelection))
        )
    }

    @Test
    fun herramientasDeDibujoConBorradorMuestranSoloPanelDeOperacion() {
        listOf(
            EditorMode.LINE,
            EditorMode.RECTANGLE,
            EditorMode.GEOMETRY_RECTANGLE,
            EditorMode.CIRCLE
        ).forEach { mode ->
            val drafting = base.copy(
                mode = mode,
                wallChainStart = Point2D(0.0, 0.0),
                selection = wallSelection
            )
            assertEquals("Borrador en $mode", EditorPanelKind.DRAFT, EditorPanelPolicy.panelFor(drafting))
            assertFalse("Propiedades ocultas en $mode", EditorPanelPolicy.shouldShowProperties(drafting))
            assertTrue(EditorPanelPolicy.isOperationActive(drafting))
        }
    }

    @Test
    fun herramientaActivaSinBorradorOcultaPropiedadesAunqueHayaSeleccion() {
        listOf(
            EditorMode.LINE,
            EditorMode.RECTANGLE,
            EditorMode.GEOMETRY_RECTANGLE,
            EditorMode.CIRCLE,
            EditorMode.ROOM,
            EditorMode.DOOR,
            EditorMode.WINDOW,
            EditorMode.MEASURE
        ).forEach { mode ->
            val state = base.copy(mode = mode, selection = wallSelection)
            assertEquals("Panel en $mode", EditorPanelKind.NONE, EditorPanelPolicy.panelFor(state))
            assertFalse("Propiedades ocultas en $mode", EditorPanelPolicy.shouldShowProperties(state))
        }
    }

    @Test
    fun creacionDeHabitacionMuestraPanelDeOperacionYNoPropiedades() {
        val state = base.copy(
            mode = EditorMode.ROOM,
            selection = wallSelection
        )
        assertEquals(EditorPanelKind.NONE, EditorPanelPolicy.panelFor(state))
        val preview = state.copy(
            roomCreationPreview = com.personal.laserplan.geometry.RoomFaceCandidate(
                wallIds = emptyList(),
                outline = emptyList(),
                areaMm2 = 1000.0,
                perimeterMm = 4000.0
            )
        )
        assertEquals(EditorPanelKind.ROOM_CREATION, EditorPanelPolicy.panelFor(preview))
        assertFalse(EditorPanelPolicy.shouldShowProperties(preview))
    }

    @Test
    fun acotacionYPrevisualizacionExteriorSonPanelesDeOperacionExcluyentes() {
        val dimensionMode = base.copy(
            mode = EditorMode.DIMENSION_LINEAR,
            selection = dimensionSelection
        )
        assertEquals(EditorPanelKind.DIMENSION_TOOL, EditorPanelPolicy.panelFor(dimensionMode))
        assertFalse(EditorPanelPolicy.shouldShowProperties(dimensionMode))

        val previewDimension = DimensionElement(
            id = GeometryId.generate(),
            anchorA = VertexRef(GeometryId.generate()),
            anchorB = VertexRef(GeometryId.generate()),
            orientation = DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0,
            tier = 1
        )
        val withPreview = dimensionMode.copy(
            dimensionExteriorPreview = listOf(previewDimension),
            wallChainStart = Point2D(0.0, 0.0)
        )
        assertEquals(
            EditorPanelKind.EXTERIOR_DIMENSION_PREVIEW,
            EditorPanelPolicy.panelFor(withPreview)
        )
    }

    @Test
    fun arrastreDeVerticeOcultaPropiedadesYLasRestauraAlTerminar() {
        val dragging = base.copy(
            selection = vertexSelection,
            dragVertexId = (vertexSelection as Selection.Vertex).id
        )
        assertEquals(EditorPanelKind.NONE, EditorPanelPolicy.panelFor(dragging))
        assertFalse(EditorPanelPolicy.shouldShowProperties(dragging))
        assertTrue(EditorPanelPolicy.isOperationActive(dragging))

        val ended = dragging.copy(dragVertexId = null)
        assertEquals(EditorPanelKind.PROPERTIES, EditorPanelPolicy.panelFor(ended))
        assertTrue(EditorPanelPolicy.shouldShowProperties(ended))
    }

    @Test
    fun arrastreDeCotaOcultaPropiedadesYLasRestauraAlTerminar() {
        val dragging = base.copy(
            selection = dimensionSelection,
            dragDimensionId = (dimensionSelection as Selection.Dimension).id
        )
        assertEquals(EditorPanelKind.NONE, EditorPanelPolicy.panelFor(dragging))
        assertFalse(EditorPanelPolicy.shouldShowProperties(dragging))

        val ended = dragging.copy(dragDimensionId = null)
        assertEquals(EditorPanelKind.PROPERTIES, EditorPanelPolicy.panelFor(ended))
        assertTrue(EditorPanelPolicy.shouldShowProperties(ended))
    }

    @Test
    fun borradorTienePrioridadSobreSeleccionYDimensionTool() {
        val drafting = base.copy(
            mode = EditorMode.LINE,
            wallChainStart = Point2D(0.0, 0.0),
            selection = wallSelection,
            dimensionExteriorPreview = emptyList(),
            roomCreationPreview = null
        )
        assertEquals(EditorPanelKind.DRAFT, EditorPanelPolicy.panelFor(drafting))
        assertFalse(EditorPanelPolicy.shouldShowProperties(drafting))
    }
}
