package com.personal.laserplan.geometry.bim

import com.personal.laserplan.geometry.bim.derivation.BimDerivationCoordinator
import com.personal.laserplan.geometry.bim.derivation.BimDerivationEvaluator
import com.personal.laserplan.geometry.bim.derivation.BimDerivationKind
import com.personal.laserplan.geometry.bim.derivation.BimDerivationRequirement
import com.personal.laserplan.geometry.bim.derivation.BimDerivationScope
import com.personal.laserplan.geometry.bim.derivation.BimElementRef
import com.personal.laserplan.geometry.bim.derivation.BimKernelDerivationEvaluator
import com.personal.laserplan.geometry.bim.derivation.BimPublicationException
import com.personal.laserplan.geometry.bim.derivation.failingUnion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class BimChangeSetTest {
    private val host = BimWallId("host")
    private val tail = BimWallId("tail")
    private val node = BimNodeId("middle")
    private val window = BimOpeningId("window")

    private fun source() = testDocument(
        listOf(TestWall(0.0, 0.0, 4_000.0, 0.0, id = "host")),
        listOf(TestOpening(0, 2_500.0, 600.0, 900.0, 1_000.0, id = "window"))
    )

    private val split = BimCommand.SplitWall(host, BimPoint2(2_000.0, 0.0), node, tail)

    @Test
    fun aSplitIsDescribedByTypedChangesAndReversedByUndo() {
        val before = source()
        val result = BimCommandProcessor.execute(before, split)
        val change = result.changeSet

        assertEquals(
            listOf(
                BimElementRef.of(node) to BimChangeType.CREATED,
                BimElementRef.of(window) to BimChangeType.MODIFIED,
                BimElementRef.of(host) to BimChangeType.MODIFIED,
                BimElementRef.of(tail) to BimChangeType.CREATED
            ),
            change.changes.map { it.element to it.type }
        )
        assertEquals(
            listOf("opening.hostWallId", BimNumericParameterIds.OPENING_OFFSET),
            change.changes.single { it.element == BimElementRef.of(window) }.parameterIds.sorted()
        )
        assertTrue(
            BimRelationChange(
                BimRelationKind.OPENING_HOST, BimElementRef.of(window), BimElementRef.of(tail), true
            ) in change.relationChanges
        )
        assertEquals(
            listOf(
                BimCorrespondence.OpeningRemap(window, host, tail, 2_500.0, 500.0),
                BimCorrespondence.WallSplit(host, tail, node, 2_000.0, 4_000.0)
            ),
            change.correspondences
        )
        assertEquals(
            listOf(BimDerivationKind.WALL_BANDS, BimDerivationKind.WALL_SOLIDS, BimDerivationKind.PLAN_PROJECTION),
            change.invalidatedDerivations.map { it.kind }
        )

        val undone = BimCommandProcessor.undo(result.document, change)
        assertEquals(Bim3TopologyCommandCases.content(before), Bim3TopologyCommandCases.content(undone.document))
        assertEquals(change.correspondences.map { it.inverse() }, undone.changeSet.correspondences)
    }

    @Test
    fun aRemappedOffsetLosesItsProvenanceAndUndoRestoresIt() {
        val record = BimParameterProvenance(
            window.value, BimNumericParameterIds.OPENING_OFFSET, BimNumericOrigin.MANUAL, "2500"
        )
        val history = BimCommandHistory(source())
        history.execute(BimCommand.PutParameterProvenance(record))
        history.execute(split)
        assertTrue(history.document.parameterProvenance().isEmpty())
        history.undo()
        assertEquals(listOf(record), history.document.parameterProvenance())
    }

    @Test
    fun aSplitNeverCreatesASecondNodeOnTheSamePoint() {
        val level = source().levels().single().id
        val occupied = BimCommandProcessor.execute(
            source(), BimCommand.PutNode(BimNode(BimNodeId("loose"), level, BimPoint2(2_000.0, 0.0)))
        ).document
        val failure = assertFailsWith<BimModelException> { BimCommandProcessor.execute(occupied, split) }
        assertTrue("SPLIT_NODE_COINCIDENT" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun aMeetingWithoutExactCoordinatesIsOfferedButNeverConfirmed() {
        // Los extremos con mantisa completa no dejan ningún punto representable en el eje.
        val document = testDocument(listOf(TestWall(0.1, 0.2, 1_000.0000000000001, 333.3333333333333)))
        val level = document.levels().single().id
        val cursor = BimPoint2(333.4, 111.2)
        val candidate = BimWallConnection.detect(document, level, cursor, 10.0)
        assertTrue(candidate is BimConnectionCandidate.NotRepresentable, candidate.toString())
        val failure = assertFailsWith<BimModelException> {
            BimWallConnection.create(
                document, level, BimWallEnd.Free(BimPoint2(0.0, 900.0)), BimWallEnd.Connected(candidate)
            )
        }
        assertTrue("CONNECTION_POINT_NOT_REPRESENTABLE" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun aCommandWithoutEffectCanStillBeUndone() {
        val history = BimCommandHistory(source())
        history.execute(BimCommand.PutWall(history.document.wall(host)!!))
        history.undo()
        history.redo()
        assertEquals(source().walls(), history.document.walls())
    }

    @Test
    fun undoAndRedoInheritTheDerivationsTheOperationHadToProve() {
        var fail = false
        val kernel = BimKernelDerivationEvaluator()
        val coordinator = BimDerivationCoordinator(
            testDocument(
                listOf(
                    TestWall(0.0, 0.0, 4_000.0, 0.0, id = "host"),
                    TestWall(4_000.0, 0.0, 4_000.0, 3_000.0, id = "side")
                )
            ),
            BimDerivationEvaluator { document, kind, scope ->
                (if (fail) failingUnion else kernel).evaluate(document, kind, scope)
            },
            cacheCapacity = 0
        )
        val consumed = listOf(
            BimDerivationRequirement(BimDerivationKind.WALL_BANDS, BimDerivationScope.Document, setOf(tail))
        )
        coordinator.execute(split, consumed)

        fail = true
        val published = coordinator.state
        // El muro exigido desaparece al deshacer: se comprueba el que lo absorbe.
        assertFailsWith<BimPublicationException.Rejected> { coordinator.undo() }
        assertTrue(published === coordinator.state)
        fail = false
        coordinator.undo()
        assertEquals(consumed, coordinator.state.changeSet!!.requirements)

        fail = true
        val undone = coordinator.state
        assertFailsWith<BimPublicationException.Rejected> { coordinator.redo() }
        assertTrue(undone === coordinator.state)
        fail = false
        coordinator.redo()
        assertEquals(consumed, coordinator.state.changeSet!!.requirements)
    }
}
