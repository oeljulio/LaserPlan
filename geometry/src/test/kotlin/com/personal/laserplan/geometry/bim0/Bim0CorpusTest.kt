package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Structural and independent-oracle checks for the BIM-0 test corpus.
 *
 * These tests validate fixture integrity and exact decimal expectations only.
 * They deliberately do not call or certify production geometry behaviour.
 */
class Bim0CorpusTest {

    /** Validates stable identifiers, schema versions and required fixture metadata. */
    @Test
    fun fixtureIdsAreStableUniqueAndVersioned() {
        val fixtures = Bim0Corpus.fixtures

        assertTrue(fixtures.isNotEmpty())
        assertEquals(fixtures.size, fixtures.map { it.id }.toSet().size)

        fixtures.forEach { fixture ->
            assertTrue(FIXTURE_ID.matches(fixture.id), fixture.id)
            assertEquals(Bim0Corpus.SCHEMA_VERSION, fixture.schemaVersion, fixture.id)
            assertTrue(fixture.operation.isNotBlank(), fixture.id)
            assertTrue(fixture.rationale.isNotBlank(), fixture.id)
        }
    }

    /** Recomputes axis-aligned spans with exact decimal arithmetic as an independent oracle. */
    @Test
    fun everyDeclaredAnalyticalSpanMatchesItsFixtureCoordinates() {
        Bim0Corpus.fixtures.forEach { fixture ->
            if (fixture.points.isEmpty()) {
                assertTrue(
                    fixture.expectedSpanXmm == null &&
                        fixture.expectedSpanYmm == null &&
                        fixture.expectedSpanZmm == null,
                    "Unexpected span oracle without points in ${fixture.id}"
                )
                return@forEach
            }

            fixture.expectedSpanXmm?.let {
                assertDecimalEquals(it, span(fixture.points.map { point -> point.xMm }), fixture.id)
            }
            fixture.expectedSpanYmm?.let {
                assertDecimalEquals(it, span(fixture.points.map { point -> point.yMm }), fixture.id)
            }
            fixture.expectedSpanZmm?.let {
                assertDecimalEquals(it, span(fixture.points.map { point -> point.zMm }), fixture.id)
            }
        }
    }

    /** Checks all declared point-order variants against the same analytical bounds. */
    @Test
    fun pointOrderPermutationsPreserveAnalyticalBounds() {
        val fixture = fixture("NUM-06")
        val expected = axisSpans(fixture.points)
        assertTrue(fixture.pointOrderVariants.isNotEmpty())

        fixture.pointOrderVariants.forEach { order ->
            assertEquals(fixture.points.indices.toSet(), order.toSet())
            assertEquals(fixture.points.size, order.size)
            assertEquals(expected, axisSpans(order.map { fixture.points[it] }))
        }
    }

    /** Recomputes scale variants with exact decimal arithmetic, independently of production geometry. */
    @Test
    fun scaleSweepPreservesAnalyticalSpanRatios() {
        val fixture = fixture("NUM-04")
        val originalSpans = axisSpans(fixture.points)
        assertEquals(listOf("0.1", "1", "1000"), fixture.scaleFactors)

        fixture.scaleFactors.forEach { factorText ->
            val factor = decimal(factorText)
            assertTrue(factor > BigDecimal.ZERO)
            val scaled = fixture.points.map { point ->
                FixturePoint3Mm(
                    xMm = decimal(point.xMm).multiply(factor).toPlainString(),
                    yMm = decimal(point.yMm).multiply(factor).toPlainString(),
                    zMm = decimal(point.zMm).multiply(factor).toPlainString()
                )
            }
            assertEquals(originalSpans.map { it.multiply(factor) }, axisSpans(scaled))
        }
    }

    /** Keeps near-threshold values unresolved until an operation/category contract exists. */
    @Test
    fun minimumFeatureThresholdSweepDoesNotAssumeUniversalSupport() {
        val fixture = fixture("NUM-05")
        assertEquals(listOf("0.999999", "1", "1.000001"), fixture.scalarInputs)
        assertEquals(
            ExpectedDisposition.REQUIRES_CATEGORY_CONTRACT,
            fixture.expectedDisposition
        )
    }

    /** Ensures finite fixture coordinates retain their exact decimal declarations. */
    @Test
    fun finiteCoordinateDeclarationsAreExactDecimals() {
        Bim0Corpus.fixtures.flatMap { it.points }.forEach { point ->
            listOf(point.xMm, point.yMm, point.zMm).forEach { value ->
                BigDecimal(value)
            }
        }
    }

    /** Keeps non-finite numeric inputs explicit and separate from finite coordinates. */
    @Test
    fun nonFiniteInputsAreExplicitCorpusTokensNotCoordinates() {
        val fixture = fixture("NUM-01")

        assertEquals(listOf("NaN", "+Infinity", "-Infinity"), fixture.scalarInputs)
        assertTrue(fixture.points.isEmpty())
        assertEquals(ExpectedDisposition.REJECT, fixture.expectedDisposition)
    }

    /** Guards the approved inclusive project and coordinate boundaries in the fixture data. */
    @Test
    fun approvedDomainBoundariesAreDeclaredExactly() {
        assertEquals("2000000", fixture("DOM-01").expectedSpanXmm)
        assertEquals("2000000", fixture("DOM-01").expectedSpanYmm)
        assertEquals("-2000000", fixture("DOM-02A").points.single().xMm)
        assertEquals("2000000", fixture("DOM-02B").points.single().xMm)
        assertEquals("0", fixture("DOM-02A").expectedSpanXmm)
        assertEquals("0", fixture("DOM-02B").expectedSpanXmm)
        assertEquals("-100000", fixture("DOM-03").points.first().zMm)
        assertEquals("500000", fixture("DOM-03").points.last().zMm)
        assertEquals("600000", fixture("DOM-04").expectedSpanZmm)
    }

    /** Checks rejection fixtures just outside each independently approved domain boundary. */
    @Test
    fun immediatelyOutOfDomainFixturesDeclareRejectionWithoutClipping() {
        val rejectedIds = listOf("DOM-11", "DOM-14", "DOM-15", "DOM-16A", "DOM-16B")
        rejectedIds.forEach { id ->
            val fixture = fixture(id)
            assertEquals(ExpectedDisposition.REJECT, fixture.expectedDisposition, id)
        }
        assertEquals("-2000000.1", fixture("DOM-14").points.single().xMm)
        assertEquals("2000000.1", fixture("DOM-15").expectedSpanXmm)
        assertEquals("-100000.1", fixture("DOM-16A").points.single().zMm)
        assertEquals("500000.1", fixture("DOM-16B").points.single().zMm)
    }

    /** Separates local coordinate validity from project extent on both horizontal axes. */
    @Test
    fun horizontalCoordinateAndExtentBoundariesAreIndependent() {
        val translatedBoundary = fixture("DOM-20")
        assertEquals(ExpectedDisposition.ACCEPT, translatedBoundary.expectedDisposition)
        assertEquals("2000000", translatedBoundary.expectedSpanXmm)
        assertEquals("2000000", translatedBoundary.expectedSpanYmm)

        val individuallyInside = fixture("DOM-17")
        assertEquals(ExpectedDisposition.REJECT, individuallyInside.expectedDisposition)
        assertEquals("3999999.8", individuallyInside.expectedSpanXmm)
        individuallyInside.points.forEach { point ->
            assertTrue(decimal(point.xMm).abs() <= decimal("2000000"))
        }

        listOf("DOM-18", "DOM-19").forEach { id ->
            assertEquals(ExpectedDisposition.REJECT, fixture(id).expectedDisposition, id)
        }
        assertEquals("-2000000.1", fixture("DOM-18").points.single().yMm)
        assertEquals("2000000.1", fixture("DOM-19").expectedSpanYmm)
    }

    /**
     * Applies the approved coordinate and project-extent envelope to every DOMAIN fixture.
     * This is an independent corpus oracle; it does not invoke production geometry.
     */
    @Test
    fun everyDomainFixtureWithPointsRespectsTheDeclaredEnvelopeOrRequiresRejection() {
        val domainFixtures = Bim0Corpus.fixtures.filter {
            it.family == FixtureFamily.DOMAIN && it.points.isNotEmpty()
        }
        assertTrue(domainFixtures.isNotEmpty())

        domainFixtures.forEach { fixture ->
            val violations = domainEnvelopeViolations(fixture.points)
            if (violations.isNotEmpty()) {
                assertEquals(
                    ExpectedDisposition.REJECT,
                    fixture.expectedDisposition,
                    "${fixture.id}: ${violations.joinToString("; ")}"
                )
            }
        }
    }

    /** Reports exact-decimal violations of local coordinates and total project extents. */
    private fun domainEnvelopeViolations(points: List<FixturePoint3Mm>): List<String> {
        val violations = mutableListOf<String>()
        val minLocal = decimal(MIN_LOCAL_COORDINATE_MM)
        val maxLocal = decimal(MAX_LOCAL_COORDINATE_MM)
        val minZ = decimal(MIN_ELEVATION_MM)
        val maxZ = decimal(MAX_ELEVATION_MM)
        val maxHorizontalSpan = decimal(MAX_HORIZONTAL_EXTENT_MM)
        val maxVerticalSpan = decimal(MAX_VERTICAL_EXTENT_MM)

        points.forEachIndexed { index, point ->
            val x = decimal(point.xMm)
            val y = decimal(point.yMm)
            val z = decimal(point.zMm)
            if (x < minLocal || x > maxLocal) violations += "point[$index].x outside local envelope"
            if (y < minLocal || y > maxLocal) violations += "point[$index].y outside local envelope"
            if (z < minZ || z > maxZ) violations += "point[$index].z outside elevation envelope"
        }

        val spans = axisSpans(points)
        if (spans[0] > maxHorizontalSpan) violations += "project X extent exceeds limit"
        if (spans[1] > maxHorizontalSpan) violations += "project Y extent exceeds limit"
        if (spans[2] > maxVerticalSpan) violations += "project Z extent exceeds limit"
        return violations
    }

    /** Prevents a 1 mm target from being treated as universally supported without evidence. */
    @Test
    fun oneMillimetreFeatureCasesDeclareTheirSupportDependency() {
        listOf("DOM-05", "DOM-07", "DOM-12").forEach { id ->
            val fixture = fixture(id)
            assertEquals("1", fixture.minimumFeatureMm, id)
            assertEquals(ExpectedDisposition.REQUIRES_OPERATION_SUPPORT, fixture.expectedDisposition, id)
        }
    }

    /** Distinguishes known source resolution from deliberately unknown resolution. */
    @Test
    fun sourceResolutionIsNotInventedWhenUnknown() {
        val known = fixture("DOM-09")
        val unknown = fixture("DOM-10")

        assertEquals("0.1", known.sourceResolutionMm)
        assertEquals(null, unknown.sourceResolutionMm)
        assertTrue(unknown.rationale.contains("without inventing"))
    }

    /** Verifies translation invariance using exact decimal fixture coordinates. */
    @Test
    fun translationMetamorphicFixturePreservesExactAxisSpans() {
        val fixture = fixture("META-01")
        val translation = assertNotNull(fixture.translationMm)
        val originalSpans = axisSpans(fixture.points)
        val translated = fixture.points.map { point ->
            FixturePoint3Mm(
                xMm = decimal(point.xMm).add(decimal(translation.xMm)).toPlainString(),
                yMm = decimal(point.yMm).add(decimal(translation.yMm)).toPlainString(),
                zMm = decimal(point.zMm).add(decimal(translation.zMm)).toPlainString()
            )
        }

        assertEquals(originalSpans, axisSpans(translated))
        assertEquals(listOf("1000000", "-1000000", "100000"), listOf(
            translation.xMm, translation.yMm, translation.zMm
        ))
    }

    /**
     * Checks that metamorphic transformations preserve both analytical spans and the approved domain.
     * Translation invariance alone is insufficient if the transformed coordinates leave the project envelope.
     */
    @Test
    fun translatedMetamorphicFixturesRemainInsideTheDeclaredEnvelope() {
        val translatedFixtures = Bim0Corpus.fixtures.filter {
            it.family == FixtureFamily.METAMORPHIC &&
                it.points.isNotEmpty() &&
                it.translationMm != null
        }
        assertTrue(translatedFixtures.isNotEmpty())

        translatedFixtures.forEach { fixture ->
            val translation = assertNotNull(fixture.translationMm, fixture.id)
            val translated = fixture.points.map { point ->
                FixturePoint3Mm(
                    xMm = decimal(point.xMm).add(decimal(translation.xMm)).toPlainString(),
                    yMm = decimal(point.yMm).add(decimal(translation.yMm)).toPlainString(),
                    zMm = decimal(point.zMm).add(decimal(translation.zMm)).toPlainString()
                )
            }

            assertEquals(
                ExpectedDisposition.ACCEPT,
                fixture.expectedDisposition,
                fixture.id
            )
            assertTrue(
                domainEnvelopeViolations(translated).isEmpty(),
                "${fixture.id}: translated points leave the approved envelope"
            )
            assertEquals(axisSpans(fixture.points), axisSpans(translated), fixture.id)
        }
    }

    /** Ensures every fixture declares an expected classification and rationale. */
    @Test
    fun everyFixtureHasAnExplicitDisposition() {
        Bim0Corpus.fixtures.forEach { fixture ->
            assertNotNull(fixture.expectedDisposition, fixture.id)
            assertFalse(fixture.rationale.isBlank(), fixture.id)
        }
    }

    /**
     * Verifies the complete pending coverage inventory without treating it as executable geometry.
     * Each entry must state its family, scenario, required invariant and unresolved contract.
     */
    @Test
    fun pendingCoverageInventoryIsCompleteUniqueAndExplicit() {
        val cases = Bim0Corpus.pendingCoverage
        val expectedIds = (
            (1..8).map { "JOIN-%02d".format(it) } +
                (1..5).map { "SRC-%02d".format(it) } +
                (1..4).map { "OPN-%02d".format(it) } +
                (1..6).map { "VAL-%02d".format(it) } +
                (2..6).map { "META-%02d".format(it) }
            ).toSet()

        assertEquals(expectedIds, cases.map { it.id }.toSet())
        assertEquals(cases.size, cases.map { it.id }.toSet().size)
        assertEquals(28, cases.size)

        cases.forEach { case ->
            assertTrue(case.scenario.isNotBlank(), case.id)
            assertTrue(case.requiredInvariant.isNotBlank(), case.id)
            assertTrue(case.blockingContract.isNotBlank(), case.id)
        }
    }

    /**
     * Guards the distinction between approved requirements and unresolved implementation contracts.
     * This test checks metadata only; it deliberately does not assert geometry outcomes.
     */
    @Test
    fun pendingCoverageReadinessDoesNotPromoteUnapprovedContracts() {
        val cases = Bim0Corpus.pendingCoverage.associateBy { it.id }

        assertEquals(PendingCoverageFamily.JOIN, cases.getValue("JOIN-01").family)
        assertEquals(PendingCoverageFamily.SOURCE, cases.getValue("SRC-01").family)
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            cases.getValue("SRC-01").readiness
        )
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            cases.getValue("SRC-04").readiness
        )
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            cases.getValue("SRC-05").readiness
        )
        assertEquals(
            CoverageReadiness.PENDING_CONTRACT,
            cases.getValue("OPN-01").readiness
        )
        assertEquals(
            CoverageReadiness.PENDING_CONTRACT,
            cases.getValue("OPN-02").readiness
        )
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            cases.getValue("OPN-03").readiness
        )
        assertEquals(
            CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
            cases.getValue("OPN-04").readiness
        )
        assertEquals(
            CoverageReadiness.PENDING_CONTRACT,
            cases.getValue("VAL-06").readiness
        )
        assertEquals(
            CoverageReadiness.SPECIFICATION_ONLY,
            cases.getValue("META-02").readiness
        )
        assertEquals(
            CoverageReadiness.SPECIFICATION_ONLY,
            cases.getValue("META-06").readiness
        )

        assertTrue(
            cases.values.filter { it.family == PendingCoverageFamily.JOIN }
                .all { it.readiness == CoverageReadiness.PENDING_CONTRACT }
        )
        assertTrue(
            cases.values.filter { it.family == PendingCoverageFamily.VALIDATION }
                .all { it.readiness == CoverageReadiness.PENDING_CONTRACT }
        )
        assertTrue(
            cases.values.filter { it.family == PendingCoverageFamily.METAMORPHIC }
                .all { it.readiness == CoverageReadiness.SPECIFICATION_ONLY }
        )
    }

    /** Returns the unique fixture identified by its stable corpus ID. */
    private fun fixture(id: String): Bim0Fixture =
        Bim0Corpus.fixtures.single { it.id == id }

    /** Computes an exact one-dimensional extent from decimal coordinate strings. */
    private fun span(values: List<String>): BigDecimal {
        val decimals = values.map(::decimal)
        return decimals.maxOrNull()!!.subtract(decimals.minOrNull()!!)
    }

    /** Computes exact X/Y/Z extents for an independent fixture oracle. */
    private fun axisSpans(points: List<FixturePoint3Mm>): List<BigDecimal> =
        listOf(
            span(points.map { it.xMm }),
            span(points.map { it.yMm }),
            span(points.map { it.zMm })
        )

    /** Parses a fixture decimal without binary floating-point conversion. */
    private fun decimal(value: String): BigDecimal = BigDecimal(value)

    /** Compares decimal values numerically, ignoring irrelevant scale differences. */
    private fun assertDecimalEquals(expected: String, actual: BigDecimal, fixtureId: String) {
        assertEquals(0, decimal(expected).compareTo(actual), fixtureId)
    }

    private companion object {
        const val MIN_LOCAL_COORDINATE_MM = "-2000000"
        const val MAX_LOCAL_COORDINATE_MM = "2000000"
        const val MIN_ELEVATION_MM = "-100000"
        const val MAX_ELEVATION_MM = "500000"
        const val MAX_HORIZONTAL_EXTENT_MM = "2000000"
        const val MAX_VERTICAL_EXTENT_MM = "600000"

        val FIXTURE_ID = Regex("(NUM|META)-[0-9]{2}|DOM-[0-9]{2}[A-Z]?")
    }
}
