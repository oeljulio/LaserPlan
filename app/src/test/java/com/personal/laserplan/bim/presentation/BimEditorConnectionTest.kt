package com.personal.laserplan.bim.presentation

import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimConnectionCandidate
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimOpening
import com.personal.laserplan.geometry.bim.BimOpeningId
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimSillHeight
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallEnd
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.persistence.BimNativeFileStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.ConscryptMode
import java.nio.file.Files

/** Filas T-017 a T-022 y T-027: captura y confirmación de conexiones en el editor. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
@ConscryptMode(ConscryptMode.Mode.OFF)
class BimEditorConnectionTest {
    /** Editor sobre un documento preparado con los comandos dados. */
    private fun editor(build: (BimDocument) -> List<BimCommand>): BimEditorViewModel {
        val directory = Files.createTempDirectory("laserplan-bim-connection")
        val empty = BimNativeFileStore.load(directory).document
        val commands = build(empty)
        if (commands.isNotEmpty()) {
            val prepared = com.personal.laserplan.geometry.bim.BimCommandProcessor
                .execute(empty, BimCommand.Batch(commands)).document
            BimNativeFileStore.save(directory, prepared)
        }
        return BimEditorViewModel(directory)
    }

    private fun wall(
        document: BimDocument, id: String, from: BimPoint2, to: BimPoint2,
        base: Double = 0.0, thickness: Double = 100.0, height: Double = 1_000.0
    ) = document.levels().single().id.let { level ->
        listOf(
            BimCommand.PutNode(BimNode(BimNodeId("$id-a"), level, from)),
            BimCommand.PutNode(BimNode(BimNodeId("$id-b"), level, to)),
            BimCommand.PutWall(
                BimWall(BimWallId(id), BimNodeId("$id-a"), BimNodeId("$id-b"), level, base, thickness, height)
            )
        )
    }

    private fun hostEditor() = editor { wall(it, "host", BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0)) }

    private fun BimEditorViewModel.draw(from: BimPoint2, to: BimPoint2) {
        setTool(BimEditorTool.WALL)
        onCanvasTap(from)
        onCanvasTap(to)
    }

    @Test
    fun withSnapOffNothingConnectsAndNewPointsAreCapturedToAMicrometre() {
        val viewModel = hostEditor()
        viewModel.toggleSnap()
        viewModel.draw(BimPoint2(1_000.00049, 2_000.0), BimPoint2(1_300.12345, 500.0))

        assertNull(viewModel.state.pendingConnection)
        val after = viewModel.state.document
        assertEquals(2, after.walls().size)
        assertTrue(after.nodes().any { it.position == BimPoint2(1_000.0, 2_000.0) })
        assertTrue(after.nodes().any { it.position == BimPoint2(1_300.123, 500.0) })
    }

    @Test
    fun axisSnapOffersATypedCandidateWithoutChangingTheDocument() {
        val viewModel = hostEditor()
        val before = viewModel.state.document
        // Lejos de la referencia perpendicular (x = 1000), que tiene prioridad propia.
        viewModel.draw(BimPoint2(1_000.0, 2_000.0), BimPoint2(1_300.0, 40.0))

        val end = viewModel.state.pendingConnection!!.end as BimWallEnd.Connected
        val candidate = end.candidate as BimConnectionCandidate.WallAxisPoint
        assertEquals(BimWallId("host"), candidate.wallId)
        assertEquals(1_300.0, candidate.stationMm, 0.0)
        assertEquals(BimPoint2(1_300.0, 0.0), candidate.point)
        assertEquals(before.revision, candidate.revision)
        assertSame(before, viewModel.state.document)
    }

    @Test
    fun confirmingABranchSplitsAndCreatesInOneRevision() {
        val viewModel = hostEditor()
        val before = viewModel.state.document
        viewModel.draw(BimPoint2(2_000.0, 2_000.0), BimPoint2(2_000.0, 0.0))
        viewModel.confirmConnection()

        val after = viewModel.state.document
        assertEquals(before.revision + 1, after.revision)
        assertEquals(3, after.walls().size)
        val branch = after.wall(viewModel.state.selectedWallId!!)!!
        val shared = after.walls().count { branch.endNodeId == it.startNodeId || branch.endNodeId == it.endNodeId }
        assertEquals(3, shared)
        assertNull(viewModel.state.pendingConnection)

        viewModel.undo()
        assertEquals(before.walls(), viewModel.state.document.walls())
        assertEquals(before.nodes(), viewModel.state.document.nodes())
        viewModel.redo()
        assertEquals(after.walls(), viewModel.state.document.walls())
        assertEquals(after.nodes(), viewModel.state.document.nodes())
    }

    /** Dos muros que se cruzan en planta sin solapar en altura. */
    @Test
    fun confirmingACrossingSplitsBothHostsWithOneSharedNode() {
        val viewModel = editor {
            wall(it, "low", BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0)) +
                wall(it, "high", BimPoint2(2_000.0, -2_000.0), BimPoint2(2_000.0, 2_000.0), base = 2_000.0)
        }
        val before = viewModel.state.document
        viewModel.draw(BimPoint2(3_000.0, 3_000.0), BimPoint2(2_010.0, 10.0))
        val candidate = (viewModel.state.pendingConnection!!.end as BimWallEnd.Connected).candidate
        assertEquals(
            listOf(BimWallId("high"), BimWallId("low")),
            (candidate as BimConnectionCandidate.WallAxisIntersection).hostWallIds
        )
        // Sin elegir anfitriones no se divide nada.
        viewModel.confirmConnection()
        assertSame(before, viewModel.state.document)

        viewModel.draw(BimPoint2(3_000.0, 3_000.0), BimPoint2(2_010.0, 10.0))
        viewModel.toggleHostWall(atStart = false, wallId = BimWallId("high"))
        viewModel.toggleHostWall(atStart = false, wallId = BimWallId("low"))
        viewModel.confirmConnection()

        val after = viewModel.state.document
        assertEquals(before.revision + 1, after.revision)
        assertEquals(5, after.walls().size)
        val node = after.wall(viewModel.state.selectedWallId!!)!!.endNodeId
        assertEquals(BimPoint2(2_000.0, 0.0), after.node(node)!!.position)
        assertEquals(5, after.walls().count { it.startNodeId == node || it.endNodeId == node })
    }

    @Test
    fun multiHostIntersectionRejectsPartialSelectionAtomically() {
        val viewModel = editor {
            wall(it, "horizontal", BimPoint2(-2_000.0, 0.0), BimPoint2(2_000.0, 0.0), height = 500.0) +
                wall(it, "vertical", BimPoint2(0.0, -2_000.0), BimPoint2(0.0, 2_000.0), base = 500.0, height = 500.0) +
                wall(it, "diagonal", BimPoint2(-2_000.0, 2_000.0), BimPoint2(2_000.0, -2_000.0), base = 1_000.0, height = 500.0)
        }
        val before = viewModel.state.document

        fun chooseCandidateAndDraw(): BimConnectionCandidate.WallAxisIntersection {
            viewModel.draw(BimPoint2(3_000.0, 3_000.0), BimPoint2(0.0, 0.0))
            return ((viewModel.state.pendingConnection!!.end as BimWallEnd.Connected)
                .candidate as BimConnectionCandidate.WallAxisIntersection)
        }

        val candidate = chooseCandidateAndDraw()
        assertEquals(3, candidate.hostWallIds.size)
        candidate.hostWallIds.take(2).forEach {
            viewModel.toggleHostWall(atStart = false, wallId = it)
        }
        viewModel.confirmConnection()

        assertSame(before, viewModel.state.document)
        assertTrue(viewModel.state.message, "todos los muros" in viewModel.state.message)

        val retry = chooseCandidateAndDraw()
        retry.hostWallIds.forEach {
            viewModel.toggleHostWall(atStart = false, wallId = it)
        }
        viewModel.confirmConnection()

        val after = viewModel.state.document
        assertEquals(before.revision + 1, after.revision)
        assertEquals(7, after.walls().size)
        val sharedNode = after.wall(viewModel.state.selectedWallId!!)!!.endNodeId
        assertEquals(7, after.walls().count {
            it.startNodeId == sharedNode || it.endNodeId == sharedNode
        })
    }

    @Test
    fun crossingWithoutAcceptingACandidateConnectsNothing() {
        val viewModel = hostEditor()
        val before = viewModel.state.document
        viewModel.draw(BimPoint2(2_000.0, -2_000.0), BimPoint2(2_000.0, 2_000.0))

        assertNull(viewModel.state.pendingConnection)
        assertSame(before, viewModel.state.document)
        assertTrue(viewModel.state.message, "WALL_INTERSECTION_NOT_SHARED" in viewModel.state.message)
    }

    @Test
    fun cancellingThePreviewLeavesNoTrace() {
        val viewModel = hostEditor()
        val before = viewModel.state.document
        viewModel.draw(BimPoint2(2_000.0, 2_000.0), BimPoint2(2_000.0, 0.0))
        assertNotNull(viewModel.state.pendingConnection)
        viewModel.toggleOrtho()
        assertNull(viewModel.state.pendingConnection)
        viewModel.toggleOrtho()
        viewModel.cancelConnection()
        viewModel.setTool(BimEditorTool.SELECT)

        assertNull(viewModel.state.pendingConnection)
        assertSame(before, viewModel.state.document)
        assertEquals(false, viewModel.state.canUndo)
        assertEquals(false, viewModel.state.hasUnsavedChanges)
        viewModel.confirmConnection()
        assertSame(before, viewModel.state.document)
    }

    @Test
    fun connectingThroughAnOpeningIsRejectedAtomically() {
        val viewModel = editor {
            wall(it, "host", BimPoint2(0.0, 0.0), BimPoint2(4_000.0, 0.0)) + BimCommand.PutOpening(
                BimOpening(
                    BimOpeningId("door"), BimWallId("host"), BimOpeningType.DOOR, 1_600.0, 900.0,
                    BimSillHeight.Defined(0.0), 900.0
                )
            )
        }
        val before = viewModel.state.document
        viewModel.draw(BimPoint2(2_000.0, 2_000.0), BimPoint2(2_000.0, 0.0))
        viewModel.confirmConnection()

        assertSame(before, viewModel.state.document)
        assertEquals(false, viewModel.state.canUndo)
        assertTrue(viewModel.state.message, "SPLIT_CUTS_OPENING" in viewModel.state.message)
    }

    @Test
    fun coincidentNodesAreNotJoinedWithoutAnExplicitChoice() {
        val viewModel = editor {
            wall(it, "low", BimPoint2(0.0, 0.0), BimPoint2(2_000.0, 0.0)) +
                wall(it, "high", BimPoint2(2_000.0, 0.0), BimPoint2(4_000.0, 0.0), base = 2_000.0)
        }
        val before = viewModel.state.document
        viewModel.draw(BimPoint2(2_000.0, 2_000.0), BimPoint2(2_000.0, 0.0))
        val candidate = (viewModel.state.pendingConnection!!.end as BimWallEnd.Connected).candidate
        assertEquals(
            listOf(BimNodeId("high-a"), BimNodeId("low-b")),
            (candidate as BimConnectionCandidate.AmbiguousCoincidentNodes).nodeIds
        )

        viewModel.confirmConnection()
        assertSame(before, viewModel.state.document)

        viewModel.draw(BimPoint2(2_000.0, 2_000.0), BimPoint2(2_000.0, 0.0))
        viewModel.chooseSurvivorNode(atStart = false, nodeId = BimNodeId("low-b"))
        viewModel.confirmConnection()
        val after = viewModel.state.document
        assertNull(after.node(BimNodeId("high-a")))
        assertEquals(before.revision + 1, after.revision)
        assertEquals(BimNodeId("low-b"), after.wall(BimWallId("high"))!!.startNodeId)
    }
}
