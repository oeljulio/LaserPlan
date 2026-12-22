package com.personal.laserplan.geometry.bim0

/**
 * Versioned, test-only BIM-0 corpus descriptors.
 *
 * These fixtures are inputs and independent expectations, not production
 * geometry APIs and not evidence that the current geometry engine conforms.
 * All dimensional values are decimal strings in millimetres so fixture
 * boundaries are not rounded while being declared.
 */
internal object Bim0Corpus {
    const val SCHEMA_VERSION: Int = 1

    val fixtures: List<Bim0Fixture> = listOf(
        Bim0Fixture(
            id = "NUM-01",
            family = FixtureFamily.NUMERIC,
            operation = "input-validation",
            scalarInputs = listOf("NaN", "+Infinity", "-Infinity"),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Non-finite input must be rejected explicitly."
        ),
        Bim0Fixture(
            id = "NUM-02",
            family = FixtureFamily.NUMERIC,
            operation = "derived-value-validation",
            scalarInputs = listOf("1.0E308", "1.0E308"),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A non-finite derived result must not be accepted."
        ),
        Bim0Fixture(
            id = "NUM-03",
            family = FixtureFamily.NUMERIC,
            operation = "large-coordinate-small-detail",
            points = listOf(
                FixturePoint3Mm("1999998", "0", "0"),
                FixturePoint3Mm("1999999", "0", "0"),
                FixturePoint3Mm("1999999", "1", "0"),
                FixturePoint3Mm("1999998", "1", "0")
            ),
            expectedSpanXmm = "1",
            expectedSpanYmm = "1",
            expectedSpanZmm = "0",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "A 1 mm detail close to the positive local-coordinate boundary."
        ),
        Bim0Fixture(
            id = "NUM-04",
            family = FixtureFamily.NUMERIC,
            operation = "scale-sweep",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("10", "0", "0"),
                FixturePoint3Mm("10", "5", "0"),
                FixturePoint3Mm("0", "5", "0")
            ),
            scaleFactors = listOf("0.1", "1", "1000"),
            expectedSpanXmm = "10",
            expectedSpanYmm = "5",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Analytically equivalent rectangles at small, unit and large scales."
        ),
        Bim0Fixture(
            id = "NUM-05",
            family = FixtureFamily.NUMERIC,
            operation = "minimum-feature-threshold-sweep",
            scalarInputs = listOf("0.999999", "1", "1.000001"),
            expectedDisposition = ExpectedDisposition.REQUIRES_CATEGORY_CONTRACT,
            rationale = "Values around the 1 mm target require an explicit operation/category support contract."
        ),
        Bim0Fixture(
            id = "NUM-06",
            family = FixtureFamily.NUMERIC,
            operation = "input-permutation",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("10", "0", "0"),
                FixturePoint3Mm("10", "5", "0"),
                FixturePoint3Mm("0", "5", "0")
            ),
            expectedSpanXmm = "10",
            expectedSpanYmm = "5",
            expectedSpanZmm = "0",
            pointOrderVariants = listOf(
                listOf(0, 1, 2, 3),
                listOf(2, 1, 0, 3),
                listOf(3, 2, 1, 0)
            ),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Explicit vertex-order permutations must preserve the analytical bounds."
        ),
        Bim0Fixture(
            id = "NUM-07",
            family = FixtureFamily.NUMERIC,
            operation = "presentation-rounding",
            scalarInputs = listOf("0.1", "0.14", "0.15"),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Presentation rounding must not rewrite stored decimal input."
        ),
        Bim0Fixture(
            id = "DOM-01",
            family = FixtureFamily.DOMAIN,
            operation = "horizontal-project-extent",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("2000000", "2000000", "0")
            ),
            expectedSpanXmm = "2000000",
            expectedSpanYmm = "2000000",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive maximum horizontal extent on both axes."
        ),
        Bim0Fixture(
            id = "DOM-02A",
            family = FixtureFamily.DOMAIN,
            operation = "negative-local-coordinate-boundary",
            points = listOf(FixturePoint3Mm("-2000000", "-2000000", "0")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive negative local X/Y coordinate boundaries; does not imply a 4 km project extent."
        ),
        Bim0Fixture(
            id = "DOM-02B",
            family = FixtureFamily.DOMAIN,
            operation = "positive-local-coordinate-boundary",
            points = listOf(FixturePoint3Mm("2000000", "2000000", "0")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive positive local X/Y coordinate boundaries; project extent is tested independently."
        ),
        Bim0Fixture(
            id = "DOM-03",
            family = FixtureFamily.DOMAIN,
            operation = "elevation-boundary",
            points = listOf(
                FixturePoint3Mm("0", "0", "-100000"),
                FixturePoint3Mm("0", "0", "500000")
            ),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "600000",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive lower and upper Z boundaries."
        ),
        Bim0Fixture(
            id = "DOM-04",
            family = FixtureFamily.DOMAIN,
            operation = "vertical-project-extent",
            points = listOf(
                FixturePoint3Mm("0", "0", "-100000"),
                FixturePoint3Mm("0", "0", "500000")
            ),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "600000",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Inclusive maximum vertical project extent."
        ),
        Bim0Fixture(
            id = "DOM-05",
            family = FixtureFamily.DOMAIN,
            operation = "minimum-positive-dimension",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_OPERATION_SUPPORT,
            rationale = "A 1 mm feature is accepted only by operations/categories declaring support."
        ),
        Bim0Fixture(
            id = "DOM-06",
            family = FixtureFamily.DOMAIN,
            operation = "sub-minimum-dimension",
            minimumFeatureMm = "0.9",
            expectedDisposition = ExpectedDisposition.DIAGNOSTIC_REQUIRED,
            rationale = "A feature below the 1 mm product target must not collapse silently."
        ),
        Bim0Fixture(
            id = "DOM-07",
            family = FixtureFamily.DOMAIN,
            operation = "minimum-feature-at-coordinate-boundary",
            points = listOf(
                FixturePoint3Mm("1999999", "1999999", "0"),
                FixturePoint3Mm("2000000", "1999999", "0"),
                FixturePoint3Mm("2000000", "2000000", "0"),
                FixturePoint3Mm("1999999", "2000000", "0")
            ),
            expectedSpanXmm = "1",
            expectedSpanYmm = "1",
            expectedSpanZmm = "0",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_OPERATION_SUPPORT,
            rationale = "A 1 mm feature at the positive X/Y coordinate boundary."
        ),
        Bim0Fixture(
            id = "DOM-08",
            family = FixtureFamily.DOMAIN,
            operation = "manual-input-resolution",
            scalarInputs = listOf("1", "0.1"),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "The normal 1 mm increment does not round an explicit 0.1 mm value."
        ),
        Bim0Fixture(
            id = "DOM-09",
            family = FixtureFamily.DOMAIN,
            operation = "imported-or-ble-resolution-known",
            scalarInputs = listOf("12.34", "0.1"),
            sourceResolutionMm = "0.1",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Preserve the supplied value and declared source resolution."
        ),
        Bim0Fixture(
            id = "DOM-10",
            family = FixtureFamily.DOMAIN,
            operation = "imported-or-ble-resolution-unknown",
            scalarInputs = listOf("12.34"),
            sourceResolutionMm = null,
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Preserve the value without inventing unknown source resolution or accuracy."
        ),
        Bim0Fixture(
            id = "DOM-11",
            family = FixtureFamily.DOMAIN,
            operation = "outside-approved-domain",
            points = listOf(FixturePoint3Mm("2000000.1", "0", "0")),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Out-of-domain coordinates are rejected without clipping."
        ),
        Bim0Fixture(
            id = "DOM-14",
            family = FixtureFamily.DOMAIN,
            operation = "negative-local-coordinate-outside-domain",
            points = listOf(FixturePoint3Mm("-2000000.1", "0", "0")),
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A negative local coordinate immediately outside the approved boundary is rejected without clipping."
        ),
        Bim0Fixture(
            id = "DOM-15",
            family = FixtureFamily.DOMAIN,
            operation = "horizontal-project-extent-outside-domain",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("2000000.1", "0", "0")
            ),
            expectedSpanXmm = "2000000.1",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Project extent is tested independently from local coordinate position."
        ),
        Bim0Fixture(
            id = "DOM-16A",
            family = FixtureFamily.DOMAIN,
            operation = "lower-elevation-outside-domain",
            points = listOf(FixturePoint3Mm("0", "0", "-100000.1")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A Z coordinate immediately below the approved lower boundary is rejected."
        ),
        Bim0Fixture(
            id = "DOM-16B",
            family = FixtureFamily.DOMAIN,
            operation = "upper-elevation-outside-domain",
            points = listOf(FixturePoint3Mm("0", "0", "500000.1")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "A Z coordinate immediately above the approved upper boundary is rejected."
        ),
        Bim0Fixture(
            id = "DOM-17",
            family = FixtureFamily.DOMAIN,
            operation = "positive-and-negative-local-coordinate-inside-boundary",
            points = listOf(
                FixturePoint3Mm("1999999.9", "0", "0"),
                FixturePoint3Mm("-1999999.9", "0", "0")
            ),
            expectedSpanXmm = "3999999.8",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "Both coordinates are individually inside the local envelope, but their combined project span exceeds the approved 2,000,000 mm extent and must be rejected."
        ),
        Bim0Fixture(
            id = "DOM-18",
            family = FixtureFamily.DOMAIN,
            operation = "negative-local-y-coordinate-outside-boundary",
            points = listOf(FixturePoint3Mm("0", "-2000000.1", "0")),
            expectedSpanXmm = "0",
            expectedSpanYmm = "0",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "The negative Y coordinate immediately outside the approved local envelope is rejected without clipping."
        ),
        Bim0Fixture(
            id = "DOM-19",
            family = FixtureFamily.DOMAIN,
            operation = "horizontal-y-project-extent-outside-domain",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("0", "2000000.1", "0")
            ),
            expectedSpanXmm = "0",
            expectedSpanYmm = "2000000.1",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.REJECT,
            rationale = "The Y project extent is rejected independently of X extent and local coordinate bounds."
        ),
        Bim0Fixture(
            id = "DOM-20",
            family = FixtureFamily.DOMAIN,
            operation = "translated-horizontal-project-extent-at-boundary",
            points = listOf(
                FixturePoint3Mm("-2000000", "-1000000", "0"),
                FixturePoint3Mm("0", "1000000", "0")
            ),
            expectedSpanXmm = "2000000",
            expectedSpanYmm = "2000000",
            expectedSpanZmm = "0",
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "A maximum-size project may be translated within the local coordinate envelope; position and project extent are separate constraints."
        ),
        Bim0Fixture(
            id = "DOM-12",
            family = FixtureFamily.DOMAIN,
            operation = "boundary-coordinate-and-minimum-feature",
            points = listOf(
                FixturePoint3Mm("-2000000", "0", "-100000"),
                FixturePoint3Mm("-1999999", "0", "-100000"),
                FixturePoint3Mm("-1999999", "1", "-100000"),
                FixturePoint3Mm("-2000000", "1", "-100000")
            ),
            expectedSpanXmm = "1",
            expectedSpanYmm = "1",
            expectedSpanZmm = "0",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_OPERATION_SUPPORT,
            rationale = "Combines an extreme coordinate with a 1 mm feature."
        ),
        Bim0Fixture(
            id = "DOM-13",
            family = FixtureFamily.DOMAIN,
            operation = "category-specific-dimension-range",
            minimumFeatureMm = "1",
            expectedDisposition = ExpectedDisposition.REQUIRES_CATEGORY_CONTRACT,
            rationale = "Category maxima and support declarations must not be inferred from the global envelope."
        ),
        Bim0Fixture(
            id = "META-01",
            family = FixtureFamily.METAMORPHIC,
            operation = "global-translation",
            points = listOf(
                FixturePoint3Mm("0", "0", "0"),
                FixturePoint3Mm("10", "0", "0"),
                FixturePoint3Mm("10", "5", "2"),
                FixturePoint3Mm("0", "5", "2")
            ),
            expectedSpanXmm = "10",
            expectedSpanYmm = "5",
            expectedSpanZmm = "2",
            translationMm = FixtureTranslationMm("1000000", "-1000000", "100000"),
            expectedDisposition = ExpectedDisposition.ACCEPT,
            rationale = "Translation preserves local dimensions and relative geometry."
        )
    )

    /**
     * Coverage inventory for scenarios whose production oracle is not yet approved.
     * These entries describe required future acceptance cases; they are not executable
     * geometry expectations and must not be interpreted as engine conformance.
     */
    val pendingCoverage: List<PendingCoverageCase> = listOf(
        PendingCoverageCase("JOIN-01", PendingCoverageFamily.JOIN, "L/T/cross/oblique wall intersections", "Produce a valid union without unadmitted overlaps.", "G0.2 encounter construction, connectivity and validation sequence.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-02", PendingCoverageFamily.JOIN, "Three or more concurrent walls", "Preserve exact provenance for each resulting region.", "G0.2 multiway encounter semantics and G0.3 provenance representation.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-03", PendingCoverageFamily.JOIN, "Different wall bases and crowns", "Activate the correct profiles in each vertical band.", "G0.2 band partitioning and active-profile rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-04", PendingCoverageFamily.JOIN, "Level elevation and baseOffsetMm", "Derive the correct actual vertical position.", "G0.2 vertical-band inputs and boundary semantics.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-05", PendingCoverageFamily.JOIN, "Adjacent vertical bands", "Avoid gaps and duplicate physical volume across adjacent bands.", "G0.2 band-boundary and reconstruction rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-06", PendingCoverageFamily.JOIN, "Free end and wall termination", "Avoid accidental extension beyond the actual termination.", "G0.2 endpoint and termination construction rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-07", PendingCoverageFamily.JOIN, "Nearby walls without a shared vertex", "Do not connect walls based on proximity alone.", "G0.2 topological connectivity preconditions.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("JOIN-08", PendingCoverageFamily.JOIN, "Permuted wall input order", "Preserve the same result and provenance across input permutations.", "G0.2/G0.3 determinism and equivalence criteria.", CoverageReadiness.PENDING_CONTRACT),

        PendingCoverageCase("SRC-01", PendingCoverageFamily.SOURCE, "Single-wall contribution to a derived region", "Record the exact wallId contributor set for the region.", "G0.3 approved attribution invariant; representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-02", PendingCoverageFamily.SOURCE, "Region contributed by multiple walls", "Record all and only the wallIds that physically contribute.", "G0.3 approved attribution invariant; representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-03", PendingCoverageFamily.SOURCE, "Distinct regions from one union", "Preserve differentiated provenance for each resulting region.", "G0.3 approved exact-contributor invariant; representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-04", PendingCoverageFamily.SOURCE, "Shared region", "Represent one physical geometry only, even when it has multiple contributors.", "G0.3 approved single-partition invariant; shared-boundary representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("SRC-05", PendingCoverageFamily.SOURCE, "Ambiguous provenance", "Emit a diagnostic and do not invent an owner when contribution cannot be determined reliably.", "G0.3 approved no-invented-attribution requirement; diagnostic representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),

        PendingCoverageCase("OPN-01", PendingCoverageFamily.OPENING, "Valid opening outside an encounter", "Partition the host geometry according to the approved opening contract.", "G0.2 opening partition and derived-geometry rules.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("OPN-02", PendingCoverageFamily.OPENING, "Opening near or coincident with an encounter", "Do not silently displace or modify the opening.", "G0.2 encounter/opening interaction rules; D4 prohibits silent geometry correction.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("OPN-03", PendingCoverageFamily.OPENING, "Door or passage with zero sill", "Preserve sillHeightMm=Defined(0) relative to the actual host base.", "D4 vertical anchor is approved; 3D partition representation remains pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),
        PendingCoverageCase("OPN-04", PendingCoverageFamily.OPENING, "Legacy window with sill UNSET", "Do not invent a sill height; keep 3D derivation pending until the required value is defined.", "D4 approved UNSET semantics; 3D representation and diagnostics remain pending.", CoverageReadiness.APPROVED_REQUIREMENT_PENDING_REPRESENTATION),

        PendingCoverageCase("VAL-01", PendingCoverageFamily.VALIDATION, "Closed and valid solid", "Accept only a solid satisfying the approved validity criteria.", "G0.4 validity predicates and solid scope remain proposed.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-02", PendingCoverageFamily.VALIDATION, "Open or degenerate solid", "Do not classify an open or degenerate solid as valid.", "G0.4 validity predicates and diagnostic taxonomy remain proposed.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-03", PendingCoverageFamily.VALIDATION, "Unadmitted self-intersection", "Reject or report degradation with an explicit diagnostic; never silently accept as valid.", "G0.4 validity predicates, states and diagnostic taxonomy remain proposed.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-04", PendingCoverageFamily.VALIDATION, "Non-finite or non-positive volume", "Mark the result unsuitable for quantity calculations.", "G0.4 solid validity scope, numerical policy and diagnostics remain proposed.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-05", PendingCoverageFamily.VALIDATION, "Diagnostic fallback", "Mark fallback output explicitly and exclude it from quantity calculations until accepted by contract.", "G0.4 fallback states, diagnostic taxonomy and quantity eligibility remain proposed.", CoverageReadiness.PENDING_CONTRACT),
        PendingCoverageCase("VAL-06", PendingCoverageFamily.VALIDATION, "Command failure", "Do not confirm or publish partial command results.", "G0.4 transaction boundary and command precondition policy remain proposed.", CoverageReadiness.PENDING_CONTRACT),

        PendingCoverageCase("META-02", PendingCoverageFamily.METAMORPHIC, "Change calculation origin", "Preserve the same physical geometry when only the calculation origin changes.", "Specification only; requires an approved local-origin and numerical equivalence contract.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-03", PendingCoverageFamily.METAMORPHIC, "Equivalent subdivision of a vertical band", "Preserve the same total solid and quantities when a band is subdivided equivalently.", "Specification only; requires approved band composition and quantity equivalence contracts.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-04", PendingCoverageFamily.METAMORPHIC, "Repeated regeneration", "Produce the same derived result across repeated regenerations of an unchanged model.", "Specification only; requires approved determinism and stable derivation identity criteria.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-05", PendingCoverageFamily.METAMORPHIC, "Add a disconnected wall", "Leave the existing encounter unchanged when an unrelated disconnected wall is added.", "Specification only; requires approved dependency and invalidation boundaries.", CoverageReadiness.SPECIFICATION_ONLY),
        PendingCoverageCase("META-06", PendingCoverageFamily.METAMORPHIC, "Change one wall parameter", "Invalidate only derived results that depend on the changed wall parameter.", "Specification only; requires approved dependency graph and cache invalidation contracts.", CoverageReadiness.SPECIFICATION_ONLY)
    )
}

/** A stable, versioned test case from the BIM-0 acceptance corpus. */
internal data class Bim0Fixture(
    val id: String,
    val family: FixtureFamily,
    val operation: String,
    val points: List<FixturePoint3Mm> = emptyList(),
    val scalarInputs: List<String> = emptyList(),
    val scaleFactors: List<String> = emptyList(),
    val pointOrderVariants: List<List<Int>> = emptyList(),
    val expectedSpanXmm: String? = null,
    val expectedSpanYmm: String? = null,
    val expectedSpanZmm: String? = null,
    val minimumFeatureMm: String? = null,
    val sourceResolutionMm: String? = null,
    val translationMm: FixtureTranslationMm? = null,
    val expectedDisposition: ExpectedDisposition,
    val rationale: String,
    val schemaVersion: Int = Bim0Corpus.SCHEMA_VERSION
)

/** Decimal coordinates are strings to preserve exact fixture declarations. */
internal data class FixturePoint3Mm(
    val xMm: String,
    val yMm: String,
    val zMm: String
)

/** A metamorphic translation in millimetres. */
internal data class FixtureTranslationMm(
    val xMm: String,
    val yMm: String,
    val zMm: String
)

/** Broad acceptance-corpus family used to organize test fixtures. */
internal enum class FixtureFamily {
    NUMERIC,
    DOMAIN,
    METAMORPHIC
}

/** Expected classification declared by the fixture specification. */
internal enum class ExpectedDisposition {
    ACCEPT,
    REJECT,
    DIAGNOSTIC_REQUIRED,
    REQUIRES_OPERATION_SUPPORT,
    REQUIRES_CATEGORY_CONTRACT
}

/** Declarative coverage entry awaiting its production oracle or representation contract. */
internal data class PendingCoverageCase(
    val id: String,
    val family: PendingCoverageFamily,
    val scenario: String,
    val requiredInvariant: String,
    val blockingContract: String,
    val readiness: CoverageReadiness
)

/** Pending BIM-0 coverage families, kept separate from executable fixture families. */
internal enum class PendingCoverageFamily {
    JOIN,
    SOURCE,
    OPENING,
    VALIDATION,
    METAMORPHIC
}

/** Explicitly distinguishes approved requirements from unresolved specifications. */
internal enum class CoverageReadiness {
    PENDING_CONTRACT,
    APPROVED_REQUIREMENT_PENDING_REPRESENTATION,
    SPECIFICATION_ONLY
}
