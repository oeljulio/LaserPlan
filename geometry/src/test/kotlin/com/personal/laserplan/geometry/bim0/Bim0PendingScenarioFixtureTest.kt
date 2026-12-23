package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Checks input integrity and traceability of pending BIM-0 scenario fixtures.
 *
 * These assertions do not validate geometry results or acceptance semantics.
 * A fixture remains blocked until its corresponding contract is approved.
 */
class Bim0PendingScenarioFixtureTest {

    @Test
    fun everyNonSourcePendingCaseHasAnInputFixtureWithMatchingReadiness() {
        val expected = Bim0Corpus.pendingCoverage.filter {
            it.family != PendingCoverageFamily.SOURCE
        }
        assertEquals(23, expected.size)
        assertEquals(expected.map { it.id }.toSet(), Bim0PendingScenarioFixtures.all.map { it.id }.toSet())

        Bim0PendingScenarioFixtures.all.forEach { fixture ->
            val inventory = expected.single { it.id == fixture.id }
            assertEquals(inventory.family, fixture.family, fixture.id)
            assertEquals(inventory.readiness, fixture.readiness, fixture.id)
            assertTrue(fixture.unresolvedQuestion.isNotBlank(), fixture.id)
            assertTrue(fixture.variants.isNotEmpty() || fixture.solidInput != null || fixture.transformations.isNotEmpty(), fixture.id)
        }
    }

    @Test
    fun wallInputsHaveExplicitTopologyAndFinitePositiveDimensions() {
        Bim0PendingScenarioFixtures.all.flatMap { it.variants }.forEach { variant ->
            assertTrue(variant.name.isNotBlank())
            assertEquals(variant.walls.size, variant.walls.map { it.wallId }.toSet().size, variant.name)
            variant.walls.forEach { wall ->
                assertTrue(wall.wallId.isNotBlank())
                assertTrue(wall.startVertexId.isNotBlank())
                assertTrue(wall.endVertexId.isNotBlank())
                assertTrue(wall.startVertexId != wall.endVertexId, wall.wallId)
                assertTrue(wall.start != wall.end, wall.wallId)
                assertPositive(wall.thicknessMm, wall.wallId)
                assertPositive(wall.heightMm, wall.wallId)
                listOf(
                    wall.start.xMm, wall.start.yMm, wall.end.xMm, wall.end.yMm,
                    wall.levelElevationMm, wall.baseOffsetMm, wall.heightMm, wall.declaredZTopMm
                ).forEach { assertFiniteDecimal(it, wall.wallId) }
            }
        }
    }

    @Test
    fun openingsReferenceHostsAndRemainInsideTheirDeclaredAxisLength() {
        Bim0PendingScenarioFixtures.all.forEach { fixture ->
            val walls = fixture.variants.flatMap { it.walls }.associateBy { it.wallId }
            fixture.openings.forEach { opening ->
                val host = walls[opening.hostWallId]
                assertTrue(host != null, "${fixture.id}: missing host ${opening.hostWallId}")
                assertPositive(opening.widthMm, opening.openingId)
                assertPositive(opening.heightMm, opening.openingId)
                assertTrue(BigDecimal(opening.alongHostMm) >= BigDecimal.ZERO, opening.openingId)
                assertTrue(
                    BigDecimal(opening.alongHostMm).add(BigDecimal(opening.widthMm)) <= axisLength(host!!),
                    opening.openingId
                )
                if (opening.sillState == "DEFINED") {
                    assertTrue(opening.sillHeightMm != null, opening.openingId)
                } else {
                    assertEquals("UNSET", opening.sillState, opening.openingId)
                    assertEquals(null, opening.sillHeightMm, opening.openingId)
                }
            }
        }
    }

    @Test
    fun approvedAndUnapprovedCasesRemainExplicitlySeparated() {
        val fixtures = Bim0PendingScenarioFixtures.all.associateBy { it.id }
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            fixtures.getValue("OPN-03").readiness
        )
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            fixtures.getValue("OPN-04").readiness
        )
        assertTrue(fixtures.filterKeys { it.startsWith("JOIN-") || it.startsWith("VAL-") || it.startsWith("META-") || it in setOf("OPN-01", "OPN-02") }
            .values.all { it.readiness != CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION })
    }

    private fun axisLength(wall: WallInput): BigDecimal {
        val dx = BigDecimal(wall.end.xMm).subtract(BigDecimal(wall.start.xMm))
        val dy = BigDecimal(wall.end.yMm).subtract(BigDecimal(wall.start.yMm))
        // All declared wall axes in this input corpus are horizontal or vertical.
        return dx.abs().add(dy.abs())
    }

    private fun assertPositive(value: String, context: String) {
        assertTrue(BigDecimal(value) > BigDecimal.ZERO, context)
    }

    private fun assertFiniteDecimal(value: String, context: String) {
        BigDecimal(value)
        assertTrue(value.isNotBlank(), context)
    }
}
