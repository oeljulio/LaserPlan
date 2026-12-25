package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.Bim3DerivationQuality
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimDiagnostic
import com.personal.laserplan.geometry.bim.BimDiagnosticSeverity
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.derivation.BimDerivationFixtures as F
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

private typealias State = BimDerivationState<String>

class BimDerivationStateTest {
    private val v1: BimDocument = F.document()
    /** Cambia la geometría de muros. */
    private val v2: BimDocument = F.apply(v1, BimCommand.PutWall(F.w1.copy(heightMm = 2_900.0))).document
    /** No cambia ninguna entrada de muros respecto a v1. */
    private val renamed: BimDocument =
        F.apply(v1, BimCommand.PutLevel(v1.level(F.ground)!!.copy(name = "Planta baja"))).document

    private val diagnostic = BimDiagnostic("TEST", BimDiagnosticSeverity.WARNING, "Prueba")

    private fun id(document: BimDocument, purpose: BimDerivationPurpose = BimDerivationPurpose.PRESENTATION) =
        BimDerivationId.of(document, BimDerivationKind.WALL_BANDS, BimDerivationScope.Document, purpose)

    private fun computed(
        id: BimDerivationId,
        value: String = "bandas",
        quality: Bim3DerivationQuality = Bim3DerivationQuality.VALID
    ) = BimDerivationResult(id, BimDerivationOutcome.Computed(value, quality))

    private fun failed(id: BimDerivationId) =
        BimDerivationResult<String>(id, BimDerivationOutcome.Failed(diagnostic))

    private fun initial(id: BimDerivationId): State = BimDerivationState.NotRequested(id.key, 0L)

    private fun pending(id: BimDerivationId): State = BimDerivationRules.request(initial(id), id)

    private fun current(
        id: BimDerivationId,
        quality: Bim3DerivationQuality = Bim3DerivationQuality.VALID
    ): State = BimDerivationRules.complete(pending(id), computed(id, quality = quality)).state

    private fun reason(state: State, expected: BimDerivationId): BimDerivationUnavailability =
        assertIs<BimDerivationUsability.Unavailable>(state.usability(expected)).reason

    @Test
    fun lifecycleWithoutResultIsNeverConsumable() {
        val id = id(v1)
        assertEquals(BimDerivationUnavailability.Lifecycle.NOT_REQUESTED, reason(initial(id), id))
        assertEquals(BimDerivationUnavailability.Lifecycle.PENDING, reason(pending(id), id))
        val failure = BimDerivationRules.complete(pending(id), failed(id)).state
        assertIs<BimDerivationState.Failed>(failure)
        assertEquals(BimDerivationUnavailability.Lifecycle.FAILED, reason(failure, id))
        val stale = BimDerivationRules.published(current(id), id(v2))
        assertIs<BimDerivationState.Stale>(stale)
        assertEquals(BimDerivationUnavailability.Lifecycle.STALE, reason(stale, id(v2)))
    }

    @Test
    fun qualityIsIndependentFromLifecycleAndDependsOnPurpose() {
        for (purpose in BimDerivationPurpose.entries) {
            val id = id(v1, purpose)
            for (quality in Bim3DerivationQuality.entries) {
                val state = current(id, quality)
                // Los tres casos son CURRENT: la calidad no altera el ciclo de vida.
                assertIs<BimDerivationState.Current<String>>(state)
                val usability = state.usability(id)
                when {
                    purpose == BimDerivationPurpose.QUANTITIES ->
                        assertEquals(BimDerivationUnavailability.Policy.PURPOSE_NOT_ENABLED, reason(state, id))
                    quality == Bim3DerivationQuality.VALID -> assertIs<BimDerivationUsability.Usable<String>>(usability)
                    quality == Bim3DerivationQuality.INVALID ->
                        assertEquals(BimDerivationUnavailability.Quality.INVALID, reason(state, id))
                    purpose == BimDerivationPurpose.PRESENTATION ->
                        assertIs<BimDerivationUsability.DiagnosticOnly<String>>(usability)
                    else -> assertEquals(BimDerivationUnavailability.Quality.DEGRADED, reason(state, id))
                }
            }
        }
    }

    @Test
    fun resultFromAnOldRevisionIsDiscardedEvenWithEqualInputs() {
        val old = id(v1)
        for (next in listOf(id(v2), id(renamed))) {
            val stale = BimDerivationRules.published(pending(old), next)
            assertIs<BimDerivationState.Stale>(stale)
            val late = BimDerivationRules.complete(stale, computed(old))
            assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, late.disposition)
            assertEquals(stale, late.state)

            val requested = BimDerivationRules.request(stale, next)
            val crossed = BimDerivationRules.complete(requested, computed(old))
            assertEquals(BimDerivationDisposition.DISCARDED_OBSOLETE, crossed.disposition)
            assertEquals(requested, crossed.state)
        }
    }

    @Test
    fun obsoleteRequestsAndPublicationsAreIgnored() {
        val old = id(v1)
        val latest = pending(id(v2))
        assertEquals(latest, BimDerivationRules.request(latest, old))
        assertEquals(latest, BimDerivationRules.published(latest, old))
    }

    @Test
    fun duplicatesAreIdempotentAndDivergentRepeatsConflict() {
        val id = id(v1)
        val state = current(id)

        assertEquals(state, BimDerivationRules.request(state, id))
        val duplicate = BimDerivationRules.complete(state, computed(id))
        assertEquals(BimDerivationDisposition.DUPLICATE, duplicate.disposition)
        assertEquals(state, duplicate.state)

        for (other in listOf(computed(id, quality = Bim3DerivationQuality.DEGRADED), failed(id))) {
            val conflict = BimDerivationRules.complete(state, other)
            assertEquals(BimDerivationDisposition.CONFLICT, conflict.disposition)
            assertEquals(state, conflict.state)
        }

        val failure = BimDerivationRules.complete(pending(id), failed(id)).state
        assertEquals(BimDerivationDisposition.DUPLICATE, BimDerivationRules.complete(failure, failed(id)).disposition)
        assertEquals(BimDerivationDisposition.CONFLICT, BimDerivationRules.complete(failure, computed(id)).disposition)
        val retry = BimDerivationRules.request(failure, id)
        assertEquals(BimDerivationDisposition.ACCEPTED, BimDerivationRules.complete(retry, computed(id)).disposition)
    }

    @Test
    fun unchangedInputsKeepTheValueAndItsOriginalProvenance() {
        val old = id(v1)
        val next = id(renamed)
        val kept = BimDerivationRules.published(current(old), next)
        assertIs<BimDerivationState.Current<String>>(kept)
        assertEquals(next, kept.id)
        assertEquals(old, kept.computedId)
        assertIs<BimDerivationUsability.Usable<String>>(kept.usability(next))
        assertEquals(BimDerivationUnavailability.Policy.IDENTITY_MISMATCH, reason(kept, old))
        assertEquals(BimDerivationDisposition.DUPLICATE, BimDerivationRules.complete(kept, computed(old)).disposition)
        assertEquals(kept, BimDerivationRules.request(kept, next))
    }

    @Test
    fun sameRevisionWithOtherContentIsNotTheSameDerivation() {
        // Situación de una copia de seguridad recuperada: misma revisión, otro contenido.
        val branch = F.apply(v1, BimCommand.PutWall(F.w1.copy(heightMm = 2_700.0))).document
        assertEquals(v2.revision, branch.revision)
        assertEquals(BimDerivationUnavailability.Policy.IDENTITY_MISMATCH, reason(current(id(v2)), id(branch)))
        assertEquals(
            BimDerivationDisposition.DISCARDED_OBSOLETE,
            BimDerivationRules.complete(pending(id(branch)), computed(id(v2))).disposition
        )
        assertIs<BimDerivationState.Stale>(BimDerivationRules.published(current(id(v2)), id(branch)))
    }

    @Test
    fun independentDerivationsDoNotAffectEachOther() {
        val presentation = id(v1)
        val spatial = id(v1, BimDerivationPurpose.SPATIAL_QUERY)
        val other = pending(spatial)

        val crossed = BimDerivationRules.complete(other, computed(presentation))
        assertEquals(BimDerivationDisposition.DISCARDED_OTHER_SLOT, crossed.disposition)
        assertEquals(other, crossed.state)

        assertEquals(
            BimDerivationDisposition.DISCARDED_NOT_REQUESTED,
            BimDerivationRules.complete(initial(presentation), computed(presentation)).disposition
        )
        assertIs<BimDerivationUsability.Usable<String>>(current(presentation).usability(presentation))
        assertEquals(BimDerivationUnavailability.Lifecycle.PENDING, reason(other, spatial))
    }
}
