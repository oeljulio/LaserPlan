package com.personal.laserplan.geometry.bim0

import java.math.BigDecimal
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Independent, test-only oracles for requirements already approved in G0.3 and D4.
 *
 * These tests validate exact fixture semantics, not production provenance storage,
 * opening partitioning, or generated geometry. Production representation remains
 * pending; this file must not be interpreted as acceptance evidence for the kernel.
 */
class Bim0ApprovedRequirementOracleTest {

    @Test
    fun sourceContributionFixturesPreserveExactContributorSetsPerRegion() {
        val fixtures = sourceFixtures()
        assertEquals(5, fixtures.size)
        assertEquals(setOf("SRC-01", "SRC-02", "SRC-03", "SRC-04", "SRC-05"), fixtures.map { it.id }.toSet())

        val single = fixtures.single { it.id == "SRC-01" }
        assertEquals(setOf("W-01"), single.regions.single().contributors)
        assertDecimalEquals("10", single.regions.single().areaMm2)

        val multiple = fixtures.single { it.id == "SRC-02" }
        assertEquals(setOf("W-01", "W-02"), multiple.regions.single().contributors)
        assertDecimalEquals("12", multiple.regions.single().areaMm2)

        val distinct = fixtures.single { it.id == "SRC-03" }
        assertEquals(2, distinct.regions.size)
        assertEquals(setOf("W-01"), distinct.regions.single { it.regionId == "R-01" }.contributors)
        assertEquals(setOf("W-02"), distinct.regions.single { it.regionId == "R-02" }.contributors)

        val shared = fixtures.single { it.id == "SRC-04" }
        assertEquals(1, shared.regions.size, "shared physical region must be represented once")
        assertEquals(setOf("W-01", "W-02"), shared.regions.single().contributors)

        val ambiguous = fixtures.single { it.id == "SRC-05" }
        assertNull(ambiguous.regions.single().contributors, "ambiguous provenance must not invent an owner")
        assertEquals("PROVENANCE_AMBIGUOUS", ambiguous.diagnostic)
    }

    @Test
    fun sourceFixtureAreasArePositiveAndRegionIdentitiesAreUniqueWithinEachResult() {
        sourceFixtures().forEach { fixture ->
            assertEquals(
                fixture.regions.size,
                fixture.regions.map { it.regionId }.toSet().size,
                fixture.id
            )
            fixture.regions.forEach { region ->
                assertTrue(BigDecimal(region.areaMm2) > BigDecimal.ZERO, "${fixture.id}/${region.regionId}")
                region.contributors?.forEach { contributor ->
                    assertTrue(contributor.isNotBlank(), fixture.id)
                }
            }
        }
    }

    @Test
    fun doorAndPassageZeroSillRemainAnchoredToActualHostBase() {
        val fixtures = listOf(
            OpeningAnchorFixture("OPN-03-DOOR", "3000", "150", DefinedSill("0")),
            OpeningAnchorFixture("OPN-03-PASSAGE", "3000", "150", DefinedSill("0"))
        )

        fixtures.forEach { fixture ->
            val actualHostBase = BigDecimal(fixture.levelElevationMm)
                .add(BigDecimal(fixture.baseOffsetMm))
            val openingBase = actualHostBase.add(BigDecimal(requireNotNull(fixture.sill.definedValueOrNull())))
            assertEquals(BigDecimal("3150"), actualHostBase)
            assertEquals(actualHostBase, openingBase, fixture.id)
        }
    }

    @Test
    fun legacyWindowWithUnsetSillDoesNotReceiveInventedVerticalPosition() {
        val fixture = OpeningAnchorFixture("OPN-04", "3000", "150", UnsetSill)
        val actualHostBase = BigDecimal(fixture.levelElevationMm)
            .add(BigDecimal(fixture.baseOffsetMm))

        assertEquals(BigDecimal("3150"), actualHostBase)
        assertTrue(fixture.sill === UnsetSill)
        assertNull(fixture.sill.definedValueOrNull())
        assertNull(fixture.derivedOpeningBaseMm())
        assertEquals("UNSET", fixture.sill.state)
    }

    private fun sourceFixtures() = listOf(
        SourceFixture("SRC-01", listOf(SourceRegion("R-01", "10", setOf("W-01")))),
        SourceFixture("SRC-02", listOf(SourceRegion("R-01", "12", setOf("W-01", "W-02")))),
        SourceFixture(
            "SRC-03",
            listOf(
                SourceRegion("R-01", "4", setOf("W-01")),
                SourceRegion("R-02", "6", setOf("W-02"))
            )
        ),
        SourceFixture("SRC-04", listOf(SourceRegion("R-SHARED", "8", setOf("W-01", "W-02")))),
        SourceFixture(
            "SRC-05",
            listOf(SourceRegion("R-AMBIGUOUS", "3", null)),
            diagnostic = "PROVENANCE_AMBIGUOUS"
        )
    )

    private fun assertDecimalEquals(expected: String, actual: String) {
        assertEquals(0, BigDecimal(expected).compareTo(BigDecimal(actual)))
    }

    private data class SourceFixture(
        val id: String,
        val regions: List<SourceRegion>,
        val diagnostic: String? = null
    )

    private data class SourceRegion(
        val regionId: String,
        val areaMm2: String,
        val contributors: Set<String>?
    )

    private data class OpeningAnchorFixture(
        val id: String,
        val levelElevationMm: String,
        val baseOffsetMm: String,
        val sill: SillValue
    ) {
        fun derivedOpeningBaseMm(): BigDecimal? =
            sill.definedValueOrNull()?.let {
                BigDecimal(levelElevationMm).add(BigDecimal(baseOffsetMm)).add(BigDecimal(it))
            }
    }

    private sealed interface SillValue {
        val state: String
        fun definedValueOrNull(): String?
    }

    private data class DefinedSill(val valueMm: String) : SillValue {
        override val state = "DEFINED"
        override fun definedValueOrNull() = valueMm
    }

    private data object UnsetSill : SillValue {
        override val state = "UNSET"
        override fun definedValueOrNull(): String? = null
    }
}
