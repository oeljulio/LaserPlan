package com.personal.laserplan.editor

import com.personal.laserplan.R
import com.personal.laserplan.editor.navigation.ContextActionId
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
import com.personal.laserplan.geometry.DimensionValidation
import com.personal.laserplan.geometry.FloorPlan
import com.personal.laserplan.geometry.GeometryId
import com.personal.laserplan.geometry.GeometryModel
import com.personal.laserplan.geometry.OpeningEdgeRef
import com.personal.laserplan.geometry.OpeningType
import com.personal.laserplan.geometry.Point2D
import com.personal.laserplan.geometry.RoomElement
import com.personal.laserplan.geometry.VertexRef
import com.personal.laserplan.geometry.WallElement
import com.personal.laserplan.geometry.WallFace
import com.personal.laserplan.geometry.WallOpeningElement
import com.personal.laserplan.geometry.WallPointRef
import com.personal.laserplan.geometry.WallFaceRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class F3EditorWallOperationsTest {

    private lateinit var model: GeometryModel
    private lateinit var viewModel: EditorViewModel

    private fun state(): EditorUiState = viewModel.state.value

    private fun send(intent: EditorIntent) {
        viewModel.onIntent(intent)
    }

    private fun resolution(dimensionId: GeometryId) = DimensionResolver.resolveDimension(
        model.get(dimensionId) as DimensionElement,
        model
    )

    private fun assertPointEquals(expected: Point2D, actual: Point2D, tolerance: Double = 1e-6) {
        assertEquals(expected.x, actual.x, tolerance)
        assertEquals(expected.y, actual.y, tolerance)
    }

    private data class SharedRoomsPlan(
        val leftRoomId: GeometryId,
        val rightRoomId: GeometryId,
        val sharedWallId: GeometryId
    )

    private fun buildSharedRoomsPlan(target: GeometryModel): SharedRoomsPlan {
        val wBottomLeft = FloorPlan.createWallAt(target, Point2D(0.0, 0.0), Point2D(200.0, 0.0), 100.0)
        val wBottomRight = FloorPlan.createWallAt(target, Point2D(200.0, 0.0), Point2D(400.0, 0.0), 100.0)
        val wRight = FloorPlan.createWallAt(target, Point2D(400.0, 0.0), Point2D(400.0, 200.0), 100.0)
        val wTopRight = FloorPlan.createWallAt(target, Point2D(400.0, 200.0), Point2D(200.0, 200.0), 100.0)
        val wTopLeft = FloorPlan.createWallAt(target, Point2D(200.0, 200.0), Point2D(0.0, 200.0), 100.0)
        val wLeft = FloorPlan.createWallAt(target, Point2D(0.0, 200.0), Point2D(0.0, 0.0), 100.0)
        val sharedWall = FloorPlan.createWallAt(target, Point2D(200.0, 0.0), Point2D(200.0, 200.0), 100.0)

        val leftRoomId = FloorPlan.createRoom(
            target,
            listOf(wBottomLeft, sharedWall, wTopLeft, wLeft),
            "Izquierda"
        )
        val rightRoomId = FloorPlan.createRoom(
            target,
            listOf(wBottomRight, wRight, wTopRight, sharedWall),
            "Derecha"
        )
        return SharedRoomsPlan(leftRoomId, rightRoomId, sharedWall)
    }

    @Before
    fun setUp() {
        model = GeometryModel()
        viewModel = EditorViewModel(model)
    }

    @Test
    fun splitWallIntegradoConHabitacionesHuecosCotasYUndoRedo() {
        val plan = buildSharedRoomsPlan(model)
        val sharedWall = model.get(plan.sharedWallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            plan.sharedWallId,
            OpeningType.DOOR,
            20.0,
            40.0,
            2100.0,
            WallFace.LEFT
        )
        val lowDimId = DimensionPlan.create(
            model,
            WallPointRef(plan.sharedWallId, 30.0),
            VertexRef(sharedWall.startVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 100.0
        )
        val highDimId = DimensionPlan.create(
            model,
            WallPointRef(plan.sharedWallId, 150.0),
            VertexRef(sharedWall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 100.0
        )
        val openingDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.VERTICAL,
            offsetMm = 100.0
        )
        val beforeResolutions = mapOf(
            lowDimId to resolution(lowDimId),
            highDimId to resolution(highDimId),
            openingDimId to resolution(openingDimId)
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetSelection(Selection.Wall(plan.sharedWallId)))
        val before = model.snapshot()

        send(EditorIntent.SplitWall(100.0))

        assertNull(state().errorMessage)
        assertEquals(EditorMessage(R.string.status_wall_split), state().statusMessage)
        assertEquals(EditorMessage(R.string.undo_split_wall), state().undoLabel)
        assertTrue(state().canUndo)
        assertFalse(state().canRedo)
        val selection = state().selection
        assertTrue(selection is Selection.Wall)
        val firstWallId = (selection as Selection.Wall).id
        assertTrue(model.getOrNull(plan.sharedWallId) == null)
        val splitWalls = model.snapshot().values.filterIsInstance<WallElement>()
            .filter { it.id != firstWallId && it.axis.start.y == 100.0 && it.axis.end.y == 200.0 }
        assertEquals(1, splitWalls.size)
        val secondWallId = splitWalls.single().id
        assertEquals(100.0, (model.get(firstWallId) as WallElement).lengthMm, 1e-9)
        assertEquals(100.0, (model.get(secondWallId) as WallElement).lengthMm, 1e-9)

        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(firstWallId, opening.wallId)
        assertEquals(20.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(Point2D(200.0, 20.0), opening.placement.start)
        assertEquals(Point2D(200.0, 60.0), opening.placement.end)

        assertEquals(
            firstWallId,
            ((model.get(lowDimId) as DimensionElement).anchorA as WallPointRef).elementId
        )
        val highAnchor = (model.get(highDimId) as DimensionElement).anchorA as WallPointRef
        assertEquals(secondWallId, highAnchor.elementId)
        assertEquals(50.0, highAnchor.offsetFromStartMm, 1e-9)
        for ((dimensionId, beforeResolution) in beforeResolutions) {
            val afterResolution = resolution(dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        val leftRoom = model.get(plan.leftRoomId) as RoomElement
        val rightRoom = model.get(plan.rightRoomId) as RoomElement
        assertTrue(leftRoom.wallIds.contains(firstWallId))
        assertTrue(leftRoom.wallIds.contains(secondWallId))
        assertTrue(rightRoom.wallIds.contains(firstWallId))
        assertTrue(rightRoom.wallIds.contains(secondWallId))
        FloorPlan.validatePlan(model.snapshot())
        val afterSplit = model.snapshot()

        send(EditorIntent.Undo)
        assertEquals(before, model.snapshot())
        assertTrue(state().canRedo)
        assertEquals(EditorMessage(R.string.undo_split_wall), state().redoLabel)
        assertFalse(state().canUndo)
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Redo)
        assertEquals(afterSplit, model.snapshot())
        assertTrue(state().canUndo)
        assertFalse(state().canRedo)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun reverseWallPorAccionContextualConservaCotasHuecosYUndoRedo() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.WINDOW,
            100.0,
            300.0,
            1200.0,
            WallFace.LEFT,
            frameDepthMm = 1.0
        )
        val pointDimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 250.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 400.0
        )
        val faceDimId = DimensionPlan.create(
            model,
            WallFaceRef(wallId, WallFace.LEFT, 250.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.ALIGNED,
            offsetMm = 400.0
        )
        val edgeDimId = DimensionPlan.create(
            model,
            OpeningEdgeRef(openingId, DimensionOpeningEdge.START),
            OpeningEdgeRef(openingId, DimensionOpeningEdge.END),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 300.0
        )
        val dimensionIds = listOf(pointDimId, faceDimId, edgeDimId)
        val beforeResolutions = dimensionIds.associateWith { resolution(it) }
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val before = model.snapshot()
        val openingBefore = before[openingId] as WallOpeningElement

        send(EditorIntent.InvokeContextAction(ContextActionId.REVERSE_WALL))

        assertNull(state().errorMessage)
        assertEquals(EditorMessage(R.string.status_wall_reversed), state().statusMessage)
        assertEquals(EditorMessage(R.string.undo_reverse_wall), state().undoLabel)
        assertEquals(Selection.Wall(wallId), state().selection)
        assertTrue(state().canUndo)
        val reversed = model.get(wallId) as WallElement
        assertEquals(Point2D(1000.0, 0.0), reversed.axis.start)
        assertEquals(Point2D(0.0, 0.0), reversed.axis.end)
        val openingAfter = model.get(openingId) as WallOpeningElement
        assertEquals(wallId, openingAfter.wallId)
        assertEquals(600.0, openingAfter.offsetFromStartMm, 1e-9)
        assertEquals(WallFace.RIGHT, openingAfter.referenceFace)
        assertEquals(openingBefore.placement.end, openingAfter.placement.start)
        assertEquals(openingBefore.placement.start, openingAfter.placement.end)
        for ((dimensionId, beforeResolution) in beforeResolutions) {
            val afterResolution = resolution(dimensionId)
            assertEquals(DimensionResolutionStatus.OK, afterResolution.status)
            assertEquals(beforeResolution.valueMm!!, afterResolution.valueMm!!, 1e-6)
            assertPointEquals(beforeResolution.pointA!!, afterResolution.pointA!!)
            assertPointEquals(beforeResolution.pointB!!, afterResolution.pointB!!)
        }
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        FloorPlan.validatePlan(model.snapshot())
        val afterReverse = model.snapshot()

        send(EditorIntent.Undo)
        assertEquals(before, model.snapshot())
        assertEquals(Selection.Wall(wallId), state().selection)
        assertEquals(EditorMessage(R.string.undo_reverse_wall), state().redoLabel)
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Redo)
        assertEquals(afterReverse, model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun splitWallRechazaCortesInvalidosSinModificarModeloNiHistorial() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            400.0,
            300.0,
            2100.0,
            WallFace.LEFT
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val before = model.snapshot()
        val revisionBefore = model.currentRevision()

        send(EditorIntent.SplitWall(500.0))

        assertEquals(EditorErrorMessages.WALL_CROSSES_OPENING, state().errorMessage)
        assertNotNull(state().errorDetail)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
        assertFalse(state().canRedo)
        assertEquals(openingId, (model.get(openingId) as WallOpeningElement).id)

        send(EditorIntent.SplitWall(5000.0))
        assertEquals(EditorErrorMessages.WALL_SPLIT_POINT, state().errorMessage)
        assertNotNull(state().errorDetail)
        assertEquals(before, model.snapshot())
        assertEquals(revisionBefore, model.currentRevision())
        assertFalse(state().canUndo)
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun operacionesConsecutivasSplitYReverseConUndoCompleto() {
        val wallId = FloorPlan.createWallAt(
            model,
            Point2D(0.0, 0.0),
            Point2D(1000.0, 0.0),
            200.0
        )
        val wall = model.get(wallId) as WallElement
        val openingId = FloorPlan.addOpening(
            model,
            wallId,
            OpeningType.DOOR,
            600.0,
            200.0,
            2100.0,
            WallFace.LEFT
        )
        val dimId = DimensionPlan.create(
            model,
            WallPointRef(wallId, 750.0),
            VertexRef(wall.endVertexId),
            DimensionOrientation.HORIZONTAL,
            offsetMm = 200.0
        )
        viewModel = EditorViewModel(model)
        send(EditorIntent.SetSelection(Selection.Wall(wallId)))
        val before = model.snapshot()

        send(EditorIntent.SplitWall(500.0))
        val firstWallId = (state().selection as Selection.Wall).id
        assertEquals(1, state().planSnapshot.values.count { it is WallOpeningElement })
        val afterSplit = model.snapshot()
        val dimAfterSplit = model.get(dimId) as DimensionElement
        val secondPartAnchor = dimAfterSplit.anchorA as WallPointRef
        assertTrue(secondPartAnchor.elementId != wallId)
        assertTrue(secondPartAnchor.elementId != firstWallId)
        assertEquals(250.0, secondPartAnchor.offsetFromStartMm, 1e-9)
        assertTrue(DimensionValidation.unresolvedIds(model.snapshot()).isEmpty())
        FloorPlan.validatePlan(model.snapshot())

        // Invertir el segundo tramo (donde están hueco y cota).
        send(EditorIntent.SetSelection(Selection.Wall(secondPartAnchor.elementId)))
        send(EditorIntent.ReverseWall)
        assertNull(state().errorMessage)
        assertEquals(EditorMessage(R.string.undo_reverse_wall), state().undoLabel)
        val reversedWall = model.get(secondPartAnchor.elementId) as WallElement
        assertEquals(Point2D(1000.0, 0.0), reversedWall.axis.start)
        assertEquals(Point2D(500.0, 0.0), reversedWall.axis.end)
        val opening = model.get(openingId) as WallOpeningElement
        assertEquals(secondPartAnchor.elementId, opening.wallId)
        assertEquals(200.0, opening.offsetFromStartMm, 1e-9)
        assertEquals(WallFace.RIGHT, opening.referenceFace)
        val dimAfterReverse = model.get(dimId) as DimensionElement
        val reversedAnchor = dimAfterReverse.anchorA as WallPointRef
        assertEquals(secondPartAnchor.elementId, reversedAnchor.elementId)
        assertEquals(250.0, reversedAnchor.offsetFromStartMm, 1e-9)
        assertEquals(DimensionResolutionStatus.OK, resolution(dimId).status)
        assertTrue(state().unresolvedDimensionIds.isEmpty())
        val afterReverse = model.snapshot()
        FloorPlan.validatePlan(model.snapshot())

        send(EditorIntent.Undo)
        assertEquals(afterSplit, model.snapshot())
        send(EditorIntent.Undo)
        assertEquals(before, model.snapshot())
        assertFalse(state().canUndo)
        assertTrue(state().canRedo)
        send(EditorIntent.Redo)
        assertEquals(afterSplit, model.snapshot())
        send(EditorIntent.Redo)
        assertEquals(afterReverse, model.snapshot())
        FloorPlan.validatePlan(model.snapshot())
    }

    @Test
    fun mensajesDeErrorDeSplitYReverseSeMapean() {
        assertEquals(
            EditorErrorMessages.WALL_SPLIT_POINT,
            EditorErrorMessages.fromThrowable(
                RuntimeException("El punto de división debe estar en el interior de la pared")
            ).message
        )
        assertEquals(
            EditorErrorMessages.WALL_REVERSE,
            EditorErrorMessages.fromThrowable(
                RuntimeException("No se puede invertir la pared w1: hueco fuera de límites")
            ).message
        )
    }
}
