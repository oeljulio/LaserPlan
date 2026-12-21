package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.EditorToolId
import com.personal.laserplan.editor.presentation.EditorErrorMessages
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.geometry.DimensionAnchor
import com.personal.laserplan.geometry.DimensionElement
import com.personal.laserplan.geometry.DimensionOpeningEdge
import com.personal.laserplan.geometry.DimensionOrientation
import com.personal.laserplan.geometry.DimensionPlan
import com.personal.laserplan.geometry.DimensionResolutionStatus
import com.personal.laserplan.geometry.DimensionResolver
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningEdgeRef
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.math.abs

class EditorDimensionTest {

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

    private fun dimensions(): List<DimensionElement> =
        model.snapshot().values.filterIsInstance<DimensionElement>()

    private fun resolved(dimensionId: GeometryId) =
        DimensionResolver.resolveDimension(
            model.get(dimensionId) as DimensionElement,
            model.snapshot()
        )

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun acotacionLinealYAlineadaCreanCotasDerivadasConUndoRedo() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(5000.0, 3000.0),
            thicknessMm = 200.0
        )
        viewModel = EditorViewModel(model)
        canvas()

        activate("measure.dimensions.linear")
        assertEquals(EditorMode.DIMENSION_LINEAR, state().mode)
        assertEquals(ToolCategory.MEASURE, state().selectedCategory)
        assertTrue(state().isCanvasToolActive)
        assertFalse(state().isNavigationChromeVisible)

        tapWorld(0.0, 0.0)
        assertNotNull(state().dimensionAnchorA)
        assertEquals(Selection.None, state().selection)
        tapWorld(5000.0, 0.0)

        val horizontal = dimensions().single()
        assertEquals(DimensionOrientation.HORIZONTAL, horizontal.orientation)
        assertEquals(5000.0, resolved(horizontal.id).valueMm!!, 1e-6)
        assertEquals(Selection.Dimension(horizontal.id), state().selection)
        assertNull(state().dimensionAnchorA)
        assertNull(state().errorMessage)
        assertTrue(state().canUndo)
        assertEquals(EditorMessage(R.string.undo_create_dimension), state().undoLabel)

        send(EditorIntent.Undo)
        assertTrue(dimensions().isEmpty())
        send(EditorIntent.Redo)
        assertEquals(1, dimensions().size)
        assertEquals(horizontal.id, dimensions().single().id)

        activate("measure.dimensions.aligned")
        assertEquals(EditorMode.DIMENSION_ALIGNED, state().mode)
        tapWorld(0.0, 0.0)
        tapWorld(5000.0, 3000.0)
        val aligned = dimensions().first { it.orientation == DimensionOrientation.ALIGNED }
        assertEquals(
            kotlin.math.hypot(5000.0, 3000.0),
            resolved(aligned.id).valueMm!!,
            1e-6
        )
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun cotaDuplicadaInformaErrorSinModificarElModelo() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(5000.0, 3000.0),
            thicknessMm = 200.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        activate("measure.dimensions.linear")
        tapWorld(0.0, 0.0)
        tapWorld(5000.0, 0.0)
        assertEquals(1, dimensions().size)

        tapWorld(0.0, 0.0)
        tapWorld(5000.0, 0.0)

        assertEquals(1, dimensions().size)
        assertEquals(EditorErrorMessages.DIMENSION_DUPLICATE, state().errorMessage)
        assertNotNull(state().errorDetail)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun moverVerticeActualizaCotaDerivadaYSeRevierteConUndo() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(5000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        viewModel = EditorViewModel(model)
        canvas()
        activate("measure.dimensions.linear")
        tapWorld(0.0, 0.0)
        tapWorld(5000.0, 0.0)
        val dim = dimensions().single()
        assertEquals(5000.0, resolved(dim.id).valueMm!!, 1e-6)

        send(EditorIntent.SetSelection(Selection.Vertex(wall.endVertexId)))
        send(EditorIntent.MoveSelectedVertex(5200.0, 0.0))

        assertEquals(5200.0, resolved(dim.id).valueMm!!, 1e-6)
        assertEquals(dim, model.get(dim.id))
        assertTrue(state().unresolvedDimensionIds.isEmpty())

        send(EditorIntent.Undo)
        assertEquals(5000.0, resolved(dim.id).valueMm!!, 1e-6)
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun editarOffsetTierLadoYEliminarCotaConUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(3000.0, 1000.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 600.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Dimension(dimId)))

        send(EditorIntent.SetDimensionOffset(1200.0))
        assertEquals(1200.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)
        assertEquals(EditorMessage(R.string.status_dimension_moved), state().statusMessage)
        assertNull(state().errorMessage)
        send(EditorIntent.Undo)
        assertEquals(600.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)
        send(EditorIntent.Redo)
        assertEquals(1200.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)

        send(EditorIntent.SetDimensionTier(2))
        assertEquals(2, (model.get(dimId) as DimensionElement).tier)
        assertEquals(EditorMessage(R.string.status_dimension_tier_updated), state().statusMessage)
        send(EditorIntent.Undo)
        assertEquals(1, (model.get(dimId) as DimensionElement).tier)

        send(EditorIntent.FlipDimensionSide)
        assertEquals(-1200.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)
        send(EditorIntent.Undo)
        assertEquals(1200.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)

        send(EditorIntent.DeleteSelected)
        assertTrue(model.getOrNull(dimId) == null)
        assertEquals(Selection.None, state().selection)
        assertEquals(EditorMessage(R.string.status_element_deleted), state().statusMessage)
        send(EditorIntent.Undo)
        assertNotNull(model.getOrNull(dimId))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun arrastrarCotaActualizaOffsetYSeCancelaSinMutar() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(5000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 600.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Dimension(dimId)))

        send(EditorIntent.BeginDimensionDrag(dimId))
        send(EditorIntent.UpdateDimensionDrag(Point2D(2500.0, 1200.0)))
        assertEquals(1200.0, state().dragDimensionOffsetMm!!, 1e-6)
        send(EditorIntent.CancelDimensionDrag)
        assertNull(state().dragDimensionId)
        assertEquals(600.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)

        send(EditorIntent.BeginDimensionDrag(dimId))
        send(EditorIntent.UpdateDimensionDrag(Point2D(2500.0, -400.0)))
        send(EditorIntent.EndDimensionDrag)
        assertEquals(-400.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-6)
        assertEquals(EditorMessage(R.string.status_dimension_moved), state().statusMessage)
        assertNull(state().dragDimensionId)
        send(EditorIntent.Undo)
        assertEquals(600.0, (model.get(dimId) as DimensionElement).offsetMm, 1e-9)
    }

    @Test
    fun cotaHuerfanaTrasEliminarHuecoAvisaSinValorYUndoRestaura() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            thicknessMm = 200.0
        )
        val bottomWall = model.snapshot().values
            .filterIsInstance<WallElement>()
            .first { wall ->
                abs(wall.axis.start.y) < 1e-6 && abs(wall.axis.end.y) < 1e-6
            }
        val openingId = FloorPlan.addOpening(
            model,
            bottomWall.id,
            OpeningType.DOOR,
            offsetFromStartMm = 500.0,
            widthMm = 900.0,
            heightMm = 2100.0,
            referenceFace = WallFace.LEFT
        )
        val dimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Opening(openingId)))
        send(EditorIntent.DeleteSelected)

        assertNotNull(model.getOrNull(dimId))
        val resolution = resolved(dimId)
        assertEquals(DimensionResolutionStatus.ORPHANED, resolution.status)
        assertNull(resolution.valueMm)
        assertNotNull(resolution.reason)
        assertTrue(state().unresolvedDimensionIds.contains(dimId))
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Undo)
        assertEquals(DimensionResolutionStatus.OK, resolved(dimId).status)
        assertEquals(900.0, resolved(dimId).valueMm!!, 1e-6)
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun cotaHuerfanaTrasEliminarParedAvisaSinValorYUndoRestaura() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(3000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        send(EditorIntent.DeleteSelected)

        assertNotNull(model.getOrNull(dimId))
        assertEquals(DimensionResolutionStatus.ORPHANED, resolved(dimId).status)
        assertNull(resolved(dimId).valueMm)
        assertTrue(state().unresolvedDimensionIds.contains(dimId))
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Undo)
        assertEquals(DimensionResolutionStatus.OK, resolved(dimId).status)
        assertEquals(3000.0, resolved(dimId).valueMm!!, 1e-6)
        assertTrue(state().unresolvedDimensionIds.isEmpty())
    }

    @Test
    fun previsualizacionConfirmacionYRegeneracionExteriorConservanManuales() {
        FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(4000.0, 3000.0),
            thicknessMm = 200.0
        )
        val topWall = model.snapshot().values
            .filterIsInstance<WallElement>()
            .first { wall ->
                abs(wall.axis.start.y - 3000.0) < 1e-6 &&
                    abs(wall.axis.end.y - 3000.0) < 1e-6
            }
        val openingId = FloorPlan.addOpening(
            model,
            topWall.id,
            OpeningType.WINDOW,
            offsetFromStartMm = 500.0,
            widthMm = 900.0,
            heightMm = 1200.0,
            referenceFace = WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val vertices = model.snapshot().values.filterIsInstance<VertexElement>()
        val bottomLeft = vertices.minByOrNull { it.position.x + it.position.y }!!
        val topRight = vertices.maxByOrNull { it.position.x + it.position.y }!!
        viewModel = EditorViewModel(model)
        canvas()
        activate("measure.dimensions.linear")

        send(
            EditorIntent.CreateDimension(
                VertexRef(bottomLeft.id),
                VertexRef(topRight.id),
                DimensionOrientation.ALIGNED,
                offsetMm = 0.0
            )
        )
        val manualId = (state().selection as Selection.Dimension).id
        assertFalse((model.get(manualId) as DimensionElement).generated)

        assertTrue(dimensions().none { it.generated })
        send(EditorIntent.PreviewExteriorDimensions(false))
        assertTrue(state().dimensionExteriorPreview.isNotEmpty())
        assertFalse(state().dimensionExteriorPreviewReplaceGenerated)
        assertTrue(dimensions().none { it.generated })

        val previewCount = state().dimensionExteriorPreview.size
        send(EditorIntent.ConfirmExteriorDimensions)
        assertTrue(state().dimensionExteriorPreview.isEmpty())
        val generated = dimensions().filter { it.generated }
        assertEquals(previewCount, generated.size)
        assertTrue(
            generated.any { dim ->
                dim.anchorA is OpeningEdgeRef || dim.anchorB is OpeningEdgeRef
            }
        )
        assertEquals(EditorMessage(R.string.undo_generate_exterior_dimensions), state().undoLabel)
        FloorPlan.validatePlan(model.snapshot())

        // Undo de la generación completa es un único paso y conserva la manual.
        send(EditorIntent.Undo)
        assertNotNull(model.getOrNull(manualId))
        assertTrue(dimensions().none { it.generated })
        send(EditorIntent.Redo)
        assertEquals(previewCount, dimensions().count { it.generated })

        // Eliminar el hueco deja huérfanas las generadas que lo anclan.
        send(EditorIntent.SetSelection(Selection.Opening(openingId)))
        send(EditorIntent.DeleteSelected)
        assertTrue(state().unresolvedDimensionIds.isNotEmpty())
        FloorPlan.validatePlan(model.snapshot())

        // Regeneración explícita: sustituye solo generadas y conserva la manual.
        send(EditorIntent.PreviewExteriorDimensions(true))
        assertTrue(state().dimensionExteriorPreviewReplaceGenerated)
        val regeneratedPreviewCount = state().dimensionExteriorPreview.size
        send(EditorIntent.ConfirmExteriorDimensions)
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        assertTrue(state().dimensionExteriorPreview.isEmpty())
        assertNotNull(model.getOrNull(manualId))
        val generatedAfter = dimensions().filter { it.generated }
        assertEquals(regeneratedPreviewCount, generatedAfter.size)
        assertTrue(generatedAfter.none { it.id == manualId })
        FloorPlan.validatePlan(model.snapshot())

        // La regeneración es un único paso reversible: Undo recupera las
        // generadas anteriores (incluida la huérfana) y Redo vuelve a limpiarlas.
        send(EditorIntent.Undo)
        assertNotNull(model.getOrNull(manualId))
        assertTrue(state().unresolvedDimensionIds.isNotEmpty())
        send(EditorIntent.Redo)
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        assertNotNull(model.getOrNull(manualId))
        FloorPlan.validatePlan(model.snapshot())

        // Cancelar previsualización no muta el modelo.
        val countBeforeCancel = dimensions().size
        send(EditorIntent.PreviewExteriorDimensions(false))
        assertTrue(state().dimensionExteriorPreview.isNotEmpty())
        send(EditorIntent.ConfirmExteriorDimensions)
        val afterReconfirm = dimensions().size
        send(EditorIntent.PreviewExteriorDimensions(false))
        send(EditorIntent.CancelExteriorDimensionsPreview)
        assertTrue(state().dimensionExteriorPreview.isEmpty())
        assertEquals(afterReconfirm, dimensions().size)
        assertTrue(countBeforeCancel <= afterReconfirm)
    }

    @Test
    fun seleccionarCotaConToqueEnModoSeleccion() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(5000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 600.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        assertEquals(EditorMode.SELECT, state().mode)
        assertTrue(state().unresolvedDimensionIds.isEmpty())

        tapWorld(2500.0, 600.0)
        assertEquals(Selection.Dimension(dimId), state().selection)
    }

    @Test
    fun cotaInvalidaTrasMovimientoSeMarcaSinValorInventado() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(5000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val dimId = DimensionPlan.create(
            model,
            VertexRef(wall.startVertexId),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 500.0
        )
        viewModel = EditorViewModel(model)
        canvas()
        // Al girar la pared a vertical, la cota horizontal entre sus vértices
        // pasa a ser degenerada (valor 0) y se marca inválida sin valor inventado.
        send(EditorIntent.SetSelection(Selection.Vertex(wall.endVertexId)))
        send(EditorIntent.MoveSelectedVertex(0.0, 5000.0))
        val resolution = resolved(dimId)
        assertEquals(DimensionResolutionStatus.INVALID, resolution.status)
        assertNull(resolution.valueMm)
        assertTrue(state().unresolvedDimensionIds.contains(dimId))
        assertNotNull(model.getOrNull(dimId))
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun errorDeCotaSeTraduceAMensajeComprensible() {
        val content = EditorErrorMessages.fromThrowable(
            IllegalArgumentException(
                "No hay contorno exterior cerrado para generar cotas"
            )
        )
        assertEquals(EditorErrorMessages.DIMENSION_EXTERIOR, content.message)
        assertNotNull(content.detail)

        val duplicate = EditorErrorMessages.fromThrowable(
            IllegalArgumentException(
                "Ya existe una cota con el mismo par de anclas y orientación"
            )
        )
        assertEquals(EditorErrorMessages.DIMENSION_DUPLICATE, duplicate.message)

        val degenerate = EditorErrorMessages.fromThrowable(
            IllegalArgumentException(
                "Cota no válida: Valor de cota degenerado: 0.0 mm"
            )
        )
        assertEquals(EditorErrorMessages.DIMENSION_DEGENERATE, degenerate.message)
    }
}
