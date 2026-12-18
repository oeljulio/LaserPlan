package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.presentation.EditorIntent
import com.personal.laserplan.editor.presentation.EditorUiState
import com.personal.laserplan.editor.presentation.EditorViewModel
import com.personal.laserplan.editor.presentation.wallJoinBannerText
import com.personal.laserplan.editor.presentation.wallJoinDisplayInfo
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexElement
import com.personal.laserplan.geometry.WallAnchor
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallJoinCache
import com.personal.laserplan.geometry.WallJoinDiagnosticCode
import com.personal.laserplan.geometry.WallJoinResolver
import com.personal.laserplan.geometry.WallJoinResult
import com.personal.laserplan.geometry.edit.GeometryHit
import com.personal.laserplan.geometry.edit.HitTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Integración editor/ViewModel/HitTester con la geometría derivada RAW_UNION:
 * la misma instancia de resultado alimenta render y hit-test, se invalida por
 * revisión y se regenera con edición real, undo/redo y movimientos de vértice.
 */
class WallJoinEditorIntegrationTest {

    private fun state(viewModel: EditorViewModel): EditorUiState = viewModel.state.value

    private fun geometryOf(state: EditorUiState): com.personal.laserplan.geometry.WallJoinGeometry {
        val result = state.wallJoinResult ?: throw AssertionError("wallJoinResult nulo")
        return when (result) {
            is WallJoinResult.Success -> result.geometry
            is WallJoinResult.Failure -> result.fallback
        }
    }

    @Test
    fun viewModelCalculaUnionPorRevisionYHitTesterUsaLaMismaGeometria() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val viewModel = EditorViewModel(model)
        val ui = state(viewModel)
        assertEquals(model.currentRevision(), ui.planRevision)
        assertEquals(model.snapshot(), ui.planSnapshot)
        val result = ui.wallJoinResult
        assertTrue(result is WallJoinResult.Success)
        val geometry = geometryOf(ui)
        val direct = WallJoinResolver.resolve(ui.planSnapshot)
        assertTrue(direct is WallJoinResult.Success)
        assertEquals((direct as WallJoinResult.Success).geometry, geometry)
        assertEquals(3000.0 * 200.0 + 1100.0 * 100.0, geometry.unionAreaMm2!!, 0.5)
        assertNotNull(geometry.outlineFor(branchId))

        val branchPoint = Point2D(1500.0, 500.0)
        val hitWithState = HitTester.hit(model, branchPoint, 10.0, result)
        assertTrue(hitWithState is GeometryHit.Wall)
        assertEquals(branchId, (hitWithState as GeometryHit.Wall).id)
        val wallHit = HitTester.hitWall(model, branchPoint, 10.0, result)
        assertEquals(branchId, wallHit?.id)
        val wallHitWithout = HitTester.hitWall(model, branchPoint, 10.0)
        assertEquals(wallHit?.id, wallHitWithout?.id)

        // Edición real de espesor: revisión, resultado y geometría se regeneran.
        viewModel.onIntent(EditorIntent.SetSelection(Selection.Wall(branchId)))
        viewModel.onIntent(EditorIntent.ApplyThickness(150.0))
        val edited = state(viewModel)
        assertTrue(edited.planRevision > ui.planRevision)
        assertEquals(model.snapshot(), edited.planSnapshot)
        assertEquals(model.currentRevision(), edited.planRevision)
        assertTrue(edited.wallJoinResult is WallJoinResult.Success)
        val editedGeometry = geometryOf(edited)
        assertEquals(3000.0 * 200.0 + 1100.0 * 150.0, editedGeometry.unionAreaMm2!!, 0.5)
        assertTrue(editedGeometry != geometry)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun undoRedoRegeneranGeometriaDerivadaYRevalidanRevision() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(2000.0, 0.0), 200.0)
        val viewModel = EditorViewModel(model)
        viewModel.onIntent(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val initial = state(viewModel)
        val initialResult = initial.wallJoinResult
        assertTrue(initialResult is WallJoinResult.Success)
        val initialArea = geometryOf(initial).unionAreaMm2!!

        viewModel.onIntent(EditorIntent.ApplyThickness(300.0))
        val edited = state(viewModel)
        val editedResult = edited.wallJoinResult
        assertTrue(editedResult is WallJoinResult.Success)
        val editedArea = geometryOf(edited).unionAreaMm2!!
        assertEquals(2000.0 * 300.0, editedArea, 0.5)
        assertTrue(edited.planRevision > initial.planRevision)

        viewModel.onIntent(EditorIntent.Undo)
        val undone = state(viewModel)
        assertTrue(undone.planRevision > edited.planRevision)
        assertTrue(undone.wallJoinResult is WallJoinResult.Success)
        assertEquals(initialArea, geometryOf(undone).unionAreaMm2!!, 0.5)
        assertEquals(initial.planSnapshot, undone.planSnapshot)
        FloorPlan.validatePlan(model.snapshot())

        viewModel.onIntent(EditorIntent.Redo)
        val redone = state(viewModel)
        assertTrue(redone.wallJoinResult is WallJoinResult.Success)
        assertEquals(editedArea, geometryOf(redone).unionAreaMm2!!, 0.5)
        assertEquals(edited.planSnapshot, redone.planSnapshot)
    }

    @Test
    fun moveSelectedVertexRealRegeneraRoomRelationsYGeometriaConUndoRedo() {
        val model = GeometryModel()
        val rect = FloorPlan.createRectangle(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 1500.0),
            thicknessMm = 200.0,
            createRoom = true,
            roomName = "Sala"
        )
        val roomId = rect.roomId!!
        val corner = model.snapshot().values
            .filterIsInstance<VertexElement>()
            .first { it.position == Point2D(2000.0, 1500.0) }
        val viewModel = EditorViewModel(model)
        val before = state(viewModel)
        val beforeGeometry = geometryOf(before)
        val beforeArea = beforeGeometry.unionAreaMm2!!
        assertTrue(beforeGeometry.roomRelations.any { it.roomId == roomId })

        viewModel.onIntent(EditorIntent.SetSelection(Selection.Vertex(corner.id)))
        viewModel.onIntent(EditorIntent.MoveSelectedVertex(2400.0, 1800.0))
        val moved = state(viewModel)
        assertTrue(moved.planRevision > before.planRevision)
        val movedGeometry = geometryOf(moved)
        assertTrue(movedGeometry.unionAreaMm2!! > beforeArea)
        assertEquals(movedGeometry.unionAreaMm2!!, movedGeometry.totalAreaMm2, 1e-2)
        val movedRoom = moved.planSnapshot[roomId] as RoomElement
        assertTrue(movedRoom.outline.any { it.distanceTo(Point2D(2400.0, 1800.0)) <= 1e-6 })
        assertEquals(movedRoom.wallIds, movedGeometry.roomRelations.single().wallIds)
        FloorPlan.validatePlan(model.snapshot())

        viewModel.onIntent(EditorIntent.Undo)
        val undone = state(viewModel)
        assertEquals(beforeArea, geometryOf(undone).unionAreaMm2!!, 0.5)
        assertEquals(beforeGeometry.roomRelations, geometryOf(undone).roomRelations)
        assertEquals(before.planSnapshot, undone.planSnapshot)

        viewModel.onIntent(EditorIntent.Redo)
        val redone = state(viewModel)
        assertEquals(movedGeometry.unionAreaMm2!!, geometryOf(redone).unionAreaMm2!!, 0.5)
    }

    @Test
    fun diagnosticoDeHuecoCercanoAAUnionLlegaAlEstadoDelViewModel() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            branchId,
            OpeningType.DOOR,
            20.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val viewModel = EditorViewModel(model)
        val geometry = geometryOf(state(viewModel))
        val diagnostic = geometry.diagnostics.single {
            it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN
        }
        assertEquals(openingId, diagnostic.openingId)
        assertEquals(branchId, diagnostic.wallId)
        assertTrue(diagnostic.coverageFraction!! < 1.0)
        // El modelo original y el hueco no se alteran.
        val opening = model.snapshot()[openingId] as com.personal.laserplan.geometry.WallOpeningElement
        val wall = model.snapshot()[branchId] as WallElement
        val span = com.personal.laserplan.geometry.PlanGeometry.openingSpan(wall, opening)
        assertEquals(span.start, opening.placement.start)
        assertEquals(span.end, opening.placement.end)
    }

    @Test
    fun presentacionDeFallbackYDiagnosticosEsExplicita() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        val branchId = FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            thicknessMm = 100.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            branchId,
            OpeningType.DOOR,
            20.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        val snapshot = model.snapshot()

        val fallbackText = "FALLBACK de prueba"
        val noResult = wallJoinDisplayInfo(null)
        assertTrue(!noResult.isFallback)
        assertEquals(null, wallJoinBannerText(noResult, fallbackText))
        assertTrue(noResult.diagnostics.isEmpty())

        val diagnoseResult = WallJoinResolver.resolve(
            snapshot,
            com.personal.laserplan.geometry.WallJoinOptions()
        )
        val diagnoseInfo = wallJoinDisplayInfo(diagnoseResult)
        assertTrue(!diagnoseInfo.isFallback)
        val diagnoseBanner = wallJoinBannerText(diagnoseInfo, fallbackText)
        assertNotNull(diagnoseBanner)
        assertTrue(diagnoseBanner!!.contains(openingId.value))
        assertTrue(!diagnoseBanner.contains(fallbackText))
        assertTrue(diagnoseInfo.diagnostics.any { it.code == WallJoinDiagnosticCode.OPENING_NEAR_JOIN })

        val failResult = WallJoinResolver.resolve(
            snapshot,
            com.personal.laserplan.geometry.WallJoinOptions(
                openingJoinPolicy = com.personal.laserplan.geometry.OpeningJoinPolicy.FAIL
            )
        )
        assertTrue(failResult is WallJoinResult.Failure)
        val failure = failResult as WallJoinResult.Failure
        assertTrue(failure.fallback.isFallback)
        val failInfo = wallJoinDisplayInfo(failure)
        assertTrue(failInfo.isFallback)
        val failBanner = wallJoinBannerText(failInfo, fallbackText)
        assertNotNull(failBanner)
        assertTrue(failBanner!!.contains(fallbackText))
        assertTrue(failBanner.contains(openingId.value))
        assertEquals(failure.diagnostics, failInfo.diagnostics)
        // El fallback no debe presentar unionArea válida.
        assertTrue(failure.fallback.unionAreaMm2 == null)
        assertEquals(snapshot, model.snapshot())
    }

    @Test
    fun mismaRevisionMantieneMismaInstanciaEnEstado() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(1000.0, 0.0), 200.0)
        val viewModel = EditorViewModel(model)
        val result = state(viewModel).wallJoinResult
        viewModel.onIntent(EditorIntent.SetGrid(false, 50.0))
        assertSame(result, state(viewModel).wallJoinResult)
        assertEquals(model.currentRevision(), state(viewModel).planRevision)
    }

    @Test
    fun refreshConservaEstadoYReportaErrorCuandoResolverDevuelveNull() {
        val model = GeometryModel()
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(2000.0, 0.0),
            200.0
        )
        val cache = WallJoinCache()
        var forceNull = false
        val viewModel = EditorViewModel(
            model = model,
            wallJoinCache = cache,
            resolveJoined = { currentModel ->
                if (forceNull) null else cache.resolveConsistent(currentModel)
            }
        )
        viewModel.onIntent(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val before = state(viewModel)
        assertNotNull(before.wallJoinResult)
        val missesBefore = cache.cacheMisses()
        val hitsBefore = cache.cacheHits()

        // Mutación real que invoca refresh() y fuerza el fallo de captura coherente.
        forceNull = true
        viewModel.onIntent(EditorIntent.ApplyThickness(300.0))
        val failed = state(viewModel)

        assertEquals(before.planSnapshot, failed.planSnapshot)
        assertEquals(before.planRevision, failed.planRevision)
        assertSame(before.wallJoinResult, failed.wallJoinResult)
        assertEquals(
            EditorMessage(R.string.error_no_coherent_state),
            failed.errorMessage
        )
        assertTrue(failed.canUndo)
        assertEquals(EditorMessage(R.string.undo_change_thickness), failed.undoLabel)
        assertEquals(300.0, (model.get(wallId) as WallElement).thicknessMm, 1e-9)
        // La caché no se consulta ni se modifica en el camino de fallo.
        assertEquals(missesBefore, cache.cacheMisses())
        assertEquals(hitsBefore, cache.cacheHits())

        // Al recuperar la resolución coherente, refresh vuelve a publicar el
        // estado actual y el historial sigue siendo operativo.
        forceNull = false
        viewModel.onIntent(EditorIntent.ApplyThickness(250.0))
        val recovered = state(viewModel)
        assertNull(recovered.errorMessage)
        assertEquals(model.snapshot(), recovered.planSnapshot)
        assertEquals(model.currentRevision(), recovered.planRevision)
        assertTrue(recovered.planRevision > before.planRevision)
        assertTrue(recovered.wallJoinResult is WallJoinResult.Success)
        assertTrue(recovered.canUndo)

        viewModel.onIntent(EditorIntent.Undo)
        val undone = state(viewModel)
        assertEquals(300.0, (model.get(wallId) as WallElement).thicknessMm, 1e-9)
        assertEquals(model.snapshot(), undone.planSnapshot)
        assertEquals(model.currentRevision(), undone.planRevision)
        assertNull(undone.errorMessage)
    }

    @Test
    fun seleccionarParedesEnUnionesNoAlteraGeometriaYResaltaFronteraVisible() {
        val model = GeometryModel()
        FloorPlan.createWallAt(model, Point2D(0.0, 0.0), Point2D(3000.0, 0.0), 200.0)
        FloorPlan.createWallBetween(
            model,
            WallAnchor.NewPoint(Point2D(1500.0, 0.0)),
            WallAnchor.NewPoint(Point2D(1500.0, 1200.0)),
            100.0
        )
        val viewModel = EditorViewModel(model)
        val unselected = state(viewModel)
        val geometry = geometryOf(unselected)
        val walls = unselected.planSnapshot.values.filterIsInstance<WallElement>()
        assertTrue(walls.isNotEmpty())
        for (wall in walls) {
            viewModel.onIntent(EditorIntent.SetSelection(Selection.Wall(wall.id)))
            val selected = state(viewModel)
            assertEquals(unselected.planRevision, selected.planRevision)
            assertEquals(geometry, geometryOf(selected))
            assertTrue(
                "Cada pared visible debe conservar tramos de frontera al seleccionarse",
                geometry.boundarySegmentsForWall(wall.id).isNotEmpty()
            )
        }
        viewModel.onIntent(EditorIntent.SetSelection(Selection.None))
        assertEquals(geometry, geometryOf(state(viewModel)))
    }
}
