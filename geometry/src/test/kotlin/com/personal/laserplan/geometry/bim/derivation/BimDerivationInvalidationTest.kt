package com.personal.laserplan.geometry.bim.derivation

import com.personal.laserplan.geometry.bim.Bim3WallKernel
import com.personal.laserplan.geometry.bim.Bim3WallKernelResult
import com.personal.laserplan.geometry.bim.BimCommand
import com.personal.laserplan.geometry.bim.BimCommandProcessor
import com.personal.laserplan.geometry.bim.BimDocument
import com.personal.laserplan.geometry.bim.BimDocumentationId
import com.personal.laserplan.geometry.bim.BimDocumentationItem
import com.personal.laserplan.geometry.bim.BimDraftingId
import com.personal.laserplan.geometry.bim.BimDraftingLine
import com.personal.laserplan.geometry.bim.BimLevel
import com.personal.laserplan.geometry.bim.BimNode
import com.personal.laserplan.geometry.bim.BimNodeId
import com.personal.laserplan.geometry.bim.BimNumericOrigin
import com.personal.laserplan.geometry.bim.BimNumericParameterIds
import com.personal.laserplan.geometry.bim.BimOpeningType
import com.personal.laserplan.geometry.bim.BimParameterProvenance
import com.personal.laserplan.geometry.bim.BimPlanProjector
import com.personal.laserplan.geometry.bim.BimPoint2
import com.personal.laserplan.geometry.bim.BimProjectionOutcome
import com.personal.laserplan.geometry.bim.BimSpace
import com.personal.laserplan.geometry.bim.BimSpaceId
import com.personal.laserplan.geometry.bim.BimSpaceVerticalExtent
import com.personal.laserplan.geometry.bim.derivation.BimDerivationFixtures as F
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotEquals

class BimDerivationInvalidationTest {
    private val planScope = BimDerivationScope.Level(F.ground)

    private val space = BimSpace(
        BimSpaceId("s1"), "Sala", F.ground, listOf(F.a.id, F.b.id, F.c.id),
        listOf(F.w1.id, F.w2.id, F.w4.id), BimSpaceVerticalExtent.Unconnected(2_500.0)
    )
    private val note = BimDocumentationItem(
        BimDocumentationId("t1"), F.ground, BimPoint2(100.0, 100.0), "Nota", 100.0
    )
    private val line = BimDraftingLine(
        BimDraftingId("g1"), F.ground, BimPoint2(0.0, 500.0), BimPoint2(500.0, 500.0)
    )

    /** Salida del kernel sin los campos de revisión. */
    private fun bands(result: Bim3WallKernelResult): Any = listOf(
        result.documentId, result.quality, result.groupQualities, result.diagnostics,
        result.partitionedMeasureMm3,
        result.bands.map { band ->
            band.interval to band.cells.map {
                listOf(it.outerRing, it.innerRings, it.contributingWallIds, it.areaMm2)
            }
        }
    )

    private fun planOutput(document: BimDocument): Any {
        val outcome = BimPlanProjector.project(document, F.ground)
        return (outcome as BimProjectionOutcome.Success).projection.copy(sourceRevision = 0L)
    }

    /**
     * Comprueba la tabla esperada, la equivalencia entre invalidación tipada y
     * cambio de fingerprint, y que lo no invalidado produce la misma salida.
     */
    private fun check(before: BimDocument, command: BimCommand, walls: Boolean, plan: Boolean): BimDocument {
        val result = BimCommandProcessor.execute(before, command)
        val after = result.document
        val cases = listOf(
            Triple(BimDerivationKind.WALL_BANDS, BimDerivationScope.Document as BimDerivationScope, walls),
            Triple(BimDerivationKind.WALL_SOLIDS, BimDerivationScope.Document as BimDerivationScope, walls),
            Triple(BimDerivationKind.PLAN_PROJECTION, planScope as BimDerivationScope, plan)
        )
        for ((kind, scope, expected) in cases) {
            val impact = BimDerivationInvalidation.impact(result.changeSet, before, after, kind, scope)
            assertEquals(expected, impact.invalidates, "$kind ante $command")
            val old = BimDerivationId.of(before, kind, scope, BimDerivationPurpose.PRESENTATION)
            val new = BimDerivationId.of(after, kind, scope, BimDerivationPurpose.PRESENTATION)
            assertEquals(!expected, old.hasSameInputs(new), "fingerprint de $kind ante $command")
        }
        if (!walls) assertEquals(bands(Bim3WallKernel.derive(before)), bands(Bim3WallKernel.derive(after)))
        if (!plan) assertEquals(planOutput(before), planOutput(after))
        return after
    }

    @Test
    fun nonGeometricAndUnreadChangesInvalidateNothing() {
        var document = F.document()
        val level = document.level(F.ground)!!
        document = check(document, BimCommand.PutLevel(level.copy(name = "Planta baja")), walls = false, plan = false)
        document = check(
            document,
            BimCommand.PutNode(BimNode(BimNodeId("free"), F.ground, BimPoint2(9_000.0, 9_000.0))),
            walls = false, plan = false
        )
        document = check(
            document,
            BimCommand.PutLevel(BimLevel(F.upper, "Renombrado", 3_000.0, 2_600.0)),
            walls = false, plan = false
        )
        check(
            document,
            BimCommand.PutParameterProvenance(
                BimParameterProvenance("w1", BimNumericParameterIds.WALL_THICKNESS, BimNumericOrigin.MANUAL, "150")
            ),
            walls = false, plan = false
        )
    }

    @Test
    fun eachDerivationIsInvalidatedOnlyByWhatItReads() {
        var document = F.document()
        document = check(document, BimCommand.PutWall(F.w1.copy(heightMm = 2_900.0)), walls = true, plan = false)
        document = check(document, BimCommand.PutWall(F.w1.copy(thicknessMm = 200.0)), walls = true, plan = true)
        document = check(
            document, BimCommand.PutOpening(F.door.copy(heightMm = 2_000.0)), walls = true, plan = false
        )
        document = check(
            document,
            BimCommand.PutOpening(F.door.copy(heightMm = 2_000.0, type = BimOpeningType.PASSAGE)),
            walls = false, plan = true
        )
        document = check(document, BimCommand.PutNode(F.b.copy(position = BimPoint2(4_100.0, 0.0))), true, true)
        document = check(document, BimCommand.PutSpace(space), walls = false, plan = true)
        document = check(document, BimCommand.PutSpace(space.copy(name = "Cocina")), walls = false, plan = false)
        document = check(document, BimCommand.PutDocumentation(note), walls = false, plan = true)
        document = check(document, BimCommand.PutDrafting(line), walls = false, plan = true)
        check(document, BimCommand.RemoveDrafting(line.id), walls = false, plan = true)
    }

    @Test
    fun otherLevelsDoNotInvalidateAPlanProjection() {
        var document = F.document()
        document = check(document, BimCommand.PutWall(F.w3.copy(thicknessMm = 300.0)), walls = true, plan = false)
        document = check(document, BimCommand.PutNode(F.e.copy(position = BimPoint2(2_500.0, 0.0))), true, false)
        val upper = document.level(F.upper)!!
        check(document, BimCommand.PutLevel(upper.copy(elevationMm = 3_500.0)), walls = true, plan = false)
    }

    @Test
    fun batchReportsItsCausesAndRestoringAValueInvalidatesNothing() {
        val before = F.document()
        val changed = F.apply(
            before, BimCommand.PutNode(F.a.copy(position = BimPoint2(-100.0, 0.0))),
            BimCommand.PutWall(F.w3.copy(heightMm = 2_600.0))
        )
        val impact = BimDerivationInvalidation.impact(
            changed.changeSet, before, changed.document, BimDerivationKind.WALL_BANDS, BimDerivationScope.Document
        )
        assertEquals(listOf(BimElementRef.of(F.a.id), BimElementRef.of(F.w3.id)), impact.changedInputs)

        check(
            before,
            BimCommand.Batch(listOf(
                BimCommand.PutWall(F.w1.copy(heightMm = 3_000.0)), BimCommand.PutWall(F.w1)
            )),
            walls = false, plan = false
        )
    }

    @Test
    fun undoRestoresTheFingerprintUnderANewRevision() {
        val before = F.document()
        val edit = F.apply(before, BimCommand.PutWall(F.w1.copy(thicknessMm = 200.0)))
        val undone = BimCommandProcessor.undo(edit.document, edit.changeSet).document
        fun id(document: BimDocument) = BimDerivationId.of(
            document, BimDerivationKind.WALL_BANDS, BimDerivationScope.Document, BimDerivationPurpose.PRESENTATION
        )
        assertNotEquals(id(before).sourceRevision, id(undone).sourceRevision)
        assertEquals(id(before).fingerprint, id(undone).fingerprint)
    }

    @Test
    fun rejectsSnapshotsThatDoNotMatchTheChangeSet() {
        val before = F.document()
        val result = F.apply(before, BimCommand.PutDocumentation(note))
        assertFailsWith<IllegalArgumentException> {
            BimDerivationInvalidation.impact(
                result.changeSet, result.document, before, BimDerivationKind.PLAN_PROJECTION, planScope
            )
        }
    }
}
