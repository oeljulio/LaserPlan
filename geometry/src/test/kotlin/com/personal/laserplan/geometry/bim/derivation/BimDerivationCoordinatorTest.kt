package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.Bim3DerivationQuality
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimModelException
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimWall
import com.personal.laserplan.geometry.bim.BimWallId
import com.personal.laserplan.geometry.jts.Bim3OverlayFailure
import com.personal.laserplan.geometry.jts.Bim3PlanarOverlayOperations
import com.personal.laserplan.geometry.jts.BimJtsRegion
import com.personal.laserplan.geometry.jts.BimJtsWallProfile
import com.personal.laserplan.geometry.jts.BimPlanarOverlayAdapter
import com.personal.laserplan.geometry.bim.derivation.BimDerivationFixtures as F
import java.util.concurrent.CancellationException
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Evaluador productivo que cuenta llamadas y permite intervenir antes de calcular. */
internal class ProbeEvaluator(
    private val delegate: BimDerivationEvaluator = BimKernelDerivationEvaluator()
) : BimDerivationEvaluator {
    val calls = AtomicInteger()
    var before: (BimDerivationKind) -> Unit = {}

    override fun evaluate(
        document: BimDocument,
        kind: BimDerivationKind,
        scope: BimDerivationScope
    ): BimDerivationOutcome<BimDerivationValue> {
        calls.incrementAndGet()
        before(kind)
        return delegate.evaluate(document, kind, scope)
    }
}

/** La unión de grupos de varios muros falla: ese grupo queda DEGRADED; los demás, VALID. */
internal val failingUnion = BimKernelDerivationEvaluator(
    object : Bim3PlanarOverlayOperations by BimPlanarOverlayAdapter {
        override fun partition(profiles: List<BimJtsWallProfile>): List<BimJtsRegion> {
            if (profiles.size > 1) throw Bim3OverlayFailure("union")
            return BimPlanarOverlayAdapter.partition(profiles)
        }
    }
)

internal val groundPlan = BimDerivationTarget.planView(F.ground)
internal val upperPlan = BimDerivationTarget.planView(F.upper)
internal val bandsView = BimDerivationTarget(
    BimDerivationKind.WALL_BANDS, BimDerivationScope.Document, BimDerivationPurpose.PRESENTATION
)
internal val solidsQuery = BimDerivationTarget(
    BimDerivationKind.WALL_SOLIDS, BimDerivationScope.Document, BimDerivationPurpose.SPATIAL_QUERY
)

internal fun BimDerivationCoordinator.derive(target: BimDerivationTarget): BimDerivationDisposition? =
    request(target)?.let { run(it) }

internal fun height(mm: Double): BimCommand = BimCommand.PutWall(F.w1.copy(heightMm = mm))
internal fun thickness(mm: Double): BimCommand = BimCommand.PutWall(F.w1.copy(thicknessMm = mm))

internal fun renameGround(document: BimDocument): BimCommand =
    BimCommand.PutLevel(document.level(F.ground)!!.copy(name = "Planta baja"))

/** Muro sin nodos comunes que solapa a w1: ambos grupos quedan INVALID; w3 sigue VALID. */
internal val overlappingWall: BimCommand = run {
    val nodes = listOf(BimPoint2(500.0, 50.0), BimPoint2(3_000.0, 50.0))
        .mapIndexed { i, point -> BimNode(BimNodeId("m$i"), F.ground, point) }
    val wall = BimWall(BimWallId("x1"), nodes[0].id, nodes[1].id, F.ground, 0.0, 100.0, 2_800.0)
    BimCommand.Batch(nodes.map { BimCommand.PutNode(it) } + BimCommand.PutWall(wall))
}

internal fun requireBands(wall: BimWallId? = null) = listOf(
    BimDerivationRequirement(BimDerivationKind.WALL_BANDS, BimDerivationScope.Document, setOfNotNull(wall))
)

class BimDerivationCoordinatorTest {
    private val probe = ProbeEvaluator()
    private val coordinator = BimDerivationCoordinator(F.document(), probe)

    private fun unavailable(usability: BimDerivationUsability<*>): BimDerivationUnavailability =
        assertIs<BimDerivationUsability.Unavailable>(usability).reason

    private fun plan(target: BimDerivationTarget = groundPlan) =
        (assertIs<BimDerivationUsability.Usable<BimDerivationValue>>(coordinator.state.usability(target)).value
            as BimDerivationValue.Plan).projection

    private fun current(target: BimDerivationTarget) =
        assertIs<BimDerivationState.Current<BimDerivationValue>>(coordinator.state.derivation(target))

    @Test
    fun requestRunAndConsumeKeepDocumentAndHistory() {
        val before = coordinator.state
        val job = assertNotNull(coordinator.request(groundPlan))
        assertEquals(BimDerivationUnavailability.Lifecycle.PENDING, unavailable(coordinator.state.usability(groundPlan)))
        assertNull(coordinator.request(groundPlan), "En curso: no se duplica el trabajo.")
        assertEquals(BimDerivationDisposition.ACCEPTED, coordinator.run(job))
        assertEquals(before.document.revision, plan().sourceRevision)
        assertSame(before.document, coordinator.state.document)
        assertSame(before.changeSet, coordinator.state.changeSet)
        assertTrue(coordinator.state.generation > before.generation && !coordinator.state.canUndo)
        assertNull(coordinator.request(groundPlan))
        assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, coordinator.run(job))
        assertEquals(1, probe.calls.get())
    }

    @Test
    fun publishedSnapshotsAreImmutable() {
        coordinator.derive(groundPlan)
        val snapshot = coordinator.state
        coordinator.execute(thickness(200.0))
        assertIs<BimDerivationState.Current<BimDerivationValue>>(snapshot.derivation(groundPlan))
        assertTrue(!snapshot.canUndo && coordinator.state.canUndo)
        assertIs<BimDerivationState.Stale>(coordinator.state.derivation(groundPlan))
    }

    @Test
    fun valueIsReusedAcrossRevisionsUndoAndPurposes() {
        coordinator.derive(groundPlan)
        val original = plan()
        coordinator.execute(renameGround(coordinator.state.document))
        assertSame(original, plan())
        assertEquals(original.sourceRevision, current(groundPlan).computedId.sourceRevision)

        coordinator.execute(thickness(200.0))
        coordinator.derive(groundPlan)
        coordinator.undo()
        assertNull(coordinator.request(groundPlan), "Mismas entradas que antes: caché.")
        assertSame(original, plan())
        assertEquals(coordinator.state.document.revision, current(groundPlan).id.sourceRevision)
        assertEquals(2, probe.calls.get())

        coordinator.derive(bandsView)
        val spatial = bandsView.copy(purpose = BimDerivationPurpose.SPATIAL_QUERY)
        assertNull(coordinator.request(spatial))
        assertSame(current(bandsView).computed, current(spatial).computed)
        assertEquals(3, probe.calls.get())
    }

    @Test
    fun cacheIsBounded() {
        val small = BimDerivationCoordinator(F.document(), probe, cacheCapacity = 1)
        small.derive(groundPlan)
        small.execute(thickness(200.0))
        small.derive(groundPlan)
        small.undo()
        assertNotNull(small.request(groundPlan))
    }

    @Test
    fun resultsOfAnObsoleteRevisionAreNeverIncorporated() {
        val queued = assertNotNull(coordinator.request(bandsView))
        coordinator.execute(height(2_900.0))
        assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, coordinator.run(queued))
        assertEquals(0, probe.calls.get(), "Un trabajo ya obsoleto no se calcula.")

        val running = assertNotNull(coordinator.request(bandsView))
        probe.before = {
            probe.before = {}
            coordinator.execute(height(2_700.0))
        }
        assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, coordinator.run(running))
        assertIs<BimDerivationState.Stale>(coordinator.state.derivation(bandsView))
    }

    @Test
    fun cancellationLeavesNoResultAndDoesNotAffectANewJob() {
        val first = assertNotNull(coordinator.request(bandsView))
        coordinator.cancel(first)
        assertIs<BimDerivationState.NotRequested>(coordinator.state.derivation(bandsView))
        val second = assertNotNull(coordinator.request(bandsView))
        coordinator.cancel(first)
        assertEquals(BimDerivationDisposition.CANCELLED, coordinator.run(first))
        assertIs<BimDerivationState.Pending>(coordinator.state.derivation(bandsView))

        probe.before = { coordinator.cancel(second) }
        assertEquals(BimDerivationDisposition.CANCELLED, coordinator.run(second))
        assertIs<BimDerivationState.NotRequested>(coordinator.state.derivation(bandsView))

        probe.before = { throw CancellationException() }
        val third = assertNotNull(coordinator.request(bandsView))
        assertEquals(BimDerivationDisposition.CANCELLED, coordinator.run(third))

        probe.before = {}
        val fourth = assertNotNull(coordinator.request(bandsView))
        assertEquals(BimDerivationDisposition.CANCELLED, coordinator.run(fourth, BimCancellation { true }))
        assertEquals(BimDerivationDisposition.ACCEPTED, coordinator.derive(bandsView))
    }

    @Test
    fun failuresAreRetriedABoundedNumberOfTimes() {
        probe.before = { error("fallo") }
        repeat(BimDerivationCoordinator.MAX_ATTEMPTS) {
            assertEquals(BimDerivationDisposition.ACCEPTED, coordinator.derive(bandsView))
        }
        assertNull(coordinator.request(bandsView))
        val failed = assertIs<BimDerivationState.Failed>(coordinator.state.derivation(bandsView))
        assertEquals("DERIVATION_EXCEPTION", failed.diagnostic.code)
        assertEquals(BimDerivationUnavailability.Lifecycle.FAILED, unavailable(coordinator.state.usability(bandsView)))

        probe.before = {}
        coordinator.execute(height(2_900.0))
        assertEquals(BimDerivationDisposition.ACCEPTED, coordinator.derive(bandsView))
        current(bandsView)
    }

    @Test
    fun anErrorPropagatesAndDoesNotLeaveTheSlotPending() {
        probe.before = { throw StackOverflowError() }
        val job = assertNotNull(coordinator.request(bandsView))
        assertFailsWith<StackOverflowError> { coordinator.run(job) }
        assertIs<BimDerivationState.Failed>(coordinator.state.derivation(bandsView))
    }

    @Test
    fun contradictoryResponsesKeepTheFirstAndAreReported() {
        // Durante el primer cálculo se ejecuta otra vez el mismo trabajo, que responde VALID.
        var calls = 0
        var reentrant: () -> Unit = {}
        val subject = BimDerivationCoordinator(F.document(), { document, kind, scope ->
            if (++calls == 1) {
                reentrant()
                failingUnion.evaluate(document, kind, scope)
            } else {
                BimKernelDerivationEvaluator().evaluate(document, kind, scope)
            }
        })
        val job = assertNotNull(subject.request(bandsView))
        reentrant = { assertEquals(BimDerivationDisposition.ACCEPTED, subject.run(job)) }
        assertEquals(BimDerivationDisposition.CONFLICT, subject.run(job))
        val kept = assertIs<BimDerivationState.Current<BimDerivationValue>>(subject.state.derivation(bandsView))
        assertEquals(Bim3DerivationQuality.VALID, kept.computed.quality)
        assertEquals(listOf("DERIVATION_CONFLICT"), subject.state.conflicts.map { it.code })
    }

    @Test
    fun groupsKeepTheirOwnQuality() {
        val degraded = BimDerivationCoordinator(F.document(), failingUnion)
        for (target in listOf(bandsView, bandsView.copy(purpose = BimDerivationPurpose.SPATIAL_QUERY), solidsQuery)) {
            degraded.derive(target)
            val state = degraded.state
            assertIs<BimDerivationUsability.Usable<BimWallGroupView>>(state.groupUsability(target, F.w3.id))
            val triangle = state.groupUsability(target, F.w1.id)
            if (target.purpose == BimDerivationPurpose.PRESENTATION) {
                val view = assertIs<BimDerivationUsability.DiagnosticOnly<BimWallGroupView>>(triangle).value
                assertTrue(view.cells.isEmpty() && view.diagnosticPrisms.isNotEmpty())
            } else {
                assertEquals(BimDerivationUnavailability.Quality.DEGRADED, unavailable(triangle))
                assertEquals(BimDerivationUnavailability.Quality.DEGRADED, unavailable(state.usability(target)))
            }
        }
        val solids = assertIs<BimDerivationUsability.Usable<BimWallGroupView>>(
            degraded.state.groupUsability(solidsQuery, F.w3.id)
        ).value
        assertEquals(listOf(F.w3.id), solids.group.wallIds)
        assertTrue(solids.bodies.isNotEmpty() && solids.bodies.all { it.contributingWallIds == listOf(F.w3.id) })
        assertEquals(
            BimDerivationUnavailability.Policy.UNKNOWN_GROUP,
            unavailable(degraded.state.groupUsability(solidsQuery, BimWallId("nope")))
        )
    }

    @Test
    fun quantitiesAreNeverConsumable() {
        val target = solidsQuery.copy(purpose = BimDerivationPurpose.QUANTITIES)
        coordinator.derive(target)
        val expected = BimDerivationUnavailability.Policy.PURPOSE_NOT_ENABLED
        assertEquals(expected, unavailable(coordinator.state.usability(target)))
        assertEquals(expected, unavailable(coordinator.state.groupUsability(target, F.w1.id)))
    }

    @Test
    fun requiredDerivationGatesTheWholePublication() {
        val before = coordinator.state
        val rejection = assertFailsWith<BimPublicationException.Rejected> {
            coordinator.execute(overlappingWall, requireBands(F.w1.id))
        }
        assertEquals(BimDerivationUnavailability.Quality.INVALID, rejection.reason)
        assertTrue(rejection.diagnostics.any { it.code == "DISCONNECTED_GROUP_OVERLAP" })
        assertFailsWith<BimPublicationException.Rejected> {
            coordinator.execute(overlappingWall, requireBands())
        }
        assertSame(before, coordinator.state)

        // Un grupo independiente VALID no queda bloqueado por el fallo de otro.
        coordinator.execute(overlappingWall, requireBands(F.w3.id))
        val precondition = requireBands().single().target
        assertEquals(coordinator.state.document.revision, current(precondition).id.sourceRevision)
        assertEquals(BimDerivationUnavailability.Quality.INVALID, unavailable(coordinator.state.usability(precondition)))
    }

    @Test
    fun aRejectedUndoOrRedoDoesNotMoveTheStacks() {
        coordinator.execute(overlappingWall)
        coordinator.execute(BimCommand.RemoveWall(BimWallId("x1")))
        val before = coordinator.state
        assertFailsWith<BimPublicationException.Rejected> { coordinator.undo(requireBands(F.w1.id)) }
        assertSame(before, coordinator.state)
        coordinator.undo()
        coordinator.undo()
        val undone = coordinator.state
        assertFailsWith<BimPublicationException.Rejected> { coordinator.redo(requireBands(F.w1.id)) }
        assertSame(undone, coordinator.state)
        assertNotNull(coordinator.redo(requireBands(F.w3.id)))
    }

    @Test
    fun aRejectedOrCancelledPreparationPublishesNothing() {
        val before = coordinator.state
        assertFailsWith<BimPublicationException.Cancelled> {
            coordinator.execute(height(2_900.0), cancellation = BimCancellation { true })
        }
        assertFailsWith<BimModelException> { coordinator.execute(height(1.0)) }
        probe.before = { error("fallo") }
        val failed = assertFailsWith<BimPublicationException.Rejected> {
            coordinator.execute(height(2_900.0), requireBands())
        }
        assertEquals(BimDerivationUnavailability.Lifecycle.FAILED, failed.reason)
        assertSame(before, coordinator.state)
        val conflict = assertFailsWith<BimPublicationException.Conflict> {
            coordinator.execute(height(2_900.0), expectedRevision = 0L)
        }
        assertEquals(before.document.revision, conflict.actualRevision)
        assertNull(coordinator.redo())
    }

    @Test
    fun aRevisionPublishedDuringPreparationIsAConflict() {
        probe.before = {
            probe.before = {}
            coordinator.execute(renameGround(coordinator.state.document))
        }
        assertFailsWith<BimPublicationException.Conflict> { coordinator.execute(height(2_900.0), requireBands()) }
        assertEquals(2_800.0, coordinator.state.document.wall(F.w1.id)!!.heightMm)
        assertEquals("Planta baja", coordinator.state.document.level(F.ground)!!.name)
    }

    @Test
    fun aDerivationCompletedDuringPreparationIsNotLost() {
        probe.before = { kind ->
            if (kind == BimDerivationKind.WALL_BANDS) coordinator.derive(groundPlan)
        }
        // Cambiar el alto de una puerta afecta a las bandas, no a la planta.
        coordinator.execute(BimCommand.PutOpening(F.door.copy(heightMm = 2_000.0)), requireBands())
        plan()
    }

    @Test
    fun removingALevelDropsItsSlotAndLateWork() {
        val job = assertNotNull(coordinator.request(upperPlan))
        coordinator.execute(
            BimCommand.Batch(
                listOf(
                    BimCommand.RemoveWall(F.w3.id), BimCommand.RemoveNode(F.d.id),
                    BimCommand.RemoveNode(F.e.id), BimCommand.RemoveLevel(F.upper)
                )
            )
        )
        assertEquals(BimDerivationDisposition.DISCARDED_NOT_REQUESTED, coordinator.run(job))
        assertIs<BimDerivationState.NotRequested>(coordinator.state.derivation(upperPlan))
        coordinator.undo()
        assertEquals(BimDerivationDisposition.ACCEPTED, coordinator.derive(upperPlan))
    }

    @Test
    fun concurrentCommandsAndDerivationsNeverExposeAStaleResult() {
        val targets = listOf(groundPlan, upperPlan, bandsView, solidsQuery)
        val failures = AtomicReference<Throwable>()
        fun check(state: BimPublishedState) {
            for (target in targets) {
                val slot = state.derivation(target)
                if (slot !is BimDerivationState.Current) continue
                val expected = BimDerivationId.of(state.document, target.kind, target.scope, target.purpose)
                assertEquals(expected, slot.id)
            }
        }
        fun worker(block: (Int) -> Unit) = thread {
            try {
                repeat(20) { block(it); check(coordinator.state) }
            } catch (failure: Throwable) {
                failures.set(failure)
            }
        }
        val workers = listOf(
            worker { i ->
                try {
                    coordinator.execute(if (i % 2 == 0) height(2_900.0) else thickness(180.0))
                } catch (expected: BimPublicationException.Conflict) {
                }
            },
            worker { i ->
                try {
                    if (i % 2 == 0) coordinator.undo() else coordinator.redo()
                } catch (expected: BimPublicationException.Conflict) {
                }
            },
            worker { coordinator.derive(targets[it % targets.size]) },
            worker { coordinator.derive(targets[(it + 1) % targets.size]) }
        )
        workers.forEach { it.join() }
        failures.get()?.let { throw it }
        assertTrue(coordinator.state.conflicts.isEmpty())
    }
}
